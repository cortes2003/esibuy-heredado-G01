package com.esibuy.esibuy_backend.seguridad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

/** HU-14, T14.3: el codigo del tercer factor del registro en la sesion. Casos CP-3FA-55 a CP-3FA-61. */
class GestorRegistroTercerFactorTest {

    private static final String EMAIL = "ana@ejemplo.es";
    private static final String HASH = "a".repeat(64);

    private final Reloj reloj = new Reloj(Instant.parse("2026-11-25T10:00:00Z"));
    private GestorRegistroTercerFactor gestor;
    private MockHttpServletRequest peticion;

    @BeforeEach
    void preparar() {
        gestor = new GestorRegistroTercerFactor(Duration.ofMinutes(10), 5, reloj);
        peticion = new MockHttpServletRequest();
    }

    @Test
    void iniciar_guardaElPendienteDeEseCorreoSinCrearAutenticacion() { // CP-3FA-55
        gestor.iniciar(peticion, EMAIL, HASH);

        PendienteRegistroTercerFactor pendiente = gestor.vigente(peticion).orElseThrow();
        assertThat(pendiente.esDe(EMAIL)).isTrue();
        assertThat(pendiente.esDe("otra@ejemplo.es")).isFalse();
        assertThat(pendiente.toString()).doesNotContain(HASH, EMAIL);
        assertThat(peticion.getSession(false).getAttribute(EstablecedorSesion.ATRIBUTO_USUARIO)).isNull();
    }

    @Test
    void vigente_sinPendiente_noCreaSesion() { // CP-3FA-56
        assertThat(gestor.vigente(peticion)).isEmpty();
        assertThat(peticion.getSession(false)).isNull();
    }

    @Test
    void vigente_caducaALosDiezMinutosExactos() { // CP-3FA-57
        gestor.iniciar(peticion, EMAIL, HASH);

        reloj.avanzar(Duration.ofMinutes(10).minusSeconds(1));
        assertThat(gestor.vigente(peticion)).isPresent();
        reloj.avanzar(Duration.ofSeconds(1));
        assertThat(gestor.vigente(peticion)).isEmpty();
    }

    @Test
    void registrarFallo_elQuintoAgotaYDescarta() { // CP-3FA-58
        gestor.iniciar(peticion, EMAIL, HASH);

        for (int i = 0; i < 4; i++) {
            assertThat(gestor.registrarFallo(peticion)).isFalse();
        }
        assertThat(gestor.registrarFallo(peticion)).isTrue();
        assertThat(gestor.vigente(peticion)).isEmpty();
    }

    @Test
    void sustituirCodigo_reiniciaElPlazoYConservaLosFallos() { // CP-3FA-59
        gestor.iniciar(peticion, EMAIL, HASH);
        gestor.registrarFallo(peticion);
        reloj.avanzar(Duration.ofMinutes(9));

        gestor.sustituirCodigo(peticion, "b".repeat(64));
        reloj.avanzar(Duration.ofMinutes(5));

        PendienteRegistroTercerFactor pendiente = gestor.vigente(peticion).orElseThrow();
        assertThat(pendiente.hashCodigo()).isEqualTo("b".repeat(64));
        assertThat(pendiente.reenvios()).isEqualTo(1);
        assertThat(pendiente.intentosFallidos()).isEqualTo(1);
    }

    @Test
    void descartar_esIdempotenteYNoCreaSesion() { // CP-3FA-60
        gestor.descartar(peticion);
        assertThat(peticion.getSession(false)).isNull();

        gestor.iniciar(peticion, EMAIL, HASH);
        gestor.descartar(peticion);
        gestor.descartar(peticion);
        assertThat(gestor.vigente(peticion)).isEmpty();
    }

    @Test
    void losParametrosSeValidan() { // CP-3FA-61
        assertThrows(IllegalArgumentException.class, () -> new GestorRegistroTercerFactor(Duration.ZERO, 5, reloj));
        assertThrows(IllegalArgumentException.class, () -> new GestorRegistroTercerFactor(Duration.ofMinutes(1), 0, reloj));
        assertThrows(IllegalArgumentException.class, () -> new GestorRegistroTercerFactor(Duration.ofMinutes(1), 5, null));
    }

    private static final class Reloj extends Clock {
        private Instant ahora;

        Reloj(Instant inicial) {
            this.ahora = inicial;
        }

        void avanzar(Duration duracion) {
            ahora = ahora.plus(duracion);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zona) {
            return this;
        }

        @Override
        public Instant instant() {
            return ahora;
        }
    }
}
