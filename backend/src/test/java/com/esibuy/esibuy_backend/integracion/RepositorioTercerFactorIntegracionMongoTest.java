package com.esibuy.esibuy_backend.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.Date;
import java.util.List;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.esibuy.esibuy_backend.repositorio.RepositorioDosFactores;
import com.esibuy.esibuy_backend.repositorio.RepositorioTercerFactor;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;

/**
 * HU-14, T14.5: las operaciones atomicas del tercer factor y la desactivacion del 2FA, contra MongoDB real (con el validador de
 * init-esibuy.js). Casos CP-3FA-91 a CP-3FA-95.
 */
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class RepositorioTercerFactorIntegracionMongoTest extends IntegracionLoginBase {

    private static final String PREFIJO_EMAIL = "repo-3fa-";
    private static final Instant AHORA = Instant.parse("2026-11-25T10:00:00Z");

    @Autowired
    private MongoTemplate mongo;
    @Autowired
    private RepositorioTercerFactor repositorio;
    @Autowired
    private RepositorioDosFactores repositorioDosFactores;

    private MongoCollection<Document> usuarios;
    private ObjectId id;

    @BeforeEach
    void crearCuenta() {
        usuarios = mongo.getCollection("usuarios");
        id = new ObjectId();
        usuarios.insertOne(new Document("_id", id).append("email", PREFIJO_EMAIL + id + "@ejemplo.es")
                .append("password", "hash").append("estado", "ACTIVO").append("rol", List.of("CLIENTE"))
                .append("perfil", new Document("nombre", "Ana").append("apellidos", "Garcia")));
    }

    @AfterEach
    void limpiar() {
        usuarios.deleteMany(Filters.regex("email", "^" + PREFIJO_EMAIL));
    }

    private Document cuenta() {
        return usuarios.find(Filters.eq("_id", id)).first();
    }

    @Test
    void activar_guardaElSubdocumentoYSoloSiNoEstabaActivo() { // CP-3FA-91
        assertThat(repositorio.activar(id.toHexString(), AHORA)).isTrue();

        Document tercerFactor = cuenta().get("tercerFactor", Document.class);
        assertThat(tercerFactor.getBoolean("activo")).isTrue();
        assertThat(tercerFactor.getDate("activadoEn")).isEqualTo(Date.from(AHORA));
        assertThat(tercerFactor.keySet()).containsExactlyInAnyOrder("activo", "activadoEn");
        // Una segunda vez no hace nada
        assertThat(repositorio.activar(id.toHexString(), AHORA.plusSeconds(60))).isFalse();
        assertThat(cuenta().get("tercerFactor", Document.class).getDate("activadoEn")).isEqualTo(Date.from(AHORA));
    }

    @Test
    void desactivar_eliminaElSubdocumentoYSoloSiEstabaActivo() { // CP-3FA-92
        assertThat(repositorio.desactivar(id.toHexString())).isFalse();
        repositorio.activar(id.toHexString(), AHORA);

        assertThat(repositorio.desactivar(id.toHexString())).isTrue();

        assertThat(cuenta().get("tercerFactor")).isNull();
        assertThat(repositorio.desactivar(id.toHexString())).isFalse();
    }

    @Test
    void conUnUsuarioInexistenteODatosMalos_noHaceNadaOFallaCerrado() { // CP-3FA-93
        assertThat(repositorio.activar(new ObjectId().toHexString(), AHORA)).isFalse();
        assertThat(repositorio.desactivar(new ObjectId().toHexString())).isFalse();
        assertThrows(IllegalArgumentException.class, () -> repositorio.activar("{ $ne: null }", AHORA));
        assertThrows(IllegalArgumentException.class, () -> repositorio.desactivar(null));
        assertThrows(IllegalArgumentException.class, () -> repositorio.activar(id.toHexString(), null));
    }

    @Test
    void desactivarElDosFactores_borraElSubdocumentoEntero_yAnteriorSoloSiEstabaActivo() { // CP-3FA-94
        usuarios.updateOne(Filters.eq("_id", id), new Document("$set", new Document("dosFactores", new Document("activo", true)
                .append("secretoCifrado", "1:" + "A".repeat(43)).append("activadoEn", new Date())
                .append("codigosRecuperacion", List.of()))));

        assertThat(repositorioDosFactores.desactivar(id.toHexString())).isTrue();

        assertThat(cuenta().get("dosFactores")).isNull();
        assertThat(repositorioDosFactores.desactivar(id.toHexString())).isFalse();
    }

    @Test
    void desactivarElDosFactores_conUnaActivacionPendiente_noLaToca() { // CP-3FA-95
        repositorioDosFactores.guardarActivacionPendiente(id.toHexString(), "1:" + "A".repeat(43), AHORA);

        assertThat(repositorioDosFactores.desactivar(id.toHexString())).isFalse();
        assertThat(cuenta().get("dosFactores", Document.class).get("pendiente")).isNotNull();
    }
}
