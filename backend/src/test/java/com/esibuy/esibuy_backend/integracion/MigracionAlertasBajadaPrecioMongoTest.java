package com.esibuy.esibuy_backend.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;
import org.testcontainers.utility.MountableFile;

import com.mongodb.MongoWriteException;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.IndexOptions;

@Testcontainers(disabledWithoutDocker = true)
class MigracionAlertasBajadaPrecioMongoTest {
    @Container
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:7.0")
            .withCopyFileToContainer(MountableFile.forHostPath(Path.of("scripts_auxiliares",
                    "migracion-alertas-bajada-precio.js")), "/tmp/migracion.js");
    private static MongoClient cliente;

    @BeforeAll
    static void conectar() { cliente = MongoClients.create(MONGO.getReplicaSetUrl("ESIBuy")); }

    @AfterAll
    static void cerrar() { if (cliente != null) cliente.close(); }

    private MongoDatabase base() { return cliente.getDatabase("ESIBuy"); }

    @BeforeEach
    void preparar() { base().getCollection("alertas").drop(); }

    private ExecResult ejecutar() throws Exception {
        return MONGO.execInContainer("mongosh", "--quiet", "--file", "/tmp/migracion.js");
    }

    private void migrar() throws Exception {
        var resultado = ejecutar();
        assertThat(resultado.getExitCode()).as(resultado.getStdout() + resultado.getStderr()).isZero();
    }

    private Document alerta() {
        return new Document("idCliente", new ObjectId()).append("idProducto", new ObjectId())
                .append("tipo", "NUEVO_PRODUCTO").append("mensaje", "Aviso anterior")
                .append("fecha", new Date()).append("leida", false);
    }

    private Document bajada() {
        return alerta().append("tipo", "BAJADA_PRECIO").append("idCambioPrecio", UUID.randomUUID().toString())
                .append("precioAnterior", 100.0).append("precioNuevo", 80.0);
    }

    @Test
    void cpNot03_migracionIdempotenteConservaAlertasEIndicesAnteriores() throws Exception {
        var alertas = base().getCollection("alertas");
        Document anterior = alerta();
        alertas.insertOne(anterior);
        alertas.createIndex(new Document("fecha", -1), new IndexOptions().name("indice_anterior"));
        migrar();
        var indices = alertas.listIndexes().into(new ArrayList<>());
        var opciones = base().listCollections().filter(new Document("name", "alertas")).first();
        migrar();
        assertThat(alertas.find().into(new ArrayList<>())).containsExactly(anterior);
        assertThat(alertas.listIndexes().into(new ArrayList<>())).isEqualTo(indices);
        assertThat(base().listCollections().filter(new Document("name", "alertas")).first()).isEqualTo(opciones);
        assertThat(indices).anySatisfy(indice -> assertThat(indice).containsEntry("name", "indice_anterior"));
        assertThat(indices).anySatisfy(indice -> assertThat(indice)
                .containsEntry("name", "alertas_cliente_producto_cambio").containsEntry("unique", true)
                .containsEntry("partialFilterExpression", new Document("idCambioPrecio", new Document("$type", "string"))));
    }

    @Test
    void cpNot03_nuevaColeccionRechazaHistorialIncompletoYClaveDuplicada() throws Exception {
        migrar();
        var alertas = base().getCollection("alertas");
        Document valido = bajada();
        alertas.insertOne(valido);
        Document duplicado = new Document(valido);
        duplicado.remove("_id");
        assertThat(assertThrows(MongoWriteException.class, () -> alertas.insertOne(duplicado)).getCode()).isEqualTo(11000);
        Document incompleto = bajada();
        incompleto.remove("precioAnterior");
        assertThat(assertThrows(MongoWriteException.class, () -> alertas.insertOne(incompleto)).getCode()).isEqualTo(121);
        assertThat(assertThrows(MongoWriteException.class,
                () -> alertas.insertOne(bajada().append("precioNuevo", -1))).getCode()).isEqualTo(121);
        alertas.insertOne(alerta());
        alertas.insertOne(alerta());
    }

    @Test
    void cpNot03_duplicadosExistentesDetienenLaMigracionSinEliminarDocumentos() throws Exception {
        var alertas = base().getCollection("alertas");
        Document primero = bajada();
        Document segundo = new Document(primero);
        alertas.insertMany(List.of(primero, segundo));
        var antes = alertas.find().into(new ArrayList<>());
        var indices = alertas.listIndexes().into(new ArrayList<>());
        var opciones = base().listCollections().filter(new Document("name", "alertas")).first();
        assertThat(ejecutar().getExitCode()).isNotZero();
        assertThat(alertas.find().into(new ArrayList<>())).isEqualTo(antes);
        assertThat(alertas.listIndexes().into(new ArrayList<>())).isEqualTo(indices);
        assertThat(base().listCollections().filter(new Document("name", "alertas")).first()).isEqualTo(opciones);
    }

    @Test
    void cpNot03_indiceIncompatibleDetieneLaMigracionSinModificarlo() throws Exception {
        var alertas = base().getCollection("alertas");
        alertas.insertOne(alerta());
        alertas.createIndex(new Document("idCliente", 1).append("idProducto", 1).append("idCambioPrecio", 1));
        var antes = base().listCollections().filter(new Document("name", "alertas")).first();
        var indices = alertas.listIndexes().into(new ArrayList<>());
        assertThat(ejecutar().getExitCode()).isNotZero();
        assertThat(base().listCollections().filter(new Document("name", "alertas")).first()).isEqualTo(antes);
        assertThat(alertas.listIndexes().into(new ArrayList<>())).isEqualTo(indices);
    }
}
