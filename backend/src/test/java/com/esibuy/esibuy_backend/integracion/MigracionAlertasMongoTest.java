package com.esibuy.esibuy_backend.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import org.bson.Document;
import org.bson.types.ObjectId;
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
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.CreateCollectionOptions;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.ValidationAction;
import com.mongodb.client.model.ValidationLevel;
import com.mongodb.client.model.ValidationOptions;

@Testcontainers(disabledWithoutDocker = true)
class MigracionAlertasMongoTest {

    private static final Path SCRIPT = Path.of("scripts_auxiliares", "migracion-alertas.js");
    private static MongoDBContainer contenedor;
    private static MongoClient cliente;
    private static Document validadorEsperado;
    private static List<Document> indicesEsperados;

    @BeforeAll
    static void arrancarMongoAislado() {
        contenedor = new MongoDBContainer("mongo:7.0")
                .withCopyFileToContainer(MountableFile.forHostPath(SCRIPT), "/tmp/migracion-alertas.js");
        contenedor.start();
        cliente = MongoClients.create(contenedor.getReplicaSetUrl("ESIBuy"));
        try (MongoClient compartido = MongoClients.create(MongoCompartido.contenedor().getReplicaSetUrl("ESIBuy"))) {
            MongoDatabase base = compartido.getDatabase("ESIBuy");
            validadorEsperado = base.listCollections().filter(new Document("name", "alertas")).first()
                    .get("options", Document.class).get("validator", Document.class);
            indicesEsperados = base.getCollection("alertas").listIndexes().into(new ArrayList<>());
        }
    }

    @AfterAll
    static void cerrarMongoAislado() {
        if (cliente != null) {
            cliente.close();
        }
        if (contenedor != null) {
            contenedor.stop();
        }
    }

    private static MongoDatabase base() {
        return cliente.getDatabase("ESIBuy");
    }

    private static MongoCollection<Document> alertas() {
        return base().getCollection("alertas");
    }

    private static Document informacion() {
        return base().listCollections().filter(new Document("name", "alertas")).first();
    }

    private static List<Document> indices() {
        return alertas().listIndexes().into(new ArrayList<>());
    }

    private static Document valido() {
        return new Document("_id", new ObjectId()).append("idCliente", new ObjectId())
                .append("idProducto", new ObjectId()).append("tipo", "NUEVO_PRODUCTO")
                .append("mensaje", "Alerta de prueba").append("fecha", new Date()).append("leida", false);
    }

    private static ExecResult ejecutar() throws Exception {
        return contenedor.execInContainer("mongosh", "mongodb://localhost:27017/ESIBuy?directConnection=true",
                "--quiet", "--file", "/tmp/migracion-alertas.js");
    }

    private static void migrar() throws Exception {
        ExecResult resultado = ejecutar();
        assertThat(resultado.getExitCode()).as(resultado.getStderr()).isZero();
    }

    @BeforeEach
    void prepararBaseHeredada() {
        alertas().drop();
        base().getCollection("usuarios").drop();
        base().getCollection("categorias").drop();
        base().getCollection("usuarios").insertOne(new Document("email", "antes@ejemplo.es")
                .append("perfil", new Document("nombre", "Ana")));
        base().getCollection("usuarios").createIndex(new Document("email", 1), new IndexOptions().unique(true));
        base().getCollection("categorias").insertOne(new Document("nombre", "Categoria anterior"));
    }

    @Test
    void cpNot01_migrarUnaBaseExistente_creaElMismoEsquemaEIndicesQueLaInicializacion() throws Exception {
        List<Document> usuarios = base().getCollection("usuarios").find().into(new ArrayList<>());
        List<Document> indicesUsuarios = base().getCollection("usuarios").listIndexes().into(new ArrayList<>());
        List<Document> categorias = base().getCollection("categorias").find().into(new ArrayList<>());

        migrar();

        assertThat(informacion().get("options", Document.class).get("validator", Document.class))
                .isEqualTo(validadorEsperado);
        assertThat(indices()).containsExactlyInAnyOrderElementsOf(indicesEsperados);
        assertThat(base().getCollection("usuarios").find().into(new ArrayList<>())).isEqualTo(usuarios);
        assertThat(base().getCollection("usuarios").listIndexes().into(new ArrayList<>())).isEqualTo(indicesUsuarios);
        assertThat(base().getCollection("categorias").find().into(new ArrayList<>())).isEqualTo(categorias);
    }

    @Test
    void cpNot01_migrarVariasVeces_conservaDocumentosIndicesYValidacionesAnteriores() throws Exception {
        Document anterior = new Document("$jsonSchema", new Document("bsonType", "object")
                .append("properties", new Document("notaHeredada", new Document("bsonType", "string"))));
        base().createCollection("alertas", new CreateCollectionOptions().validationOptions(new ValidationOptions()
                .validator(anterior).validationLevel(ValidationLevel.MODERATE).validationAction(ValidationAction.WARN)));
        Document original = valido().append("notaHeredada", "conservar");
        alertas().insertOne(original);
        alertas().createIndex(new Document("tipo", 1), new IndexOptions().name("indice_anterior"));

        migrar();
        Document trasPrimera = informacion();
        List<Document> indicesPrimera = indices();
        migrar();
        migrar();

        assertThat(alertas().find().into(new ArrayList<>())).containsExactly(original);
        assertThat(informacion()).isEqualTo(trasPrimera);
        assertThat(indices()).isEqualTo(indicesPrimera);
        assertThat(indices()).anySatisfy(indice -> assertThat(indice).containsEntry("name", "indice_anterior"));
        assertThat(informacion().get("options", Document.class))
                .containsEntry("validationLevel", "strict").containsEntry("validationAction", "error");
        MongoWriteException reglaAnterior = assertThrows(MongoWriteException.class,
                () -> alertas().insertOne(valido().append("notaHeredada", 7)));
        MongoWriteException reglaNueva = assertThrows(MongoWriteException.class,
                () -> alertas().insertOne(valido().append("leida", "false")));
        assertThat(reglaAnterior.getCode()).isEqualTo(121);
        assertThat(reglaNueva.getCode()).isEqualTo(121);
    }

    @Test
    void cpNot01_unaColeccionSinValidador_adquiereElEsquemaSinCambiarSusAlertas() throws Exception {
        base().createCollection("alertas");
        Document original = valido();
        alertas().insertOne(original);

        migrar();

        assertThat(alertas().find().into(new ArrayList<>())).containsExactly(original);
        assertThat(informacion().get("options", Document.class).get("validator", Document.class))
                .isEqualTo(validadorEsperado);
    }

    @Test
    void cpNot01_unIndiceCompatibleConOtroNombre_seConservaSinDuplicarlo() throws Exception {
        base().createCollection("alertas");
        alertas().createIndex(new Document("idCliente", 1).append("fecha", -1).append("_id", -1),
                new IndexOptions().name("listado_anterior"));

        migrar();
        migrar();

        assertThat(indices()).extracting(indice -> indice.getString("name"))
                .containsExactlyInAnyOrder("_id_", "listado_anterior", "alertas_cliente_leida", "alertas_cliente_producto_cambio");
    }

    @Test
    void cpNot01_datosIncompatibles_detienenLaMigracionSinCambiarNada() throws Exception {
        base().createCollection("alertas");
        Document anterior = new Document("_id", new ObjectId()).append("mensaje", "Alerta incompleta");
        alertas().insertOne(anterior);
        Document opcionesAntes = informacion();
        List<Document> indicesAntes = indices();

        ExecResult resultado = ejecutar();

        assertThat(resultado.getExitCode()).isNotZero();
        assertThat(resultado.getStdout() + resultado.getStderr()).contains("No se ha cambiado nada");
        assertThat(alertas().find().into(new ArrayList<>())).containsExactly(anterior);
        assertThat(informacion()).isEqualTo(opcionesAntes);
        assertThat(indices()).isEqualTo(indicesAntes);
    }

    @Test
    void cpNot01_unIndiceUnicoIncompatible_noSeEliminaNiSeModificaElEsquema() throws Exception {
        base().createCollection("alertas");
        Document original = valido();
        alertas().insertOne(original);
        alertas().createIndex(new Document("idCliente", 1).append("leida", 1), new IndexOptions().unique(true));
        Document opcionesAntes = informacion();
        List<Document> indicesAntes = indices();

        ExecResult resultado = ejecutar();

        assertThat(resultado.getExitCode()).isNotZero();
        assertThat(alertas().find().into(new ArrayList<>())).containsExactly(original);
        assertThat(informacion()).isEqualTo(opcionesAntes);
        assertThat(indices()).isEqualTo(indicesAntes);
    }

    @Test
    void cpNot01_unNombreDeIndiceYaOcupado_detieneLaMigracionSinCambiarNada() throws Exception {
        base().createCollection("alertas");
        alertas().createIndex(new Document("tipo", 1), new IndexOptions().name("alertas_cliente_fecha"));
        Document opcionesAntes = informacion();
        List<Document> indicesAntes = indices();

        ExecResult resultado = ejecutar();

        assertThat(resultado.getExitCode()).isNotZero();
        assertThat(informacion()).isEqualTo(opcionesAntes);
        assertThat(indices()).isEqualTo(indicesAntes);
    }
}
