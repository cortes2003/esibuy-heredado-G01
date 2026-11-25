package com.esibuy.esibuy_backend.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;

import com.esibuy.esibuy_backend.excepcion.CodigoError;
import com.esibuy.esibuy_backend.excepcion.DatosRegistroInvalidosException;
import com.esibuy.esibuy_backend.excepcion.DemasiadosIntentosDosFactoresException;
import com.esibuy.esibuy_backend.seguridad.GestorRegistroTercerFactor;
import com.esibuy.esibuy_backend.util.PropiedadesCorreoPrueba;

/**
 * HU-14, T14.3: el codigo por correo del registro (3FA). Casos CP-3FA-62 a CP-3FA-76. Gestor, generador y plantillas reales;
 * el notificador y la auditoria, dobles; el reloj lo mueve la prueba.
 */
@ExtendWith(MockitoExtension.class)
class ServicioRegistroTercerFactorTest {

    private static final String EMAIL = "ana.garcia@ejemplo.es";
    private static final ContextoPeticion CONTEXTO = new ContextoPeticion("203.0.113.7", "JUnit");

    @Mock
    private NotificadorCorreo notificador;
    @Mock
    private AuditoriaSeguridad auditoria;

    private final Reloj reloj = new Reloj(Instant.parse("2026-11-25T10:00:00Z"));
    private final GeneradorCodigoTercerFactor generador = new GeneradorCodigoTercerFactor("pepper-de-prueba");
    private final PlantillasCorreo plantillas = new PlantillasCorreo(PropiedadesCorreoPrueba.remoto().construir());

    private ServicioRegistroTercerFactor servicio;
    private MockHttpServletRequest peticion;

    @BeforeEach
    void preparar() {
        GestorRegistroTercerFactor gestor = new GestorRegistroTercerFactor(Duration.ofMinutes(10), 5, reloj);
        servicio = new ServicioRegistroTercerFactor(gestor, generador, notificador, plantillas, auditoria, reloj,
                Duration.ofMinutes(1), 3);
        peticion = new MockHttpServletRequest();
    }

    @SuppressWarnings("unchecked")
    private String ultimoCodigoEnviado() {
        ArgumentCaptor<Supplier<MensajeCorreo>> captor = ArgumentCaptor.forClass(Supplier.class);
        verify(notificador, atLeastOnce()).notificarDiferido(eq(EMAIL), captor.capture());
        Matcher m = Pattern.compile("\\b(\\d{6})\\b").matcher(captor.getValue().get().cuerpo());
        assertThat(m.find()).isTrue();
        return m.group(1);
    }

    private static String otroDistintoDe(String codigo) {
        return codigo.equals("000000") ? "000001" : "000000";
    }

    @Test
    void enviar_mandaElCodigoAlCorreoEscritoNormalizado() { // CP-3FA-62
        servicio.enviar(peticion, "  Ana.Garcia@Ejemplo.ES ", CONTEXTO);

        assertThat(ultimoCodigoEnviado()).matches("\\d{6}");
        verify(auditoria).registrarRegistroTercerFactorEnviado(CONTEXTO, EMAIL);
    }

    @Test
    void enviar_conUnCorreoMalFormado_es400SinMandarNada() { // CP-3FA-63
        for (String malo : new String[] {null, "", "sin-arroba", "a@b"}) {
            DatosRegistroInvalidosException e = assertThrows(DatosRegistroInvalidosException.class,
                    () -> servicio.enviar(peticion, malo, CONTEXTO));
            assertThat(e.getErrores()).containsKey("email");
        }
        verify(notificador, never()).notificarDiferido(anyString(), any());
    }

    @Test
    void verificar_conElCodigoCorrecto_devuelveTrueYNoLoConsume() { // CP-3FA-64
        servicio.enviar(peticion, EMAIL, CONTEXTO);
        String codigo = ultimoCodigoEnviado();

        assertThat(servicio.verificar(peticion, EMAIL, codigo, true, CONTEXTO)).isTrue();
        // Un error corregible en el resto del formulario no obliga a pedir otro codigo
        assertThat(servicio.verificar(peticion, EMAIL, codigo, true, CONTEXTO)).isTrue();
    }

    @Test
    void descartar_haceQueElCodigoSoloValgaUnaVez() { // CP-3FA-65
        servicio.enviar(peticion, EMAIL, CONTEXTO);
        String codigo = ultimoCodigoEnviado();
        servicio.verificar(peticion, EMAIL, codigo, true, CONTEXTO);

        servicio.descartar(peticion);

        DatosRegistroInvalidosException e = assertThrows(DatosRegistroInvalidosException.class,
                () -> servicio.verificar(peticion, EMAIL, codigo, true, CONTEXTO));
        assertThat(e.getErrores().get("codigoTercerFactor")).containsExactly(CodigoError.ACTIVACION_NO_VIGENTE);
    }

    @Test
    void verificar_sinCodigoYOpcional_devuelveFalse_ySiEsObligatorioEs400() { // CP-3FA-66
        for (String vacio : new String[] {null, "", "   "}) {
            assertThat(servicio.verificar(peticion, EMAIL, vacio, false, CONTEXTO)).isFalse();
            DatosRegistroInvalidosException e = assertThrows(DatosRegistroInvalidosException.class,
                    () -> servicio.verificar(peticion, EMAIL, vacio, true, CONTEXTO));
            assertThat(e.getErrores().get("codigoTercerFactor")).containsExactly(CodigoError.OBLIGATORIO);
        }
    }

    @Test
    void verificar_codigoIncorrecto_esCodigoIncorrectoYMantieneElPaso() { // CP-3FA-67
        servicio.enviar(peticion, EMAIL, CONTEXTO);
        String malo = otroDistintoDe(ultimoCodigoEnviado());

        DatosRegistroInvalidosException e = assertThrows(DatosRegistroInvalidosException.class,
                () -> servicio.verificar(peticion, EMAIL, malo, false, CONTEXTO));

        assertThat(e.getErrores().get("codigoTercerFactor")).containsExactly(CodigoError.CODIGO_INCORRECTO);
        verify(auditoria).registrarRegistroTercerFactorFallido(CONTEXTO, EMAIL);
    }

    @Test
    void verificar_elQuintoIncorrecto_descartaYPideEmpezarDeNuevo() { // CP-3FA-68
        servicio.enviar(peticion, EMAIL, CONTEXTO);
        String bueno = ultimoCodigoEnviado();
        String malo = otroDistintoDe(bueno);
        for (int i = 0; i < 4; i++) {
            assertThrows(DatosRegistroInvalidosException.class, () -> servicio.verificar(peticion, EMAIL, malo, false, CONTEXTO));
        }

        DatosRegistroInvalidosException e = assertThrows(DatosRegistroInvalidosException.class,
                () -> servicio.verificar(peticion, EMAIL, malo, false, CONTEXTO));
        assertThat(e.getErrores().get("codigoTercerFactor")).containsExactly(CodigoError.ACTIVACION_NO_VIGENTE);

        // Ni siquiera el codigo correcto vale ya
        assertThrows(DatosRegistroInvalidosException.class, () -> servicio.verificar(peticion, EMAIL, bueno, false, CONTEXTO));
    }

    @Test
    void verificar_codigoCaducado_esActivacionNoVigente() { // CP-3FA-69
        servicio.enviar(peticion, EMAIL, CONTEXTO);
        String codigo = ultimoCodigoEnviado();

        reloj.avanzar(Duration.ofMinutes(10));

        DatosRegistroInvalidosException e = assertThrows(DatosRegistroInvalidosException.class,
                () -> servicio.verificar(peticion, EMAIL, codigo, true, CONTEXTO));
        assertThat(e.getErrores().get("codigoTercerFactor")).containsExactly(CodigoError.ACTIVACION_NO_VIGENTE);
    }

    @Test
    void verificar_unCodigoPedidoParaOtroCorreo_noVale() { // CP-3FA-70
        servicio.enviar(peticion, EMAIL, CONTEXTO);
        String codigo = ultimoCodigoEnviado();

        DatosRegistroInvalidosException e = assertThrows(DatosRegistroInvalidosException.class,
                () -> servicio.verificar(peticion, "otra.persona@ejemplo.es", codigo, true, CONTEXTO));

        assertThat(e.getErrores().get("codigoTercerFactor")).containsExactly(CodigoError.ACTIVACION_NO_VIGENTE);
    }

    @Test
    void verificar_sinHaberPedidoNingunCodigo_esActivacionNoVigente() { // CP-3FA-71
        DatosRegistroInvalidosException e = assertThrows(DatosRegistroInvalidosException.class,
                () -> servicio.verificar(peticion, EMAIL, "123456", true, CONTEXTO));

        assertThat(e.getErrores().get("codigoTercerFactor")).containsExactly(CodigoError.ACTIVACION_NO_VIGENTE);
        assertThat(peticion.getSession(false)).isNull();
    }

    @Test
    void enviar_otraVezAntesDeUnMinuto_es429() { // CP-3FA-72
        servicio.enviar(peticion, EMAIL, CONTEXTO);
        reloj.avanzar(Duration.ofSeconds(59));

        assertThrows(DemasiadosIntentosDosFactoresException.class, () -> servicio.enviar(peticion, EMAIL, CONTEXTO));

        verify(notificador, times(1)).notificarDiferido(anyString(), any());
        verify(auditoria).registrarRegistroTercerFactorLimitado(CONTEXTO, EMAIL);
    }

    @Test
    void enviar_otraVezPasadoUnMinuto_mandaUnCodigoNuevoQueInvalidaElAnterior() { // CP-3FA-73
        servicio.enviar(peticion, EMAIL, CONTEXTO);
        String primero = ultimoCodigoEnviado();
        reloj.avanzar(Duration.ofMinutes(1));

        servicio.enviar(peticion, EMAIL, CONTEXTO);

        String segundo = ultimoCodigoEnviado();
        if (!primero.equals(segundo)) {
            assertThrows(DatosRegistroInvalidosException.class, () -> servicio.verificar(peticion, EMAIL, primero, true, CONTEXTO));
        }
        assertThat(servicio.verificar(peticion, EMAIL, segundo, true, CONTEXTO)).isTrue();
    }

    @Test
    void enviar_comoMuchoTresReenvios() { // CP-3FA-74
        servicio.enviar(peticion, EMAIL, CONTEXTO);
        for (int i = 0; i < 3; i++) {
            reloj.avanzar(Duration.ofMinutes(1));
            servicio.enviar(peticion, EMAIL, CONTEXTO);
        }
        reloj.avanzar(Duration.ofMinutes(1));

        assertThrows(DemasiadosIntentosDosFactoresException.class, () -> servicio.enviar(peticion, EMAIL, CONTEXTO));
    }

    @Test
    void enviar_aOtroCorreo_empiezaDeNuevoYElAnteriorYaNoVale() { // CP-3FA-75
        servicio.enviar(peticion, EMAIL, CONTEXTO);

        servicio.enviar(peticion, "otra.persona@ejemplo.es", CONTEXTO);

        assertThrows(DatosRegistroInvalidosException.class, () -> servicio.verificar(peticion, EMAIL, "123456", true, CONTEXTO));
    }

    @Test
    void elCorreo_llevaElCodigoLaValidezYNingunEnlace() { // CP-3FA-76
        servicio.enviar(peticion, EMAIL, CONTEXTO);
        String codigo = ultimoCodigoEnviado();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Supplier<MensajeCorreo>> captor = ArgumentCaptor.forClass(Supplier.class);
        verify(notificador).notificarDiferido(eq(EMAIL), captor.capture());
        MensajeCorreo mensaje = captor.getValue().get();

        assertThat(mensaje.cuerpo()).contains(codigo).contains("10 minutos").doesNotContain("http");
        assertThat(mensaje.asunto()).doesNotContain(codigo);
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
