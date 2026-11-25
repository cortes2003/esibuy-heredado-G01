package com.esibuy.esibuy_backend.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.esibuy.esibuy_backend.dto.EstadoFactoresDTO;
import com.esibuy.esibuy_backend.excepcion.CodigoError;
import com.esibuy.esibuy_backend.excepcion.DatosDosFactoresInvalidosException;
import com.esibuy.esibuy_backend.excepcion.DemasiadosIntentosDosFactoresException;
import com.esibuy.esibuy_backend.excepcion.OperacionNoPermitidaException;
import com.esibuy.esibuy_backend.excepcion.SegundoFactorNoVigenteException;
import com.esibuy.esibuy_backend.modelo.EstadoUsuario;
import com.esibuy.esibuy_backend.modelo.PerfilUsuario;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.modelo.TercerFactor;
import com.esibuy.esibuy_backend.modelo.Usuario;
import com.esibuy.esibuy_backend.repositorio.RepositorioDosFactores;
import com.esibuy.esibuy_backend.repositorio.RepositorioTercerFactor;
import com.esibuy.esibuy_backend.repositorio.RepositorioUsuario;
import com.esibuy.esibuy_backend.util.PropiedadesCorreoPrueba;

/**
 * HU-14, T14.5: el 3FA de la cuenta desde el perfil. Casos CP-3FA-109 a CP-3FA-124. Lo que fijan: el estado refleja el rol; para
 * pedir el codigo hace falta la contrasena (un fallo cuenta en el limitador y no manda nada); un ADMIN o VENDEDOR no pueden
 * desactivarlo (409, auditado, sin tocar la base); un codigo de otra cuenta no vale; y los cambios avisan por correo y, al
 * desactivar, invalidan las demas sesiones.
 */
@ExtendWith(MockitoExtension.class)
class ServicioFactoresCuentaTest {

    private static final String ID = "665f1c2e9b1e8a3d4c5b6a79";
    private static final String EMAIL = "ana@ejemplo.es";
    private static final String CONTRASENA = "Tren-Azul-Lluvia-77";
    private static final String HASH = "hash-del-usuario";
    private static final ContextoPeticion CONTEXTO = new ContextoPeticion("203.0.113.7", "JUnit");
    private static final Instant AHORA = Instant.parse("2026-11-25T10:00:00Z");

    @Mock
    private RepositorioUsuario repositorioUsuario;
    @Mock
    private RepositorioTercerFactor repositorioTercerFactor;
    @Mock
    private RepositorioDosFactores repositorioDosFactores;
    @Mock
    private PasswordEncoder codificador;
    @Mock
    private LimitadorDosFactores limitador;
    @Mock
    private ServicioActivacionTercerFactor codigos;
    @Mock
    private NotificadorCorreo notificador;
    @Mock
    private AuditoriaSeguridad auditoria;

    private final PlantillasCorreo plantillas = new PlantillasCorreo(PropiedadesCorreoPrueba.remoto().construir());
    private ServicioFactoresCuenta servicio;
    private MockHttpServletRequest peticion;

    @BeforeEach
    void preparar() {
        servicio = new ServicioFactoresCuenta(repositorioUsuario, repositorioTercerFactor, repositorioDosFactores, codificador,
                limitador, codigos, notificador, plantillas, auditoria, Clock.fixed(AHORA, ZoneOffset.UTC));
        peticion = new MockHttpServletRequest();
    }

    private Usuario usuario(Rol rol, boolean tercerFactorActivo) {
        Usuario usuario = new Usuario(EMAIL, HASH, rol, PerfilUsuario.builder().nombre("Ana").build());
        ReflectionTestUtils.setField(usuario, "id", ID);
        ReflectionTestUtils.setField(usuario, "estado", EstadoUsuario.ACTIVO);
        if (tercerFactorActivo) {
            ReflectionTestUtils.setField(usuario, "tercerFactor", TercerFactor.activo(AHORA));
        }
        return usuario;
    }

    private void dadoUsuario(Usuario usuario) {
        when(repositorioUsuario.findById(ID)).thenReturn(Optional.of(usuario));
    }

    private static ResultadoAutenticacion resultado(String id) {
        return new ResultadoAutenticacion(id, EMAIL, "Ana", Rol.CLIENTE);
    }

    // ------------------------------------------------------------------ estado

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = {"ADMIN", "VENDEDOR"})
    void estado_rolConFactoresObligatorios_loIndicaYNoDejaDesactivar(Rol rol) { // CP-3FA-109
        dadoUsuario(usuario(rol, true));

        EstadoFactoresDTO estado = servicio.estado(ID);

        assertThat(estado).isEqualTo(new EstadoFactoresDTO(false, true, true, true, false));
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = {"CLIENTE", "PREMIUM"})
    void estado_cliente_losFactoresSonOpcionalesYPuedeDesactivar(Rol rol) { // CP-3FA-110
        dadoUsuario(usuario(rol, false));

        assertThat(servicio.estado(ID)).isEqualTo(new EstadoFactoresDTO(false, false, false, false, true));
    }

    @Test
    void estado_cuentaNoActiva_esUnaCuentaInexistente() { // CP-3FA-111
        Usuario bloqueado = usuario(Rol.CLIENTE, false);
        ReflectionTestUtils.setField(bloqueado, "estado", EstadoUsuario.BLOQUEADO);
        dadoUsuario(bloqueado);

        assertThrows(com.esibuy.esibuy_backend.excepcion.UsuarioNoEncontradoException.class, () -> servicio.estado(ID));
    }

    // ------------------------------------------------------------------ pedir el codigo

    @Test
    void solicitarCodigo_conLaContrasenaCorrecta_mandaElCodigoAlCorreoDeLaCuenta() { // CP-3FA-112
        dadoUsuario(usuario(Rol.CLIENTE, false));
        when(limitador.permitido(ID, CONTEXTO.ip())).thenReturn(true);
        when(codificador.matches(CONTRASENA, HASH)).thenReturn(true);

        servicio.solicitarCodigo(peticion, ID, CONTRASENA, CONTEXTO);

        verify(codigos).iniciar(eq(peticion), eq(new ResultadoAutenticacion(ID, EMAIL, "Ana", Rol.CLIENTE, null)), eq(CONTEXTO));
    }

    @Test
    void solicitarCodigo_contrasenaIncorrecta_cuentaComoFalloYNoMandaNada() { // CP-3FA-113
        dadoUsuario(usuario(Rol.CLIENTE, false));
        when(limitador.permitido(ID, CONTEXTO.ip())).thenReturn(true);
        when(codificador.matches(anyString(), eq(HASH))).thenReturn(false);

        DatosDosFactoresInvalidosException e = assertThrows(DatosDosFactoresInvalidosException.class,
                () -> servicio.solicitarCodigo(peticion, ID, "Otra-Clave-Distinta-77!", CONTEXTO));

        assertThat(e.getErrores().get("contrasena")).containsExactly(CodigoError.CONTRASENA_INCORRECTA);
        verify(limitador).registrarFallo(ID, CONTEXTO.ip());
        verify(codigos, never()).iniciar(any(), any(), any());
    }

    @Test
    void solicitarCodigo_sinContrasena_esObligatoria() { // CP-3FA-114
        for (String vacia : new String[] {null, "", "   "}) {
            DatosDosFactoresInvalidosException e = assertThrows(DatosDosFactoresInvalidosException.class,
                    () -> servicio.solicitarCodigo(peticion, ID, vacia, CONTEXTO));
            assertThat(e.getErrores().get("contrasena")).containsExactly(CodigoError.OBLIGATORIO);
        }
        verify(codigos, never()).iniciar(any(), any(), any());
    }

    @Test
    void solicitarCodigo_conElLimiteAgotado_es429SinMirarLaContrasena() { // CP-3FA-115
        when(limitador.permitido(ID, CONTEXTO.ip())).thenReturn(false);

        assertThrows(DemasiadosIntentosDosFactoresException.class,
                () -> servicio.solicitarCodigo(peticion, ID, CONTRASENA, CONTEXTO));

        verify(codificador, never()).matches(anyString(), anyString());
        verify(codigos, never()).iniciar(any(), any(), any());
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = {"ADMIN", "VENDEDOR"})
    void solicitarCodigo_paraDesactivarEnUnRolObligatorio_es409AuditadoYNoMandaNada(Rol rol) { // CP-3FA-116
        dadoUsuario(usuario(rol, true));
        when(limitador.permitido(ID, CONTEXTO.ip())).thenReturn(true);

        assertThrows(OperacionNoPermitidaException.class, () -> servicio.solicitarCodigo(peticion, ID, CONTRASENA, CONTEXTO));

        verify(auditoria).registrarTercerFactorOperacionRechazada(CONTEXTO, ID, "ROL_OBLIGATORIO");
        verify(codigos, never()).iniciar(any(), any(), any());
    }

    // ------------------------------------------------------------------ activar

    @Test
    void activar_conElCodigoDeLaCuenta_activaElTercerFactorYAvisaPorCorreo() { // CP-3FA-117
        dadoUsuario(usuario(Rol.CLIENTE, false));
        when(codigos.verificar(peticion, "123456", CONTEXTO)).thenReturn(resultado(ID));
        when(repositorioTercerFactor.activar(ID, AHORA)).thenReturn(true);

        servicio.activar(peticion, ID, "123456", CONTEXTO);

        verify(repositorioTercerFactor).activar(ID, AHORA);
        verify(auditoria).registrarTercerFactorActivado(CONTEXTO, EMAIL, ID);
        verify(notificador).notificar(any(MensajeCorreo.class));
    }

    @Test
    void activar_conUnCodigoPedidoPorOtraCuenta_noVale() { // CP-3FA-118
        dadoUsuario(usuario(Rol.CLIENTE, false));
        when(codigos.verificar(peticion, "123456", CONTEXTO)).thenReturn(resultado("6a0000000000000000000001"));

        assertThrows(SegundoFactorNoVigenteException.class, () -> servicio.activar(peticion, ID, "123456", CONTEXTO));

        verify(repositorioTercerFactor, never()).activar(anyString(), any());
    }

    @Test
    void activar_siYaEstabaActivo_es409SinGastarElCodigo() { // CP-3FA-119
        dadoUsuario(usuario(Rol.CLIENTE, true));

        assertThrows(OperacionNoPermitidaException.class, () -> servicio.activar(peticion, ID, "123456", CONTEXTO));

        verify(codigos, never()).verificar(any(), any(), any());
    }

    @Test
    void activar_conUnCodigoIncorrecto_propagaElErrorYNoActiva() { // CP-3FA-120
        dadoUsuario(usuario(Rol.CLIENTE, false));
        when(codigos.verificar(peticion, "000000", CONTEXTO)).thenThrow(new DatosDosFactoresInvalidosException(
                java.util.Map.of("codigo", java.util.Set.of(CodigoError.CODIGO_INCORRECTO))));

        assertThrows(DatosDosFactoresInvalidosException.class, () -> servicio.activar(peticion, ID, "000000", CONTEXTO));

        verify(repositorioTercerFactor, never()).activar(anyString(), any());
    }

    // ------------------------------------------------------------------ desactivar

    @Test
    void desactivar_cliente_desactivaInvalidaLasOtrasSesionesYAvisa() { // CP-3FA-121
        dadoUsuario(usuario(Rol.CLIENTE, true));
        when(codigos.verificar(peticion, "123456", CONTEXTO)).thenReturn(resultado(ID));
        when(repositorioTercerFactor.desactivar(ID)).thenReturn(true);

        servicio.desactivar(peticion, ID, "123456", CONTEXTO);

        verify(repositorioTercerFactor).desactivar(ID);
        verify(repositorioDosFactores).marcarCredencialesCambiadas(ID, AHORA.minusMillis(1));
        verify(limitador).registrarExito(ID);
        verify(auditoria).registrarTercerFactorDesactivado(CONTEXTO, EMAIL, ID);
        verify(notificador).notificar(any(MensajeCorreo.class));
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = {"ADMIN", "VENDEDOR"})
    void desactivar_enUnRolObligatorio_es409YNoTocaLaBaseDeDatos(Rol rol) { // CP-3FA-122
        dadoUsuario(usuario(rol, true));

        assertThrows(OperacionNoPermitidaException.class, () -> servicio.desactivar(peticion, ID, "123456", CONTEXTO));

        verify(auditoria).registrarTercerFactorOperacionRechazada(CONTEXTO, ID, "ROL_OBLIGATORIO");
        verify(codigos, never()).verificar(any(), any(), any());
        verify(repositorioTercerFactor, never()).desactivar(anyString());
        verify(repositorioDosFactores, never()).marcarCredencialesCambiadas(anyString(), any());
    }

    @Test
    void desactivar_siNoEstabaActivo_es409() { // CP-3FA-123
        dadoUsuario(usuario(Rol.CLIENTE, false));

        assertThrows(OperacionNoPermitidaException.class, () -> servicio.desactivar(peticion, ID, "123456", CONTEXTO));

        verify(repositorioTercerFactor, never()).desactivar(anyString());
    }

    @Test
    void reenviarCodigo_delegaEnElServicioDeCodigosDeCuenta() { // CP-3FA-124
        servicio.reenviarCodigo(peticion, CONTEXTO);

        verify(codigos).reenviar(peticion, CONTEXTO);
    }
}
