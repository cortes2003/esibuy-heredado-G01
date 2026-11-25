package com.esibuy.esibuy_backend.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;

import com.esibuy.esibuy_backend.dto.EstadoConfiguracionFactoresDTO;
import com.esibuy.esibuy_backend.excepcion.OperacionNoPermitidaException;
import com.esibuy.esibuy_backend.excepcion.SegundoFactorNoVigenteException;
import com.esibuy.esibuy_backend.modelo.DosFactores;
import com.esibuy.esibuy_backend.modelo.EstadoUsuario;
import com.esibuy.esibuy_backend.modelo.PerfilUsuario;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.modelo.TercerFactor;
import com.esibuy.esibuy_backend.modelo.Usuario;
import com.esibuy.esibuy_backend.repositorio.RepositorioTercerFactor;
import com.esibuy.esibuy_backend.repositorio.RepositorioUsuario;
import com.esibuy.esibuy_backend.seguridad.GestorConfiguracionFactores;
import com.esibuy.esibuy_backend.util.PropiedadesCorreoPrueba;

/**
 * HU-14, T14.5: la configuracion forzada de factores. Casos CP-3FA-129 a CP-3FA-145 (la caducidad la prueba GestoresDeConfiguracionDeFactoresTest, CP-3FA-105). Gestor real y sesion simulada; los demas
 * colaboradores, dobles. Lo que fijan: sin configuracion pendiente nada funciona (401); una cuenta que ya no esta ACTIVA tira
 * la configuracion; solo se deja configurar lo que falta (409); y completar exige tener TODOS los factores obligatorios en la
 * base de datos y no deja que nadie se salte un factor que ya tenia.
 */
@ExtendWith(MockitoExtension.class)
class ServicioConfiguracionFactoresTest {

    private static final String ID = "665f1c2e9b1e8a3d4c5b6a79";
    private static final String EMAIL = "admin@ejemplo.es";
    private static final ContextoPeticion CONTEXTO = new ContextoPeticion("203.0.113.7", "JUnit");
    private static final Instant AHORA = Instant.parse("2026-11-25T10:00:00Z");
    private static final ResultadoAutenticacion EN_LA_SESION = new ResultadoAutenticacion(ID, EMAIL, "Ana", Rol.ADMIN);

    @Mock
    private RepositorioUsuario repositorioUsuario;
    @Mock
    private RepositorioTercerFactor repositorioTercerFactor;
    @Mock
    private ServicioDosFactores dosFactores;
    @Mock
    private ServicioActivacionTercerFactor codigosDeActivacion;
    @Mock
    private ServicioTercerFactor codigosDeLogin;
    @Mock
    private NotificadorCorreo notificador;
    @Mock
    private AuditoriaSeguridad auditoria;

    private final Clock reloj = Clock.fixed(AHORA, ZoneOffset.UTC);
    private final PlantillasCorreo plantillas = new PlantillasCorreo(PropiedadesCorreoPrueba.remoto().construir());
    private GestorConfiguracionFactores gestor;
    private ServicioConfiguracionFactores servicio;
    private MockHttpServletRequest peticion;

    @BeforeEach
    void preparar() {
        gestor = new GestorConfiguracionFactores(Duration.ofMinutes(10), reloj);
        servicio = new ServicioConfiguracionFactores(gestor, repositorioUsuario, repositorioTercerFactor, dosFactores,
                codigosDeActivacion, codigosDeLogin, notificador, plantillas, auditoria, reloj);
        peticion = new MockHttpServletRequest();
    }

    private Usuario cuenta(Rol rol, boolean dosFactoresActivo, boolean tercerFactorActivo) {
        Usuario usuario = new Usuario(EMAIL, "hash", rol, PerfilUsuario.builder().nombre("Ana").build());
        ReflectionTestUtils.setField(usuario, "id", ID);
        ReflectionTestUtils.setField(usuario, "estado", EstadoUsuario.ACTIVO);
        if (dosFactoresActivo) {
            ReflectionTestUtils.setField(usuario, "dosFactores", DosFactores.activo("1:" + "A".repeat(43), AHORA, -1L,
                    List.of(DosFactores.CodigoRecuperacion.nuevo("a".repeat(64)))));
        }
        if (tercerFactorActivo) {
            ReflectionTestUtils.setField(usuario, "tercerFactor", TercerFactor.activo(AHORA));
        }
        return usuario;
    }

    private void dadaLaCuenta(Usuario usuario) {
        when(repositorioUsuario.findById(ID)).thenReturn(Optional.of(usuario));
    }

    private void conConfiguracion(boolean segundoFactorSuperado) {
        gestor.iniciar(peticion, EN_LA_SESION, segundoFactorSuperado);
    }

    // ------------------------------------------------------------------ sin configuracion pendiente

    @Test
    void sinConfiguracionPendiente_todoEsUn401() { // CP-3FA-129
        assertThrows(SegundoFactorNoVigenteException.class, () -> servicio.estado(peticion));
        assertThrows(SegundoFactorNoVigenteException.class, () -> servicio.iniciarDosFactores(peticion, CONTEXTO));
        assertThrows(SegundoFactorNoVigenteException.class, () -> servicio.confirmarDosFactores(peticion, "123456", CONTEXTO));
        assertThrows(SegundoFactorNoVigenteException.class, () -> servicio.enviarCodigoCorreo(peticion, CONTEXTO));
        assertThrows(SegundoFactorNoVigenteException.class, () -> servicio.reenviarCodigoCorreo(peticion, CONTEXTO));
        assertThrows(SegundoFactorNoVigenteException.class, () -> servicio.confirmarTercerFactor(peticion, "123456", CONTEXTO));
        assertThrows(SegundoFactorNoVigenteException.class, () -> servicio.completar(peticion, CONTEXTO));
        verify(dosFactores, never()).iniciarActivacionVerificada(anyString(), any());
        assertThat(peticion.getSession(false)).isNull();
    }

    @Test
    void unaCuentaQueYaNoEstaActiva_tiraLaConfiguracion() { // CP-3FA-130
        Usuario bloqueada = cuenta(Rol.ADMIN, false, false);
        ReflectionTestUtils.setField(bloqueada, "estado", EstadoUsuario.BLOQUEADO);
        dadaLaCuenta(bloqueada);
        conConfiguracion(false);

        assertThrows(SegundoFactorNoVigenteException.class, () -> servicio.estado(peticion));

        assertThat(gestor.vigente(peticion)).isEmpty();
    }

    @Test
    void unaCuentaConUnRolQueNoExigeFactores_tiraLaConfiguracionPorElRolDesconocido() { // CP-3FA-131
        Usuario sinRol = cuenta(Rol.ADMIN, false, false);
        ReflectionTestUtils.setField(sinRol, "roles", List.of(Rol.ADMIN, Rol.VENDEDOR));
        dadaLaCuenta(sinRol);
        conConfiguracion(false);

        assertThrows(SegundoFactorNoVigenteException.class, () -> servicio.estado(peticion));
    }

    // ------------------------------------------------------------------ estado y pasos

    @Test
    void estado_dicePorSeparadoQueFalta() { // CP-3FA-132
        conConfiguracion(true);
        dadaLaCuenta(cuenta(Rol.VENDEDOR, true, false));

        assertThat(servicio.estado(peticion)).isEqualTo(new EstadoConfiguracionFactoresDTO(false, true));
    }

    @Test
    void iniciarDosFactores_pideElQrSinContrasenaPorqueYaSeComprobo() { // CP-3FA-133
        conConfiguracion(false);
        dadaLaCuenta(cuenta(Rol.ADMIN, false, false));

        servicio.iniciarDosFactores(peticion, CONTEXTO);

        verify(dosFactores).iniciarActivacionVerificada(ID, CONTEXTO);
    }

    @Test
    void iniciarYConfirmarDosFactores_siYaLoTiene_es409() { // CP-3FA-134
        conConfiguracion(true);
        dadaLaCuenta(cuenta(Rol.ADMIN, true, false));

        assertThrows(OperacionNoPermitidaException.class, () -> servicio.iniciarDosFactores(peticion, CONTEXTO));
        assertThrows(OperacionNoPermitidaException.class, () -> servicio.confirmarDosFactores(peticion, "123456", CONTEXTO));

        verify(dosFactores, never()).iniciarActivacionVerificada(anyString(), any());
        verify(dosFactores, never()).confirmarActivacion(anyString(), anyString(), any());
    }

    @Test
    void confirmarDosFactores_conElCodigoCorrecto_marcaElSegundoFactorComoSuperado() { // CP-3FA-135
        conConfiguracion(false);
        dadaLaCuenta(cuenta(Rol.ADMIN, false, false));

        servicio.confirmarDosFactores(peticion, "123456", CONTEXTO);

        verify(dosFactores).confirmarActivacion(ID, "123456", CONTEXTO);
        assertThat(gestor.vigente(peticion).orElseThrow().segundoFactorSuperado()).isTrue();
    }

    @Test
    void enviarYReenviarCodigoCorreo_siYaTieneElTercerFactor_es409() { // CP-3FA-136
        conConfiguracion(true);
        dadaLaCuenta(cuenta(Rol.ADMIN, true, true));

        assertThrows(OperacionNoPermitidaException.class, () -> servicio.enviarCodigoCorreo(peticion, CONTEXTO));
        assertThrows(OperacionNoPermitidaException.class, () -> servicio.reenviarCodigoCorreo(peticion, CONTEXTO));

        verify(codigosDeActivacion, never()).iniciar(any(), any(), any());
    }

    @Test
    void enviarCodigoCorreo_mandaElCodigoDeActivacionNoElDelLogin() { // CP-3FA-137
        conConfiguracion(true);
        dadaLaCuenta(cuenta(Rol.ADMIN, true, false));

        servicio.enviarCodigoCorreo(peticion, CONTEXTO);

        verify(codigosDeActivacion).iniciar(peticion, new ResultadoAutenticacion(ID, EMAIL, "Ana", Rol.ADMIN), CONTEXTO);
        verify(codigosDeLogin, never()).iniciar(any(), any(), any());
    }

    @Test
    void confirmarTercerFactor_conElCodigoDeLaCuenta_loActivaYAvisa() { // CP-3FA-138
        conConfiguracion(true);
        dadaLaCuenta(cuenta(Rol.ADMIN, true, false));
        when(codigosDeActivacion.verificar(peticion, "123456", CONTEXTO)).thenReturn(EN_LA_SESION);
        when(repositorioTercerFactor.activar(ID, AHORA)).thenReturn(true);

        servicio.confirmarTercerFactor(peticion, "123456", CONTEXTO);

        assertThat(gestor.vigente(peticion).orElseThrow().tercerFactorSuperado()).isTrue();
        verify(auditoria).registrarTercerFactorActivado(CONTEXTO, EMAIL, ID);
        verify(notificador).notificar(any(MensajeCorreo.class));
    }

    @Test
    void confirmarTercerFactor_conElCodigoDeOtraCuenta_noVale() { // CP-3FA-139
        conConfiguracion(true);
        dadaLaCuenta(cuenta(Rol.ADMIN, true, false));
        when(codigosDeActivacion.verificar(peticion, "123456", CONTEXTO))
                .thenReturn(new ResultadoAutenticacion("6a0000000000000000000001", "otra@ejemplo.es", "Otra", Rol.ADMIN));

        assertThrows(SegundoFactorNoVigenteException.class, () -> servicio.confirmarTercerFactor(peticion, "123456", CONTEXTO));

        verify(repositorioTercerFactor, never()).activar(anyString(), any());
    }

    // ------------------------------------------------------------------ completar

    @Test
    void completar_faltandoAlgunFactor_es409YLaConfiguracionSigueViva() { // CP-3FA-140
        conConfiguracion(true);
        dadaLaCuenta(cuenta(Rol.ADMIN, true, false));

        assertThrows(OperacionNoPermitidaException.class, () -> servicio.completar(peticion, CONTEXTO));

        assertThat(gestor.vigente(peticion)).isPresent();
    }

    @Test
    void completar_conTodoConfiguradoAhora_concedeLaSesionYDescartaLaConfiguracion() { // CP-3FA-141
        conConfiguracion(false);
        gestor.marcarSegundoFactorSuperado(peticion);
        gestor.marcarTercerFactorSuperado(peticion);
        dadaLaCuenta(cuenta(Rol.ADMIN, true, true));

        ServicioConfiguracionFactores.Completado completado = servicio.completar(peticion, CONTEXTO);

        assertThat(completado.concederSesion()).isTrue();
        assertThat(completado.usuario()).isEqualTo(EN_LA_SESION);
        assertThat(gestor.vigente(peticion)).isEmpty();
        verify(auditoria).registrarConfiguracionFactoresCompletada(CONTEXTO, EMAIL, ID);
        verify(codigosDeLogin, never()).iniciar(any(), any(), any());
    }

    @Test
    void completar_siYaTeniaElTercerFactor_pideElCodigoDelLoginEnVezDeDarLaSesion() { // CP-3FA-142
        conConfiguracion(false);
        gestor.marcarSegundoFactorSuperado(peticion);
        dadaLaCuenta(cuenta(Rol.ADMIN, true, true));

        ServicioConfiguracionFactores.Completado completado = servicio.completar(peticion, CONTEXTO);

        assertThat(completado.concederSesion()).isFalse();
        verify(codigosDeLogin).iniciar(peticion, EN_LA_SESION, CONTEXTO);
        assertThat(gestor.vigente(peticion)).isEmpty();
    }

    @Test
    void completar_siTeniaElDosFactoresPeroNoSeSuperoEnElLogin_noDaSesion() { // CP-3FA-143
        conConfiguracion(false);
        dadaLaCuenta(cuenta(Rol.ADMIN, true, true));

        assertThrows(SegundoFactorNoVigenteException.class, () -> servicio.completar(peticion, CONTEXTO));

        verify(codigosDeLogin, never()).iniciar(any(), any(), any());
        assertThat(gestor.vigente(peticion)).isEmpty();
    }

    @Test
    void completar_leeLosFactoresDeLaBaseDeDatos_noDeLoQueDiganLasMarcas() { // CP-3FA-144
        conConfiguracion(true);
        gestor.marcarTercerFactorSuperado(peticion);
        // Las marcas dicen que todo esta superado, pero la cuenta no tiene el 3FA guardado
        dadaLaCuenta(cuenta(Rol.ADMIN, true, false));

        assertThrows(OperacionNoPermitidaException.class, () -> servicio.completar(peticion, CONTEXTO));
    }

    @Test
    void completar_dosVeces_laSegundaEsUn401() { // CP-3FA-145
        conConfiguracion(false);
        gestor.marcarSegundoFactorSuperado(peticion);
        gestor.marcarTercerFactorSuperado(peticion);
        dadaLaCuenta(cuenta(Rol.ADMIN, true, true));
        servicio.completar(peticion, CONTEXTO);

        assertThrows(SegundoFactorNoVigenteException.class, () -> servicio.completar(peticion, CONTEXTO));
    }
}
