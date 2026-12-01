package com.esibuy.esibuy_backend.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import org.bson.Document;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;
import org.testcontainers.utility.MountableFile;

import com.mongodb.MongoWriteException;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.CreateCollectionOptions;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.ValidationOptions;

/**
 * HU-14, T14.4: migracion-factores-hu14.js. Casos CP-3FA-83 a CP-3FA-90.
 *  - CP-3FA-83: init-esibuy.js ya define tercerFactor (activo obligatorio, un 3FA activo lleva fecha y no admite campos extra).
 *  - CP-3FA-84: la migracion deja en una base anterior el mismo validador que la inicializacion.
 *  - CP-3FA-85: no modifica documentos ni indices (tampoco el estado de las cuentas ADMIN y VENDEDOR sin factores).
 *  - CP-3FA-86: es idempotente.
 *  - CP-3FA-87: informa de las cuentas privilegiadas a las que faltan factores obligatorios, sin tocarlas.
 *  - CP-3FA-88: conserva las demas reglas del validador.
 *  - CP-3FA-89: falla sin cambiar nada si no existe la coleccion.
 *  - CP-3FA-90: despues de migrar, un 3FA con forma incorrecta se rechaza.
 * Base aislada por contenedor; el esquema de referencia sale del MongoDB compartido, inicializado con init-esibuy.js.
 */
@Testcontainers(disabledWithoutDocker = true)
class MigracionFactoresHu14MongoTest {

    private static final String BD = "ESIBuy";
    private static final Path SCRIPT = Path.of("scripts_auxiliares", "migracion-factores-hu14.js");
    private static MongoDBContainer contenedor;
    private static MongoClient cliente;
    private static Document validadorInicial;

    @BeforeAll
    static void arrancarBaseAislada() {
        contenedor = new MongoDBContainer("mongo:7.0")
                .withCopyFileToContainer(MountableFile.forHostPath(SCRIPT), "/tmp/migracion-factores-hu14.js");
        contenedor.start();
        cliente = MongoClients.create(contenedor.getReplicaSetUrl(BD));
        try (MongoClient compartida = MongoClients.create(MongoCompartido.contenedor().getReplicaSetUrl(BD))) {
            validadorInicial = validador(compartida);
        }
    }

    @AfterAll
    static void cerrarBaseAislada() {
        if (cliente != null) {
            cliente.close();
        }
        if (contenedor != null) {
            contenedor.stop();
        }
    }

    private static MongoCollection<Document> usuarios() {
        return cliente.getDatabase(BD).getCollection("usuarios");
    }

    private static Document validador(MongoClient conexion) {
        Document informacion = conexion.getDatabase(BD).listCollections()
                .filter(new Document("name", "usuarios")).first();
        assertThat(informacion).isNotNull();
        return informacion.get("options", Document.class).get("validator", Document.class);
    }

    private static Document propiedades(Document validador) {
        return validador.get("$jsonSchema", Document.class).get("properties", Document.class);
    }

    private static Document copiar(Document documento) {
        return Document.parse(documento.toJson());
    }

    private static Document usuario(String email, String rol, String estado) {
        return new Document("email", email).append("password", "hash-de-prueba")
                .append("rol", List.of(rol)).append("estado", estado)
                .append("perfil", new Document("nombre", "Ana").append("apellidos", "Garcia"))
                .append("notaHeredada", "dato que la migracion debe conservar");
    }

    private static Document conDosFactores(Document usuario) {
        return usuario.append("dosFactores", new Document("activo", true)
                .append("secretoCifrado", "1:" + "A".repeat(43)).append("activadoEn", new Date())
                .append("codigosRecuperacion", List.of()));
    }

    // Base anterior a la HU-14: el mismo esquema, pero sin la propiedad tercerFactor
    @BeforeEach
    void prepararUsuariosAnterioresALaHu() {
        usuarios().drop();
        Document anterior = copiar(validadorInicial);
        propiedades(anterior).remove("tercerFactor");
        cliente.getDatabase(BD).createCollection("usuarios", new CreateCollectionOptions()
                .validationOptions(new ValidationOptions().validator(anterior)));
        usuarios().createIndex(new Document("email", 1), new IndexOptions().unique(true));
        usuarios().insertMany(List.of(
                usuario("cliente@ejemplo.es", "CLIENTE", "ACTIVO"),
                usuario("admin@ejemplo.es", "ADMIN", "ACTIVO"),                       // sin ningun factor
                conDosFactores(usuario("vendedor@ejemplo.es", "VENDEDOR", "ACTIVO")), // solo 2FA
                usuario("otro-vendedor@ejemplo.es", "VENDEDOR", "DESACTIVADO")));     // sin ningun factor
    }

    private static ExecResult ejecutarMigracion() throws Exception {
        return contenedor.execInContainer("mongosh", "mongodb://localhost:27017/" + BD + "?directConnection=true",
                "--quiet", "--file", "/tmp/migracion-factores-hu14.js");
    }

    private static ExecResult migrarCorrectamente() throws Exception {
        ExecResult resultado = ejecutarMigracion();
        assertEquals(0, resultado.getExitCode(), "La migracion fallo: " + resultado.getStderr());
        return resultado;
    }

    @Test
    void cp3fa83_esquemaInicial_defineTercerFactorConSusReglas() {
        usuarios().drop();
        cliente.getDatabase(BD).createCollection("usuarios", new CreateCollectionOptions()
                .validationOptions(new ValidationOptions().validator(copiar(validadorInicial))));

        usuarios().insertOne(usuario("a@ejemplo.es", "CLIENTE", "ACTIVO")
                .append("tercerFactor", new Document("activo", true).append("activadoEn", new Date())));
        usuarios().insertOne(usuario("b@ejemplo.es", "CLIENTE", "ACTIVO")
                .append("tercerFactor", new Document("activo", false)));

        // Un 3FA activo sin fecha, con un campo extra o con un activo que no es booleano se rechaza
        for (Document malo : List.of(new Document("activo", true), new Document("activo", "si"),
                new Document("activo", false).append("secreto", "123456"))) {
            MongoWriteException error = assertThrows(MongoWriteException.class, () -> usuarios().insertOne(
                    usuario(malo.hashCode() + "@ejemplo.es", "CLIENTE", "ACTIVO").append("tercerFactor", malo)));
            assertThat(error.getError().getCode()).isEqualTo(121);
        }
    }

    @Test
    void cp3fa84_migrar_dejaElMismoEsquemaQueLaInicializacion() throws Exception {
        migrarCorrectamente();

        assertThat(validador(cliente)).isEqualTo(validadorInicial);
    }

    @Test
    void cp3fa85_migrar_noModificaDocumentosNiIndicesNiEstados() throws Exception {
        List<Document> antes = usuarios().find().into(new ArrayList<>());
        List<Document> indicesAntes = usuarios().listIndexes().into(new ArrayList<>());

        migrarCorrectamente();

        assertThat(usuarios().find().into(new ArrayList<>())).containsExactlyInAnyOrderElementsOf(antes);
        assertThat(usuarios().listIndexes().into(new ArrayList<>())).isEqualTo(indicesAntes);
        assertThat(usuarios().countDocuments(new Document("tercerFactor", new Document("$exists", true)))).isZero();
    }

    @Test
    void cp3fa86_migrarVariasVeces_esIdempotente() throws Exception {
        migrarCorrectamente();
        List<Document> antes = usuarios().find().into(new ArrayList<>());
        Document esquemaAntes = validador(cliente);

        migrarCorrectamente();
        migrarCorrectamente();

        assertThat(validador(cliente)).isEqualTo(esquemaAntes);
        assertThat(usuarios().find().into(new ArrayList<>())).containsExactlyInAnyOrderElementsOf(antes);
    }

    @Test
    void cp3fa87_migrar_informaDeLasCuentasPrivilegiadasSinTodosLosFactores() throws Exception {
        String salida = migrarCorrectamente().getStdout();

        // admin (ninguno), vendedor (solo 2FA) y otro vendedor (ninguno): 3 cuentas, 2 sin 2FA, 3 sin 3FA, 3 deberan configurar
        assertThat(salida).contains("Cuentas ADMIN y VENDEDOR: 3");
        assertThat(salida).containsPattern("sin 2FA activo:\\s+2");
        assertThat(salida).containsPattern("sin 3FA activo:\\s+3");
        assertThat(salida).containsPattern("configurar algun factor en su proximo inicio de sesion: 3");
        // El cliente no cuenta aunque no tenga factores: son opcionales para el
        assertThat(usuarios().countDocuments(new Document("rol", "CLIENTE"))).isEqualTo(1);
    }

    @Test
    void cp3fa87_unaCuentaPrivilegiadaConLosDosFactores_noSeCuentaComoPendiente() throws Exception {
        usuarios().insertOne(conDosFactores(usuario("completo@ejemplo.es", "ADMIN", "ACTIVO"))
                .append("tercerFactor", new Document("activo", true).append("activadoEn", new Date())));

        String salida = migrarCorrectamente().getStdout();

        assertThat(salida).contains("Cuentas ADMIN y VENDEDOR: 4");
        assertThat(salida).containsPattern("configurar algun factor en su proximo inicio de sesion: 3");
    }

    @Test
    void cp3fa88_migrar_conservaLasDemasReglasDelValidador() throws Exception {
        migrarCorrectamente();

        Document sinEmail = usuario("sin-email@ejemplo.es", "CLIENTE", "ACTIVO");
        sinEmail.remove("email");
        assertThrows(MongoWriteException.class, () -> usuarios().insertOne(sinEmail));
        assertThrows(MongoWriteException.class,
                () -> usuarios().insertOne(usuario("raro@ejemplo.es", "CLIENTE", "SUSPENDIDO")));
    }

    @Test
    void cp3fa89_sinLaColeccionUsuarios_fallaYNoCreaNada() throws Exception {
        usuarios().drop();

        ExecResult resultado = ejecutarMigracion();

        assertThat(resultado.getExitCode()).isNotZero();
        assertThat(cliente.getDatabase(BD).listCollectionNames().into(new ArrayList<>())).doesNotContain("usuarios");
    }

    @Test
    void cp3fa90_despuesDeMigrar_unTercerFactorMalFormadoSeRechaza() throws Exception {
        migrarCorrectamente();

        MongoWriteException error = assertThrows(MongoWriteException.class, () -> usuarios().insertOne(
                usuario("malo@ejemplo.es", "CLIENTE", "ACTIVO").append("tercerFactor", new Document("activo", true))));
        assertThat(error.getError().getCode()).isEqualTo(121);
        usuarios().insertOne(usuario("bueno@ejemplo.es", "CLIENTE", "ACTIVO")
                .append("tercerFactor", new Document("activo", true).append("activadoEn", new Date())));
    }
}
