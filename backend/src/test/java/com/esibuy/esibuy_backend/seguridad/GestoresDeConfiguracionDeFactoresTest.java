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
import org.springframework.mock.web.MockHttpSession;

import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.servicio.ResultadoAutenticacion;

/**
 * HU-14, T14.5: los dos gestores de sesion de la configuracion de factores.
 *  - GestorActivacionTercerFactor (CP-3FA-96 a CP-3FA-99): el desafio de un cambio en la cuenta vive en otro atributo que el del
 *    login, no invalida una sesion autenticada ni acorta su caducidad.
 *  - GestorConfiguracionFactores (CP-3FA-103 a CP-3FA-108): la configuracion forzada no concede nada, caduca y descarta los
 *    desafios del login.
 */
class GestoresDeConfiguracionDeFactoresTest {

    private static final Instant INICIO = Instant.parse("2026-11-25T10:00:00Z");
    private static final ResultadoAutenticacion USUARIO =
            new ResultadoAutenticacion("665f1c2e9b1e8a3d4c5b6a79", "ana@ejemplo.es", "Ana", Rol.ADMIN);

    private final Reloj reloj = new Reloj(INICIO);
    private MockHttpServletRequest peticion;

    @BeforeEach
    void preparar() {
        peticion = new MockHttpServletRequest();
    }

    // ------------------------------------------------------------------ GestorActivacionTercerFactor

    @Test
    void activacion_usaOtroAtributoQueElLogin_yUnCodigoNoValeEnElOtro() { // CP-3FA-96
        GestorActivacionTercerFactor activacion = new GestorActivacionTercerFactor(Duration.ofMinutes(10), 5, reloj);
        GestorDesafioTercerFactor login = new GestorDesafioTercerFactor(Duration.ofMinutes(10), 5, reloj);

        activacion.iniciar(peticion, USUARIO, "a".repeat(64));

        assertThat(activacion.vigente(peticion)).isPresent();
        assertThat(login.vigente(peticion)).isEmpty();
        assertThat(peticion.getSession(false).getAttribute(GestorActivacionTercerFactor.ATRIBUTO_ACTIVACION)).isNotNull();
        assertThat(peticion.getSession(false).getAttribute(GestorDesafioTercerFactor.ATRIBUTO_DESAFIO)).isNull();
    }

    @Test
    void activacion_noInvalidaUnaSesionAutenticadaNiAcortaSuCaducidad() { // CP-3FA-97
        GestorActivacionTercerFactor activacion = new GestorActivacionTercerFactor(Duration.ofMinutes(10), 5, reloj);
        MockHttpSession autenticada = new MockHttpSession();
        autenticada.setAttribute(EstablecedorSesion.ATRIBUTO_USUARIO, USUARIO);
        autenticada.setMaxInactiveInterval(900);
        peticion.setSession(autenticada);

        activacion.iniciar(peticion, USUARIO, "a".repeat(64));
        activacion.sustituirCodigo(peticion, "b".repeat(64));

        assertThat(autenticada.isInvalid()).isFalse();
        assertThat(autenticada.getAttribute(EstablecedorSesion.ATRIBUTO_USUARIO)).isEqualTo(USUARIO);
        assertThat(autenticada.getMaxInactiveInterval()).isEqualTo(900);
    }

    @Test
    void activacion_caducaSeAgotaYSeDescarta_comoElDelLogin() { // CP-3FA-98
        GestorActivacionTercerFactor activacion = new GestorActivacionTercerFactor(Duration.ofMinutes(10), 2, reloj);
        activacion.iniciar(peticion, USUARIO, "a".repeat(64));

        assertThat(activacion.registrarFallo(peticion)).isFalse();
        assertThat(activacion.registrarFallo(peticion)).isTrue();
        assertThat(activacion.vigente(peticion)).isEmpty();

        activacion.iniciar(peticion, USUARIO, "a".repeat(64));
        reloj.avanzar(Duration.ofMinutes(10));
        assertThat(activacion.vigente(peticion)).isEmpty();
    }

    @Test
    void activacion_sinDesafio_noCreaSesionYDescartarEsIdempotente() { // CP-3FA-99
        GestorActivacionTercerFactor activacion = new GestorActivacionTercerFactor(Duration.ofMinutes(10), 5, reloj);

        assertThat(activacion.vigente(peticion)).isEmpty();
        activacion.descartar(peticion);

        assertThat(peticion.getSession(false)).isNull();
    }

    // ------------------------------------------------------------------ GestorConfiguracionFactores

    @Test
    void configuracion_iniciar_noConcedeSesionYGuardaLoQueYaSeSupero() { // CP-3FA-103
        GestorConfiguracionFactores gestor = new GestorConfiguracionFactores(Duration.ofMinutes(10), reloj);

        gestor.iniciar(peticion, USUARIO, true);

        DesafioConfiguracionFactores configuracion = gestor.vigente(peticion).orElseThrow();
        assertThat(configuracion.segundoFactorSuperado()).isTrue();
        assertThat(configuracion.tercerFactorSuperado()).isFalse();
        assertThat(peticion.getSession(false).getAttribute(EstablecedorSesion.ATRIBUTO_USUARIO)).isNull();
        assertThat(peticion.getSession(false).getAttribute("SPRING_SECURITY_CONTEXT")).isNull();
    }

    @Test
    void configuracion_marcarSuperados_actualizaLaConfiguracion() { // CP-3FA-104
        GestorConfiguracionFactores gestor = new GestorConfiguracionFactores(Duration.ofMinutes(10), reloj);
        gestor.iniciar(peticion, USUARIO, false);

        gestor.marcarSegundoFactorSuperado(peticion);
        gestor.marcarTercerFactorSuperado(peticion);

        DesafioConfiguracionFactores configuracion = gestor.vigente(peticion).orElseThrow();
        assertThat(configuracion.segundoFactorSuperado()).isTrue();
        assertThat(configuracion.tercerFactorSuperado()).isTrue();
    }

    @Test
    void configuracion_caducaALosDiezMinutosExactos() { // CP-3FA-105
        GestorConfiguracionFactores gestor = new GestorConfiguracionFactores(Duration.ofMinutes(10), reloj);
        gestor.iniciar(peticion, USUARIO, false);

        reloj.avanzar(Duration.ofMinutes(10).minusSeconds(1));
        assertThat(gestor.vigente(peticion)).isPresent();
        reloj.avanzar(Duration.ofSeconds(1));
        assertThat(gestor.vigente(peticion)).isEmpty();
    }

    @Test
    void configuracion_iniciar_descartaLosDesafiosDelLoginDeUnIntentoAnterior() { // CP-3FA-106
        GestorConfiguracionFactores gestor = new GestorConfiguracionFactores(Duration.ofMinutes(10), reloj);
        MockHttpSession sesion = new MockHttpSession();
        sesion.setAttribute(GestorDesafioSegundoFactor.ATRIBUTO_DESAFIO, "pendiente");
        sesion.setAttribute(GestorDesafioTercerFactor.ATRIBUTO_DESAFIO, "pendiente");
        sesion.setAttribute(GestorActivacionTercerFactor.ATRIBUTO_ACTIVACION, "pendiente");
        peticion.setSession(sesion);

        gestor.iniciar(peticion, USUARIO, false);

        assertThat(sesion.getAttribute(GestorDesafioSegundoFactor.ATRIBUTO_DESAFIO)).isNull();
        assertThat(sesion.getAttribute(GestorDesafioTercerFactor.ATRIBUTO_DESAFIO)).isNull();
        assertThat(sesion.getAttribute(GestorActivacionTercerFactor.ATRIBUTO_ACTIVACION)).isNull();
    }

    @Test
    void configuracion_iniciar_conUnaSesionAutenticadaNoLaHereda() { // CP-3FA-107
        GestorConfiguracionFactores gestor = new GestorConfiguracionFactores(Duration.ofMinutes(10), reloj);
        MockHttpSession autenticada = new MockHttpSession();
        autenticada.setAttribute(EstablecedorSesion.ATRIBUTO_USUARIO, USUARIO);
        peticion.setSession(autenticada);

        gestor.iniciar(peticion, USUARIO, false);

        assertThat(autenticada.isInvalid()).isTrue();
        assertThat(peticion.getSession(false).getAttribute(EstablecedorSesion.ATRIBUTO_USUARIO)).isNull();
    }

    @Test
    void configuracion_sinConfiguracion_noCreaSesion_yLosParametrosSeValidan() { // CP-3FA-108
        GestorConfiguracionFactores gestor = new GestorConfiguracionFactores(Duration.ofMinutes(10), reloj);

        assertThat(gestor.vigente(peticion)).isEmpty();
        gestor.descartar(peticion);
        gestor.marcarSegundoFactorSuperado(peticion);

        assertThat(peticion.getSession(false)).isNull();
        assertThrows(IllegalArgumentException.class, () -> new GestorConfiguracionFactores(Duration.ZERO, reloj));
        assertThrows(IllegalArgumentException.class, () -> new GestorConfiguracionFactores(Duration.ofMinutes(1), null));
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
