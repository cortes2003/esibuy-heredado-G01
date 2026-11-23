package com.esibuy.esibuy_backend.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Path;
import java.util.ArrayList;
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
 * HU-13, T13.1: el validador de usuarios admite el estado EN_REVISION.
 *  - CP-LOG-30: el esquema de init-esibuy.js lo acepta y sigue rechazando estados desconocidos.
 *  - CP-LOG-31: migracion-estado-en-revision.js amplia el validador de una base existente (sin tocar documentos ni indices),
 *    es idempotente y falla sin crear nada si no existe la coleccion.
 * Base aislada por contenedor; el esquema de referencia sale del MongoDB compartido, inicializado con init-esibuy.js.
 */
@Testcontainers(disabledWithoutDocker = true)
class MigracionEstadoEnRevisionMongoTest {

    private static final String BD = "ESIBuy";
    private static final Path SCRIPT = Path.of("scripts_auxiliares", "migracion-estado-en-revision.js");
    private static MongoDBContainer contenedor;
    private static MongoClient cliente;
    private static Document validadorInicial;

    @BeforeAll
    static void arrancarBaseAislada() {
        contenedor = new MongoDBContainer("mongo:7.0")
                .withCopyFileToContainer(MountableFile.forHostPath(SCRIPT), "/tmp/migracion-en-revision.js");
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

    private static Document usuario(String email, String estado) {
        return new Document("email", email).append("password", "hash-de-prueba")
                .append("rol", List.of("CLIENTE")).append("estado", estado)
                .append("perfil", new Document("nombre", "Ana").append("apellidos", "Garcia"))
                .append("notaHeredada", "dato que la migracion debe conservar");
    }

    // Base anterior a la HU-13: el mismo esquema, pero con el enum de estado de tres valores
    @BeforeEach
    void prepararUsuariosAnterioresALaHu() {
        usuarios().drop();
        Document anterior = copiar(validadorInicial);
        propiedades(anterior).put("estado", new Document("enum", List.of("ACTIVO", "BLOQUEADO", "DESACTIVADO")));
        cliente.getDatabase(BD).createCollection("usuarios", new CreateCollectionOptions()
                .validationOptions(new ValidationOptions().validator(anterior)));
        usuarios().createIndex(new Document("email", 1), new IndexOptions().unique(true));
        usuarios().insertMany(List.of(usuario("ana@ejemplo.es", "ACTIVO"), usuario("luis@ejemplo.es", "BLOQUEADO")));
    }

    private static ExecResult ejecutarMigracion() throws Exception {
        return contenedor.execInContainer("mongosh", "mongodb://localhost:27017/" + BD + "?directConnection=true",
                "--quiet", "--file", "/tmp/migracion-en-revision.js");
    }

    private static void migrarCorrectamente() throws Exception {
        ExecResult resultado = ejecutarMigracion();
        assertEquals(0, resultado.getExitCode(), "La migracion fallo: " + resultado.getStderr());
    }

    @Test
    void cpLog30_esquemaInicial_aceptaEnRevisionYRechazaEstadosDesconocidos() {
        usuarios().drop();
        cliente.getDatabase(BD).createCollection("usuarios", new CreateCollectionOptions()
                .validationOptions(new ValidationOptions().validator(copiar(validadorInicial))));

        usuarios().insertOne(usuario("revision@ejemplo.es", "EN_REVISION"));

        assertThat(usuarios().countDocuments(new Document("estado", "EN_REVISION"))).isEqualTo(1);
        MongoWriteException error = assertThrows(MongoWriteException.class,
                () -> usuarios().insertOne(usuario("raro@ejemplo.es", "SUSPENDIDO")));
        assertThat(error.getError().getCode()).isEqualTo(121);
    }

    @Test
    void cpLog31_antesDeMigrar_laBaseAnteriorRechazaEnRevision() {
        MongoWriteException error = assertThrows(MongoWriteException.class,
                () -> usuarios().insertOne(usuario("revision@ejemplo.es", "EN_REVISION")));
        assertThat(error.getError().getCode()).isEqualTo(121);
    }

    @Test
    void cpLog31_migrar_dejaElMismoEsquemaQueLaInicializacionYAdmiteEnRevision() throws Exception {
        migrarCorrectamente();

        assertThat(validador(cliente)).isEqualTo(validadorInicial);
        usuarios().insertOne(usuario("revision@ejemplo.es", "EN_REVISION"));
        assertThrows(MongoWriteException.class, () -> usuarios().insertOne(usuario("raro@ejemplo.es", "SUSPENDIDO")));
        // Las demas reglas siguen vigentes
        Document sinEmail = usuario("sin-email@ejemplo.es", "ACTIVO");
        sinEmail.remove("email");
        assertThrows(MongoWriteException.class, () -> usuarios().insertOne(sinEmail));
    }

    @Test
    void cpLog31_migrar_noModificaDocumentosNiIndices() throws Exception {
        List<Document> antes = usuarios().find().into(new ArrayList<>());
        List<Document> indicesAntes = usuarios().listIndexes().into(new ArrayList<>());

        migrarCorrectamente();

        assertThat(usuarios().find().into(new ArrayList<>())).containsExactlyInAnyOrderElementsOf(antes);
        assertThat(usuarios().listIndexes().into(new ArrayList<>())).isEqualTo(indicesAntes);
    }

    @Test
    void cpLog31_migrarVariasVeces_esIdempotente() throws Exception {
        migrarCorrectamente();
        usuarios().insertOne(usuario("revision@ejemplo.es", "EN_REVISION"));
        List<Document> antes = usuarios().find().into(new ArrayList<>());
        Document esquemaAntes = validador(cliente);

        migrarCorrectamente();
        migrarCorrectamente();

        assertThat(validador(cliente)).isEqualTo(esquemaAntes);
        assertThat(usuarios().find().into(new ArrayList<>())).containsExactlyInAnyOrderElementsOf(antes);
    }

    @Test
    void cpLog31_migrar_conservaReglasPropiasDeUnaBaseHeredada() throws Exception {
        Document anterior = validador(cliente);
        propiedades(anterior).put("notaHeredada", new Document("bsonType", "string"));
        cliente.getDatabase(BD).runCommand(new Document("collMod", "usuarios").append("validator", anterior));

        migrarCorrectamente();

        Document despues = validador(cliente);
        assertThat(propiedades(despues).get("notaHeredada")).isEqualTo(new Document("bsonType", "string"));
        assertThat(propiedades(despues).get("estado", Document.class).getList("enum", String.class))
                .containsExactlyInAnyOrder("ACTIVO", "BLOQUEADO", "DESACTIVADO", "EN_REVISION");
    }

    @Test
    void cpLog31_migrarSinColeccionUsuarios_fallaSinCrearColecciones() throws Exception {
        usuarios().drop();
        List<String> coleccionesAntes = cliente.getDatabase(BD).listCollectionNames().into(new ArrayList<>());

        ExecResult resultado = ejecutarMigracion();

        assertThat(resultado.getExitCode()).isNotZero();
        assertThat(cliente.getDatabase(BD).listCollectionNames().into(new ArrayList<>()))
                .containsExactlyInAnyOrderElementsOf(coleccionesAntes);
    }
}
