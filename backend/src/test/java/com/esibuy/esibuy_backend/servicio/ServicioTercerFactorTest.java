package com.esibuy.esibuy_backend.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.function.Supplier;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;

import com.esibuy.esibuy_backend.excepcion.CodigoError;
import com.esibuy.esibuy_backend.excepcion.DatosDosFactoresInvalidosException;
import com.esibuy.esibuy_backend.excepcion.DemasiadosIntentosDosFactoresException;
import com.esibuy.esibuy_backend.excepcion.SegundoFactorNoVigenteException;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.seguridad.GestorDesafioTercerFactor;
import com.esibuy.esibuy_backend.util.PropiedadesCorreoPrueba;

/**
 * HU-14, T14.2: el tercer factor del login (codigo por correo). Casos CP-3FA-19 a CP-3FA-36. Gestor, generador y plantillas
 * reales; el notificador y la auditoria son dobles, y el reloj lo mueve la prueba.
 */
@ExtendWith(MockitoExtension.class)
class ServicioTercerFactorTest {

    private static final ResultadoAutenticacion USUARIO =
            new ResultadoAutenticacion("665f1c2e9b1e8a3d4c5b6a79", "ana@ejemplo.es", "Ana", Rol.VENDEDOR);
    private static final ContextoPeticion CONTEXTO = new ContextoPeticion("203.0.113.7", "JUnit");

    @Mock
    private NotificadorCorreo notificador;
    @Mock
    private AuditoriaSeguridad auditoria;

    private final Reloj reloj = new Reloj(Instant.parse("2026-11-25T10:00:00Z"));
    private final GeneradorCodigoTercerFactor generador = new GeneradorCodigoTercerFactor("pepper-de-prueba");
    private final PlantillasCorreo plantillas = new PlantillasCorreo(PropiedadesCorreoPrueba.remoto().construir());

    private GestorDesafioTercerFactor gestor;
    private ServicioTercerFactor servicio;
    private MockHttpServletRequest peticion;

    @BeforeEach
    void preparar() {
        gestor = new GestorDesafioTercerFactor(Duration.ofMinutes(10), 5, reloj);
        servicio = new ServicioTercerFactor(gestor, generador, notificador, plantillas, auditoria, reloj,
                Duration.ofMinutes(1), 3);
        peticion = new MockHttpServletRequest();
    }

    /** Ejecuta el envio diferido y devuelve el codigo que llevaba el correo. */
    @SuppressWarnings("unchecked")
    private String codigoEnviado() {
        ArgumentCaptor<Supplier<MensajeCorreo>> captor = ArgumentCaptor.forClass(Supplier.class);
        verify(notificador, org.mockito.Mockito.atLeastOnce()).notificarDiferido(eq(USUARIO.email()), captor.capture());
        MensajeCorreo mensaje = captor.getValue().get();
        assertThat(mensaje.destinatario()).isEqualTo(USUARIO.email());
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\b(\\d{6})\\b").matcher(mensaje.cuerpo());
        assertThat(m.find()).isTrue();
        return m.group(1);
    }

    @Test
    void iniciar_mandaElCodigoAlCorreoDeLaCuentaYGuardaSoloElHash() { // CP-3FA-19
        servicio.iniciar(peticion, USUARIO, CONTEXTO);

        String codigo = codigoEnviado();
        String hashGuardado = gestor.vigente(peticion).orElseThrow().hashCodigo();
        assertThat(hashGuardado).isEqualTo(generador.hash(codigo)).doesNotContain(codigo);
        verify(auditoria).registrarLoginTercerFactorEnviado(CONTEXTO, USUARIO.email(), USUARIO.id());
    }

    @Test
    void verificar_codigoCorrecto_devuelveAlUsuarioYSoloValeUnaVez() { // CP-3FA-20
        servicio.iniciar(peticion, USUARIO, CONTEXTO);
        String codigo = codigoEnviado();

        assertThat(servicio.verificar(peticion, codigo, CONTEXTO)).isEqualTo(USUARIO);
        verify(auditoria).registrarLoginTercerFactorCorrecto(CONTEXTO, USUARIO.email(), USUARIO.id());

        // El mismo codigo otra vez: el desafio ya no existe
        assertThrows(SegundoFactorNoVigenteException.class, () -> servicio.verificar(peticion, codigo, CONTEXTO));
    }

    @Test
    void verificar_aceptaElCodigoConEspacios() { // CP-3FA-21
        servicio.iniciar(peticion, USUARIO, CONTEXTO);
        String codigo = codigoEnviado();

        assertThat(servicio.verificar(peticion, codigo.substring(0, 3) + " " + codigo.substring(3), CONTEXTO))
                .isEqualTo(USUARIO);
    }

    @Test
    void verificar_codigoIncorrecto_mantieneElPasoConCodigoIncorrecto() { // CP-3FA-22
        servicio.iniciar(peticion, USUARIO, CONTEXTO);
        String malo = otroCodigoDistintoDe(codigoEnviado());

        DatosDosFactoresInvalidosException e =
                assertThrows(DatosDosFactoresInvalidosException.class, () -> servicio.verificar(peticion, malo, CONTEXTO));

        assertThat(e.getErrores().get("codigo")).containsExactly(CodigoError.CODIGO_INCORRECTO);
        assertThat(gestor.vigente(peticion)).isPresent();
        verify(auditoria).registrarLoginTercerFactorFallido(CONTEXTO, USUARIO.email(), USUARIO.id());
    }

    @Test
    void verificar_elQuintoCodigoIncorrecto_descartaYDevuelve401() { // CP-3FA-23
        servicio.iniciar(peticion, USUARIO, CONTEXTO);
        String malo = otroCodigoDistintoDe(codigoEnviado());

        for (int i = 0; i < 4; i++) {
            assertThrows(DatosDosFactoresInvalidosException.class, () -> servicio.verificar(peticion, malo, CONTEXTO));
        }
        assertThrows(SegundoFactorNoVigenteException.class, () -> servicio.verificar(peticion, malo, CONTEXTO));

        assertThat(gestor.vigente(peticion)).isEmpty();
        verify(auditoria).registrarLoginTercerFactorAgotado(CONTEXTO, USUARIO.email(), USUARIO.id());
    }

    @Test
    void verificar_tras_agotarLosIntentos_elCodigoCorrectoYaNoVale() { // CP-3FA-24
        servicio.iniciar(peticion, USUARIO, CONTEXTO);
        String bueno = codigoEnviado();
        String malo = otroCodigoDistintoDe(bueno);
        for (int i = 0; i < 4; i++) {
            assertThrows(DatosDosFactoresInvalidosException.class, () -> servicio.verificar(peticion, malo, CONTEXTO));
        }
        assertThrows(SegundoFactorNoVigenteException.class, () -> servicio.verificar(peticion, malo, CONTEXTO));

        assertThrows(SegundoFactorNoVigenteException.class, () -> servicio.verificar(peticion, bueno, CONTEXTO));
    }

    @Test
    void verificar_codigoCaducado_devuelve401() { // CP-3FA-25
        servicio.iniciar(peticion, USUARIO, CONTEXTO);
        String codigo = codigoEnviado();

        reloj.avanzar(Duration.ofMinutes(10));

        assertThrows(SegundoFactorNoVigenteException.class, () -> servicio.verificar(peticion, codigo, CONTEXTO));
    }

    @Test
    void verificar_unMinutoAntesDeCaducar_aunVale() { // CP-3FA-26
        servicio.iniciar(peticion, USUARIO, CONTEXTO);
        String codigo = codigoEnviado();

        reloj.avanzar(Duration.ofMinutes(10).minusSeconds(1));

        assertThat(servicio.verificar(peticion, codigo, CONTEXTO)).isEqualTo(USUARIO);
    }

    @Test
    void verificar_codigoVacio_es400ObligatorioYNoCuentaComoFallo() { // CP-3FA-27
        servicio.iniciar(peticion, USUARIO, CONTEXTO);

        for (String vacio : new String[] {null, "", "   "}) {
            DatosDosFactoresInvalidosException e = assertThrows(DatosDosFactoresInvalidosException.class,
                    () -> servicio.verificar(peticion, vacio, CONTEXTO));
            assertThat(e.getErrores().get("codigo")).containsExactly(CodigoError.OBLIGATORIO);
        }
        assertThat(gestor.vigente(peticion).orElseThrow().intentosFallidos()).isZero();
    }

    @Test
    void verificar_sinDesafio_devuelve401() { // CP-3FA-28
        assertThrows(SegundoFactorNoVigenteException.class, () -> servicio.verificar(peticion, "123456", CONTEXTO));
        verify(auditoria).registrarLoginTercerFactorNoVigente(CONTEXTO);
        assertThat(peticion.getSession(false)).isNull();
    }

    @Test
    void reenviar_antesDeUnMinuto_devuelve429SinMandarOtroCorreo() { // CP-3FA-29
        servicio.iniciar(peticion, USUARIO, CONTEXTO);

        reloj.avanzar(Duration.ofSeconds(59));

        assertThrows(DemasiadosIntentosDosFactoresException.class, () -> servicio.reenviar(peticion, CONTEXTO));
        verify(notificador, org.mockito.Mockito.times(1)).notificarDiferido(anyString(), any());
        verify(auditoria).registrarLoginTercerFactorReenvioLimitado(CONTEXTO, USUARIO.id());
    }

    @Test
    void reenviar_pasadoUnMinuto_mandaUnCodigoNuevoQueInvalidaElAnterior() { // CP-3FA-30
        servicio.iniciar(peticion, USUARIO, CONTEXTO);
        String primero = codigoEnviado();
        reloj.avanzar(Duration.ofMinutes(1));

        servicio.reenviar(peticion, CONTEXTO);

        verify(notificador, org.mockito.Mockito.times(2)).notificarDiferido(anyString(), any());
        String segundo = codigoEnviado();
        // El anterior ya no vale (salvo que casualmente el nuevo sea igual)
        if (!primero.equals(segundo)) {
            assertThrows(DatosDosFactoresInvalidosException.class, () -> servicio.verificar(peticion, primero, CONTEXTO));
        }
        assertThat(servicio.verificar(peticion, segundo, CONTEXTO)).isEqualTo(USUARIO);
    }

    @Test
    void reenviar_reiniciaLaCaducidadDelCodigo() { // CP-3FA-31
        servicio.iniciar(peticion, USUARIO, CONTEXTO);
        reloj.avanzar(Duration.ofMinutes(9));
        servicio.reenviar(peticion, CONTEXTO);
        String nuevo = codigoEnviado();

        reloj.avanzar(Duration.ofMinutes(5));

        assertThat(servicio.verificar(peticion, nuevo, CONTEXTO)).isEqualTo(USUARIO);
    }

    @Test
    void reenviar_comoMuchoTresVeces() { // CP-3FA-32
        servicio.iniciar(peticion, USUARIO, CONTEXTO);
        for (int i = 0; i < 3; i++) {
            reloj.avanzar(Duration.ofMinutes(1));
            servicio.reenviar(peticion, CONTEXTO);
        }
        reloj.avanzar(Duration.ofMinutes(1));

        assertThrows(DemasiadosIntentosDosFactoresException.class, () -> servicio.reenviar(peticion, CONTEXTO));
    }

    @Test
    void reenviar_sinDesafio_devuelve401() { // CP-3FA-33
        assertThrows(SegundoFactorNoVigenteException.class, () -> servicio.reenviar(peticion, CONTEXTO));
        verify(notificador, never()).notificarDiferido(anyString(), any());
    }

    @Test
    void reenviar_noDevuelveLosIntentosFallidos() { // CP-3FA-34
        servicio.iniciar(peticion, USUARIO, CONTEXTO);
        String malo = otroCodigoDistintoDe(codigoEnviado());
        for (int i = 0; i < 4; i++) {
            assertThrows(DatosDosFactoresInvalidosException.class, () -> servicio.verificar(peticion, malo, CONTEXTO));
        }
        reloj.avanzar(Duration.ofMinutes(1));
        servicio.reenviar(peticion, CONTEXTO);

        // Con un solo fallo mas se agota, aunque el codigo sea nuevo
        assertThrows(SegundoFactorNoVigenteException.class, () -> servicio.verificar(peticion, malo, CONTEXTO));
    }

    @Test
    void elCorreo_llevaElCodigoLaValidezYNingunEnlace() { // CP-3FA-35
        servicio.iniciar(peticion, USUARIO, CONTEXTO);
        String codigo = codigoEnviado();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Supplier<MensajeCorreo>> captor = ArgumentCaptor.forClass(Supplier.class);
        verify(notificador).notificarDiferido(eq(USUARIO.email()), captor.capture());
        MensajeCorreo mensaje = captor.getValue().get();

        assertThat(mensaje.cuerpo()).contains(codigo).contains("10 minutos").doesNotContain("http");
        assertThat(mensaje.asunto()).doesNotContain(codigo);
    }

    @Test
    void laAuditoria_nuncaRecibeElCodigo() { // CP-3FA-36
        servicio.iniciar(peticion, USUARIO, CONTEXTO);
        String codigo = codigoEnviado();
        servicio.verificar(peticion, codigo, CONTEXTO);

        // Los metodos de auditoria del 3FA no tienen ningun parametro para el codigo: se comprueba por firma
        for (var metodo : AuditoriaSeguridad.class.getMethods()) {
            if (metodo.getName().startsWith("registrarLoginTercerFactor")) {
                assertThat(java.util.Arrays.asList(metodo.getParameterTypes()))
                        .isSubsetOf(ContextoPeticion.class, String.class);
            }
        }
    }

    private static String otroCodigoDistintoDe(String codigo) {
        return codigo.equals("000000") ? "000001" : "000000";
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
