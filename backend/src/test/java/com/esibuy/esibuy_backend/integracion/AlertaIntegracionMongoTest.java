package com.esibuy.esibuy_backend.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.stream.Stream;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.esibuy.esibuy_backend.modelo.Alerta;
import com.esibuy.esibuy_backend.modelo.TipoAlerta;
import com.esibuy.esibuy_backend.repositorio.RepositorioAlerta;
import com.mongodb.MongoWriteException;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.CountOptions;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Updates;

@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class AlertaIntegracionMongoTest extends IntegracionLoginBase {

    private static final Instant FECHA = Instant.parse("2026-11-23T10:00:00Z");
    private static final Document INDICE_FECHA = new Document("idCliente", 1).append("fecha", -1).append("_id", -1);
    private static final Document INDICE_LEIDA = new Document("idCliente", 1).append("leida", 1);

    @Autowired
    private MongoTemplate mongo;
    @Autowired
    private RepositorioAlerta repositorio;

    private final ObjectId cliente = new ObjectId();
    private final ObjectId otroCliente = new ObjectId();
    private final ObjectId producto = new ObjectId();
    private final ObjectId idDocumento = new ObjectId();

    private MongoCollection<Document> alertas() {
        return mongo.getCollection("alertas");
    }

    private Document valido() {
        return new Document("_id", idDocumento).append("idCliente", cliente).append("idProducto", producto)
                .append("tipo", "NUEVO_PRODUCTO").append("mensaje", "Nuevo producto en una categoria favorita")
                .append("fecha", Date.from(FECHA)).append("leida", false);
    }

    @AfterEach
    void limpiarAlertasDePrueba() {
        alertas().deleteMany(Filters.or(Filters.in("idCliente", cliente, otroCliente), Filters.eq("_id", idDocumento)));
    }

    @ParameterizedTest
    @EnumSource(TipoAlerta.class)
    void cpNot01_guardarYRecuperar_conservaLosDatosYUsaLosTiposBsonCorrectos(TipoAlerta tipo) {
        Alerta guardada = repositorio.save(new Alerta(cliente.toHexString(), producto.toHexString(),
                tipo, "Hay novedades en este producto", FECHA));

        Document documento = alertas().find(Filters.eq("_id", new ObjectId(guardada.getId()))).first();
        assertThat(documento).containsEntry("idCliente", cliente).containsEntry("idProducto", producto)
                .containsEntry("tipo", tipo.name()).containsEntry("fecha", Date.from(FECHA)).containsEntry("leida", false)
                .doesNotContainKey("_class");
        Alerta recuperada = repositorio.findById(guardada.getId()).orElseThrow();
        assertThat(recuperada.getIdCliente()).isEqualTo(cliente.toHexString());
        assertThat(recuperada.getIdProducto()).isEqualTo(producto.toHexString());
        assertThat(recuperada.getTipo()).isEqualTo(tipo);
        assertThat(recuperada.getMensaje()).isEqualTo("Hay novedades en este producto");
        assertThat(recuperada.getFecha()).isEqualTo(FECHA);
        assertThat(recuperada.isLeida()).isFalse();
    }

    @Test
    void cpNot01_unEstadoLeidoGuardado_seRecuperaSinCambiarLosDemasDatos() {
        Document original = valido().append("leida", true);
        alertas().insertOne(original);

        Alerta recuperada = repositorio.findById(idDocumento.toHexString()).orElseThrow();

        assertThat(recuperada.isLeida()).isTrue();
        assertThat(alertas().find(Filters.eq("_id", idDocumento)).first()).isEqualTo(original);
    }

    @Test
    void cpNot01_sePermitenAvisosDistintosDelMismoTipoYProducto() {
        Alerta primera = repositorio.save(new Alerta(cliente.toHexString(), producto.toHexString(),
                TipoAlerta.BAJADA_PRECIO, "Primera bajada de precio", FECHA));
        Alerta segunda = repositorio.save(new Alerta(cliente.toHexString(), producto.toHexString(),
                TipoAlerta.BAJADA_PRECIO, "Otra bajada de precio", FECHA.plusSeconds(60)));

        assertThat(primera.getId()).isNotEqualTo(segunda.getId());
        assertThat(alertas().countDocuments(Filters.eq("idCliente", cliente))).isEqualTo(2);
    }

    @Test
    void cpNot01_elLimiteUnicodeDelMensaje_coincideEnJavaYMongoDb() {
        String mensaje = "\uD83D\uDCE6".repeat(500);
        Alerta guardada = repositorio.save(new Alerta(cliente.toHexString(), producto.toHexString(),
                TipoAlerta.NUEVO_PRODUCTO, mensaje, FECHA));

        assertThat(repositorio.findById(guardada.getId()).orElseThrow().getMensaje()).isEqualTo(mensaje);
        MongoWriteException error = assertThrows(MongoWriteException.class,
                () -> alertas().insertOne(valido().append("mensaje", mensaje + "x")));
        assertThat(error.getCode()).isEqualTo(121);
    }

    private static Stream<Arguments> camposInvalidos() {
        return Stream.of(
                Arguments.of("_id", "64b7f0c2a1b2c3d4e5f60001"),
                Arguments.of("idCliente", "64b7f0c2a1b2c3d4e5f60001"),
                Arguments.of("idCliente", null),
                Arguments.of("idProducto", "64b7f0c2a1b2c3d4e5f60718"),
                Arguments.of("idProducto", null),
                Arguments.of("tipo", "TIPO_DESCONOCIDO"),
                Arguments.of("tipo", null),
                Arguments.of("mensaje", ""),
                Arguments.of("mensaje", "   "),
                Arguments.of("mensaje", "x".repeat(501)),
                Arguments.of("mensaje", 7),
                Arguments.of("mensaje", null),
                Arguments.of("fecha", "2026-11-23"),
                Arguments.of("fecha", null),
                Arguments.of("leida", "false"),
                Arguments.of("leida", 0),
                Arguments.of("leida", null));
    }

    @ParameterizedTest(name = "CP-NOT-01: campo {0}, valor {1}")
    @MethodSource("camposInvalidos")
    void cpNot01_elEsquemaRechazaTiposYValoresInvalidos(String campo, Object valor) {
        MongoWriteException error = assertThrows(MongoWriteException.class,
                () -> alertas().insertOne(valido().append(campo, valor)));

        assertThat(error.getCode()).isEqualTo(121);
        assertThat(alertas().countDocuments(Filters.eq("idCliente", cliente))).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"idCliente", "idProducto", "tipo", "mensaje", "fecha", "leida"})
    void cpNot01_elEsquemaExigeLosCamposObligatorios(String campo) {
        Document documento = valido();
        documento.remove(campo);

        MongoWriteException error = assertThrows(MongoWriteException.class, () -> alertas().insertOne(documento));

        assertThat(error.getCode()).isEqualTo(121);
        assertThat(alertas().countDocuments(Filters.eq("_id", idDocumento))).isZero();
    }

    @Test
    void cpNot01_unaActualizacionInvalida_conservaLaAlertaOriginal() {
        Document original = valido();
        alertas().insertOne(original);

        MongoWriteException error = assertThrows(MongoWriteException.class,
                () -> alertas().updateOne(Filters.eq("_id", idDocumento), Updates.set("leida", "true")));

        assertThat(error.getCode()).isEqualTo(121);
        assertThat(alertas().find(Filters.eq("_id", idDocumento)).first()).isEqualTo(original);
    }

    @Test
    void cpNot01_existenIndicesParaListadoYNoLeidas_sinBorradoAutomatico() {
        List<Document> indices = alertas().listIndexes().into(new ArrayList<>());

        assertThat(indices).anySatisfy(indice -> assertThat(indice).containsEntry("key", INDICE_FECHA))
                .anySatisfy(indice -> assertThat(indice).containsEntry("key", INDICE_LEIDA));
        assertThat(indices).allSatisfy(indice -> assertThat(indice).doesNotContainKey("expireAfterSeconds"));
        assertThat(indices).filteredOn(indice -> List.of("alertas_cliente_fecha", "alertas_cliente_leida")
                        .contains(indice.getString("name")))
                .allSatisfy(indice -> assertThat(indice.getBoolean("unique", false)).isFalse());
    }

    @Test
    void cpNot01_losIndicesPermitenOrdenarYContarPorCliente_sinMezclarSusAlertas() {
        ObjectId primera = new ObjectId("64b700000000000000000001");
        ObjectId segunda = new ObjectId("64b700000000000000000002");
        ObjectId reciente = new ObjectId("64b700000000000000000003");
        alertas().insertMany(List.of(
                valido().append("_id", primera).append("leida", true),
                valido().append("_id", segunda),
                valido().append("_id", reciente).append("fecha", Date.from(FECHA.plusSeconds(60))),
                valido().append("_id", new ObjectId()).append("idCliente", otroCliente)
                        .append("fecha", Date.from(FECHA.plusSeconds(120)))));

        List<Document> propias = alertas().find(Filters.eq("idCliente", cliente))
                .sort(new Document("fecha", -1).append("_id", -1)).hint(INDICE_FECHA).into(new ArrayList<>());

        assertThat(propias).extracting(documento -> documento.getObjectId("_id"))
                .containsExactly(reciente, segunda, primera);
        assertThat(alertas().countDocuments(Filters.and(Filters.eq("idCliente", cliente), Filters.eq("leida", false)),
                new CountOptions().hint(INDICE_LEIDA))).isEqualTo(2);
    }
}
