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

/** HU-04, T4.1, CP-FAV-01: migracion sobre una base aislada con usuarios e indices existentes. */
@Testcontainers(disabledWithoutDocker = true)
class MigracionCategoriasFavoritasMongoTest {

    private static final String BD = "ESIBuy";
    private static final Path SCRIPT = Path.of("scripts_auxiliares", "migracion-categorias-favoritas.js");
    private static MongoDBContainer contenedor;
    private static MongoClient cliente;
    private static Document validadorInicial;

    @BeforeAll
    static void arrancarBaseAislada() {
        contenedor = new MongoDBContainer("mongo:7.0")
                .withCopyFileToContainer(MountableFile.forHostPath(SCRIPT), "/tmp/migracion-categorias.js");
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

    private static Document usuarioAntiguo(String email, String rol) {
        return new Document("email", email).append("password", "hash-de-prueba")
                .append("rol", List.of(rol)).append("estado", "ACTIVO")
                .append("perfil", new Document("nombre", "Ana").append("apellidos", "Garcia"))
                .append("notaHeredada", "dato que la migracion debe conservar");
    }

    @BeforeEach
    void prepararUsuariosAnterioresALaHu() {
        usuarios().drop();
        Document anterior = copiar(validadorInicial);
        propiedades(anterior).remove("categoriasFavoritas");
        cliente.getDatabase(BD).createCollection("usuarios", new CreateCollectionOptions()
                .validationOptions(new ValidationOptions().validator(anterior)));
        usuarios().createIndex(new Document("email", 1), new IndexOptions().unique(true));
        usuarios().insertMany(List.of(usuarioAntiguo("ana@ejemplo.es", "CLIENTE"),
                usuarioAntiguo("luis@ejemplo.es", "PREMIUM")));
    }

    private static ExecResult ejecutarMigracion() throws Exception {
        return contenedor.execInContainer("mongosh", "mongodb://localhost:27017/" + BD + "?directConnection=true",
                "--quiet", "--file", "/tmp/migracion-categorias.js");
    }

    private static void migrarCorrectamente() throws Exception {
        ExecResult resultado = ejecutarMigracion();
        assertEquals(0, resultado.getExitCode(), "La migracion fallo: " + resultado.getStderr());
    }

    @Test
    void cpFav01_migrar_dejaElMismoEsquemaQueLaInicializacionYConservaLasReglasAnteriores() throws Exception {
        migrarCorrectamente();

        assertThat(validador(cliente)).isEqualTo(validadorInicial);
        usuarios().insertOne(usuarioAntiguo("vacio@ejemplo.es", "CLIENTE").append("categoriasFavoritas", List.of()));
        usuarios().insertOne(usuarioAntiguo("con@ejemplo.es", "PREMIUM")
                .append("categoriasFavoritas", List.of(new org.bson.types.ObjectId())));
        MongoWriteException error = assertThrows(MongoWriteException.class,
                () -> usuarios().insertOne(usuarioAntiguo("invalido@ejemplo.es", "CLIENTE")
                        .append("categoriasFavoritas", "categoria")));
        assertThat(error.getError().getCode()).isEqualTo(121);
        Document sinEmail = usuarioAntiguo("sin-email@ejemplo.es", "CLIENTE");
        sinEmail.remove("email");
        assertThrows(MongoWriteException.class, () -> usuarios().insertOne(sinEmail));
        assertThrows(MongoWriteException.class, () -> usuarios().insertOne(
                usuarioAntiguo("rol@ejemplo.es", "CLIENTE").append("rol", List.of("CLIENTE", "ADMIN"))));
    }

    @Test
    void cpFav01_migrar_noModificaDocumentosNiIndicesYAdmiteGuardarUsuariosAntiguos() throws Exception {
        List<Document> antes = usuarios().find().into(new ArrayList<>());
        List<Document> indicesAntes = usuarios().listIndexes().into(new ArrayList<>());

        migrarCorrectamente();

        assertThat(usuarios().find().into(new ArrayList<>())).containsExactlyInAnyOrderElementsOf(antes);
        assertThat(usuarios().listIndexes().into(new ArrayList<>())).isEqualTo(indicesAntes);
        usuarios().updateOne(new Document("email", "ana@ejemplo.es"),
                new Document("$set", new Document("estado", "BLOQUEADO")));
        Document actualizado = usuarios().find(new Document("email", "ana@ejemplo.es")).first();
        assertThat(actualizado).containsEntry("estado", "BLOQUEADO").doesNotContainKey("categoriasFavoritas");
    }

    @Test
    void cpFav01_migrarVariasVeces_conservaElValidadorYLasFavoritasYaGuardadas() throws Exception {
        migrarCorrectamente();
        usuarios().updateOne(new Document("email", "ana@ejemplo.es"),
                new Document("$set", new Document("categoriasFavoritas", List.of(new org.bson.types.ObjectId()))));
        List<Document> antes = usuarios().find().into(new ArrayList<>());
        Document esquemaAntes = validador(cliente);

        migrarCorrectamente();
        migrarCorrectamente();

        assertThat(validador(cliente)).isEqualTo(esquemaAntes);
        assertThat(usuarios().find().into(new ArrayList<>())).containsExactlyInAnyOrderElementsOf(antes);
    }

    @Test
    void cpFav01_migrar_conservaTambienReglasPropiasDeUnaBaseHeredada() throws Exception {
        Document anterior = validador(cliente);
        propiedades(anterior).put("notaHeredada", new Document("bsonType", "string"));
        anterior.put("email", new Document("$type", "string"));
        cliente.getDatabase(BD).runCommand(new Document("collMod", "usuarios").append("validator", anterior));

        migrarCorrectamente();

        Document despues = validador(cliente);
        assertThat(propiedades(despues).remove("categoriasFavoritas"))
                .isEqualTo(propiedades(validadorInicial).get("categoriasFavoritas"));
        assertThat(despues).isEqualTo(anterior);
    }

    @Test
    void cpFav01_migrarUnaColeccionSinValidador_anadeLaReglaSinCambiarSusDatos() throws Exception {
        usuarios().drop();
        cliente.getDatabase(BD).createCollection("usuarios");
        Document antiguo = usuarioAntiguo("antiguo@ejemplo.es", "CLIENTE");
        usuarios().insertOne(antiguo);

        migrarCorrectamente();

        assertThat(usuarios().find().first()).isEqualTo(antiguo);
        assertThat(propiedades(validador(cliente)).get("categoriasFavoritas"))
                .isEqualTo(propiedades(validadorInicial).get("categoriasFavoritas"));
        assertThrows(MongoWriteException.class, () -> usuarios().insertOne(
                usuarioAntiguo("invalido@ejemplo.es", "CLIENTE").append("categoriasFavoritas", 7)));
    }

    @Test
    void cpFav01_migrarSinColeccionUsuarios_fallaSinCrearColecciones() throws Exception {
        usuarios().drop();
        List<String> coleccionesAntes = cliente.getDatabase(BD).listCollectionNames().into(new ArrayList<>());

        ExecResult resultado = ejecutarMigracion();

        assertThat(resultado.getExitCode()).isNotZero();
        assertThat(cliente.getDatabase(BD).listCollectionNames().into(new ArrayList<>()))
                .containsExactlyInAnyOrderElementsOf(coleccionesAntes);
    }
}
