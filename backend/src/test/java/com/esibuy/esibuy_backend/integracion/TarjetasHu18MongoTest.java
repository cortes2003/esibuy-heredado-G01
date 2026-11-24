package com.esibuy.esibuy_backend.integracion;

import static org.assertj.core.api.Assertions.*;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;
import org.testcontainers.utility.MountableFile;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.repository.support.MongoRepositoryFactory;
import com.mongodb.client.MongoClients;
import com.esibuy.esibuy_backend.dto.MetodoPagoAltaDTO;
import com.esibuy.esibuy_backend.modelo.MetodoPago;
import com.esibuy.esibuy_backend.repositorio.RepositorioMetodoPago;
import com.esibuy.esibuy_backend.seguridad.CifradorTarjetas;
import com.esibuy.esibuy_backend.servicio.ServicioMetodoPago;

/** CP-TAR-09/10: persistencia y migracion real exclusivamente en un contenedor aislado. */
@Testcontainers(disabledWithoutDocker = true)
class TarjetasHu18MongoTest {
    @Container
    static MongoDBContainer mongo = new MongoDBContainer("mongo:7.0")
            .withCopyFileToContainer(MountableFile.forHostPath(Path.of("scripts_auxiliares/migracion-tarjetas-hu18.js")),
                    "/tmp/hu18.js");

    @Test void cpPag07_persistenciaContactosSinDatosEnClaro() {
        try (var cliente = MongoClients.create(mongo.getReplicaSetUrl())) {
            var template = new MongoTemplate(cliente, "hu17_contactos");
            var repositorio = new MongoRepositoryFactory(template).getRepository(RepositorioMetodoPago.class);
            String clave = java.util.Base64.getEncoder().encodeToString(new byte[32]);
            var servicio = new ServicioMetodoPago(repositorio, Clock.systemUTC(), new CifradorTarjetas(clave),
                    new com.esibuy.esibuy_backend.seguridad.CifradorContactosPago(clave));
            String propietario = new ObjectId().toHexString();
            for (var tipo : List.of(com.esibuy.esibuy_backend.modelo.TipoMetodoPago.PAYPAL,
                    com.esibuy.esibuy_backend.modelo.TipoMetodoPago.BIZUM)) {
                var alta = new MetodoPagoAltaDTO(null, null, null, null, tipo,
                        tipo == com.esibuy.esibuy_backend.modelo.TipoMetodoPago.PAYPAL ? "prueba@example.test" : null,
                        tipo == com.esibuy.esibuy_backend.modelo.TipoMetodoPago.BIZUM ? "612345678" : null);
                var dto = servicio.anadir(propietario, alta);
                var documento = template.getCollection("metodosPago").find(new Document("_id", new ObjectId(dto.id()))).first();
                assertThat(documento.toJson()).doesNotContain("prueba@example.test", "612345678");
                assertThat(documento.getString("contactoCifrado")).startsWith("v1:");
                assertThat(repositorio.findById(dto.id()).orElseThrow().getTipo()).isEqualTo(tipo);
                assertThat(repositorio.buscarDelCliente(new ObjectId(dto.id()), new ObjectId())).isEmpty();
            }
        }
    }

    @Test void cpTar09_persistenciaCifradaYConsultaPorPropietario() {
        try (var cliente = MongoClients.create(mongo.getReplicaSetUrl())) {
            var template = new MongoTemplate(cliente, "hu18_persistencia");
            var repositorio = new MongoRepositoryFactory(template).getRepository(RepositorioMetodoPago.class);
            var cifrador = new CifradorTarjetas(java.util.Base64.getEncoder().encodeToString(new byte[32]));
            var servicio = new ServicioMetodoPago(repositorio, Clock.systemUTC(), cifrador);
            String propietario = new ObjectId().toHexString();
            var primera = servicio.anadir(propietario, new MetodoPagoAltaDTO("Prueba", "4242424242424242", "12/99", "123"));
            var segunda = servicio.anadir(propietario, new MetodoPagoAltaDTO("Prueba", "5555555555554242", "12/99", "123"));
            assertThat(primera.id()).isNotEqualTo(segunda.id());
            var documentos = template.getCollection("metodosPago").find().into(new ArrayList<>());
            assertThat(documentos).hasSize(2);
            for (Document documento : documentos) {
                assertThat(documento.toJson()).doesNotContain("4242424242424242", "5555555555554242", "cvv");
                assertThat(documento.getString("numeroCifrado")).startsWith("v1:");
            }
            assertThat(repositorio.buscarDelCliente(new ObjectId(primera.id()), new ObjectId())).isEmpty();
            MetodoPago leida = repositorio.buscarDelCliente(new ObjectId(primera.id()), new ObjectId(propietario)).orElseThrow();
            assertThat(cifrador.descifrar(leida.getNumeroCifrado(), leida.getId())).isEqualTo("4242424242424242");
        }
    }

    @Test void cpTar10_migracionDryRunIdempotenciaEHistoricos() throws Exception {
        try (var cliente = MongoClients.create(mongo.getReplicaSetUrl())) {
            var bd = cliente.getDatabase("hu18_migracion");
            var tarjetas = bd.getCollection("metodosPago");
            ObjectId id = new ObjectId();
            tarjetas.insertMany(List.of(new Document("_id", id).append("ultimosDigitos", "4242"),
                    new Document("ultimosDigitos", "4242").append("numeroCifrado", "v1:prueba")));
            var pedido = new Document("_id", new ObjectId()).append("idMetodoPago", id).append("datoHistorico", "conservar");
            bd.getCollection("pedidos").insertOne(pedido);
            var pago = new Document("idPedido", pedido.getObjectId("_id")).append("ultimosDigitos", "4242");
            bd.getCollection("pagos").insertOne(pago);
            var template = new MongoTemplate(cliente, "hu18_migracion");
            assertThat(template.findById(id, MetodoPago.class).isPendienteRegistro()).isTrue();
            var antes = tarjetas.find().into(new ArrayList<>());
            ejecutar(false);
            assertThat(tarjetas.find().into(new ArrayList<>())).isEqualTo(antes);
            ejecutar(true);
            var despues = tarjetas.find().into(new ArrayList<>());
            assertThat(tarjetas.find(new Document("_id", id)).first().getBoolean("pendienteRegistro")).isTrue();
            assertThat(tarjetas.countDocuments(new Document("pendienteRegistro", true))).isEqualTo(1);
            String repetida = ejecutar(true);
            assertThat(repetida).contains("\"modificadas\":0");
            assertThat(tarjetas.find().into(new ArrayList<>())).isEqualTo(despues);
            assertThat(bd.getCollection("pedidos").find().first()).isEqualTo(pedido);
            assertThat(bd.getCollection("pagos").find().first()).isEqualTo(pago);
        }
    }

    private String ejecutar(boolean aplicar) throws Exception {
        var resultado = mongo.execInContainer("mongosh", "mongodb://localhost:27017/hu18_migracion", "--quiet",
                "--eval", "globalThis.HU18_APLICAR=" + aplicar, "--file", "/tmp/hu18.js");
        assertThat(resultado.getExitCode()).isZero();
        return resultado.getStdout();
    }
}
