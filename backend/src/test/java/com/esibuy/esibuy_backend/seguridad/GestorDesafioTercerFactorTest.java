package com.esibuy.esibuy_backend.seguridad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.servicio.ResultadoAutenticacion;

/**
 * HU-14, T14.2: ciclo de vida del desafio del tercer factor en la sesion. Casos CP-3FA-09 a CP-3FA-18.
 * No concede sesion, caduca a los 10 minutos exactos del ultimo codigo, se agota a los 5 codigos incorrectos (aunque se
 * reenvie) y solo guarda el hash.
 */
class GestorDesafioTercerFactorTest {

    private static final Instant INICIO = Instant.parse("2026-11-25T10:00:00Z");
    private static final ResultadoAutenticacion USUARIO =
            new ResultadoAutenticacion("665f1c2e9b1e8a3d4c5b6a79", "ana@ejemplo.es", "Ana", Rol.ADMIN);
    private static final String HASH = "a".repeat(64);

    private final MutableClock reloj = new MutableClock(INICIO);
    private GestorDesafioTercerFactor gestor;
    private MockHttpServletRequest peticion;

    @BeforeEach
    void preparar() {
        gestor = new GestorDesafioTercerFactor(Duration.ofMinutes(10), 5, reloj);
        peticion = new MockHttpServletRequest();
    }

    @Test
    void iniciar_guardaElDesafioSinConcederSesion() { // CP-3FA-09
        gestor.iniciar(peticion, USUARIO, HASH);

        assertThat(gestor.vigente(peticion)).isPresent();
        assertThat(peticion.getSession(false).getAttribute(EstablecedorSesion.ATRIBUTO_USUARIO)).isNull();
        assertThat(peticion.getSession(false).getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY))
                .isNull();
    }

    @Test
    void vigente_sinDesafio_noCreaSesion() { // CP-3FA-10
        assertThat(gestor.vigente(peticion)).isEmpty();
        assertThat(peticion.getSession(false)).isNull();
    }

    @Test
    void vigente_caducaALosDiezMinutosExactos() { // CP-3FA-11
        gestor.iniciar(peticion, USUARIO, HASH);

        reloj.avanzar(Duration.ofMinutes(10).minusSeconds(1));
        assertThat(gestor.vigente(peticion)).isPresent();

        reloj.avanzar(Duration.ofSeconds(1));
        assertThat(gestor.vigente(peticion)).isEmpty();
        // y queda eliminado
        assertThat(peticion.getSession(false).getAttribute(GestorDesafioTercerFactor.ATRIBUTO_DESAFIO)).isNull();
    }

    @Test
    void registrarFallo_elQuintoAgotaYDescarta() { // CP-3FA-12
        gestor.iniciar(peticion, USUARIO, HASH);

        for (int i = 0; i < 4; i++) {
            assertThat(gestor.registrarFallo(peticion)).isFalse();
        }
        assertThat(gestor.vigente(peticion).orElseThrow().intentosFallidos()).isEqualTo(4);
        assertThat(gestor.registrarFallo(peticion)).isTrue();
        assertThat(gestor.vigente(peticion)).isEmpty();
    }

    @Test
    void registrarFallo_noAlargaLaCaducidad() { // CP-3FA-13
        gestor.iniciar(peticion, USUARIO, HASH);
        reloj.avanzar(Duration.ofMinutes(9));
        gestor.registrarFallo(peticion);
        reloj.avanzar(Duration.ofMinutes(1));

        assertThat(gestor.vigente(peticion)).isEmpty();
    }

    @Test
    void sustituirCodigo_cambiaElHashReiniciaElPlazoYConservaLosFallos() { // CP-3FA-14
        gestor.iniciar(peticion, USUARIO, HASH);
        gestor.registrarFallo(peticion);
        reloj.avanzar(Duration.ofMinutes(9));

        gestor.sustituirCodigo(peticion, "b".repeat(64));
        reloj.avanzar(Duration.ofMinutes(5));

        DesafioTercerFactor desafio = gestor.vigente(peticion).orElseThrow();
        assertThat(desafio.hashCodigo()).isEqualTo("b".repeat(64));
        assertThat(desafio.reenvios()).isEqualTo(1);
        assertThat(desafio.intentosFallidos()).isEqualTo(1);
    }

    @Test
    void descartar_esIdempotenteYNoCreaSesion() { // CP-3FA-15
        gestor.descartar(peticion);
        assertThat(peticion.getSession(false)).isNull();

        gestor.iniciar(peticion, USUARIO, HASH);
        gestor.descartar(peticion);
        gestor.descartar(peticion);
        assertThat(gestor.vigente(peticion)).isEmpty();
    }

    @Test
    void iniciar_conUnaSesionAutenticadaDeOtroUsuario_noLaHereda() { // CP-3FA-16
        MockHttpSession autenticada = new MockHttpSession();
        autenticada.setAttribute(EstablecedorSesion.ATRIBUTO_USUARIO, USUARIO);
        peticion.setSession(autenticada);

        gestor.iniciar(peticion, USUARIO, HASH);

        assertThat(autenticada.isInvalid()).isTrue();
        assertThat(peticion.getSession(false).getAttribute(EstablecedorSesion.ATRIBUTO_USUARIO)).isNull();
    }

    @Test
    void iniciar_eliminaElDesafioDelSegundoFactor() { // CP-3FA-17
        MockHttpSession sesion = new MockHttpSession();
        sesion.setAttribute(GestorDesafioSegundoFactor.ATRIBUTO_DESAFIO, "pendiente");
        peticion.setSession(sesion);

        gestor.iniciar(peticion, USUARIO, HASH);

        assertThat(sesion.getAttribute(GestorDesafioSegundoFactor.ATRIBUTO_DESAFIO)).isNull();
    }

    @Test
    void elDesafio_noMuestraElHashEnSuTextoYLosParametrosSeValidan() { // CP-3FA-18
        gestor.iniciar(peticion, USUARIO, HASH);
        assertThat(gestor.vigente(peticion).orElseThrow().toString()).doesNotContain(HASH);

        assertThrows(IllegalArgumentException.class, () -> new GestorDesafioTercerFactor(Duration.ZERO, 5, reloj));
        assertThrows(IllegalArgumentException.class,
                () -> new GestorDesafioTercerFactor(Duration.ofMinutes(10), 0, reloj));
    }

    /** Reloj que solo se mueve cuando la prueba lo avanza. */
    private static final class MutableClock extends Clock {
        private Instant ahora;

        MutableClock(Instant inicial) {
            this.ahora = inicial;
        }

        void avanzar(Duration duracion) {
            ahora = ahora.plus(duracion);
        }

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zona) {
            return this;
        }

        @Override
        public Instant instant() {
            return ahora;
        }
    }
}
