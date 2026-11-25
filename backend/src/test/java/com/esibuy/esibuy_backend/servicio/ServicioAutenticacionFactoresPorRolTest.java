package com.esibuy.esibuy_backend.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.test.util.ReflectionTestUtils;

import com.esibuy.esibuy_backend.dto.SolicitudLoginDTO;
import com.esibuy.esibuy_backend.excepcion.CredencialesInvalidasException;
import com.esibuy.esibuy_backend.modelo.DosFactores;
import com.esibuy.esibuy_backend.modelo.DosFactores.CodigoRecuperacion;
import com.esibuy.esibuy_backend.modelo.EstadoUsuario;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.modelo.TercerFactor;
import com.esibuy.esibuy_backend.modelo.Usuario;

/**
 * HU-14, T14.1: el 2FA es obligatorio para ADMIN y VENDEDOR. Con la contrasena correcta, una cuenta de esos roles que
 * todavia no tiene el 2FA activo NO entra: el resultado pide configurarlo (requiereConfiguracion) y no es un login
 * correcto. Con el 2FA activo se comporta como siempre (pide el codigo). CLIENTE y PREMIUM no cambian.
 * Casos CP-LOG-46 a CP-LOG-51.
 */
class ServicioAutenticacionFactoresPorRolTest extends ServicioAutenticacionBaseTest {

    private static final String CIFRADO = "1:" + "A".repeat(64);
    private static final Instant ACTIVADO = Instant.parse("2026-10-20T10:00:00Z");

    private static Usuario conDosFactores(Rol rol) {
        Usuario usuario = usuario(rol, EstadoUsuario.ACTIVO);
        ReflectionTestUtils.setField(usuario, "dosFactores", DosFactores.activo(CIFRADO, ACTIVADO,
                GeneradorTotp.NINGUN_PASO, List.of(CodigoRecuperacion.nuevo("a".repeat(64)))));
        return usuario;
    }

    @ParameterizedTest(name = "rol {0}")
    @EnumSource(value = Rol.class, names = {"ADMIN", "VENDEDOR"})
    void autenticar_rolObligatorioSinDosFactores_pideConfigurarlosYNoEsUnLoginCorrecto(Rol rol) { // CP-LOG-46
        dadoUsuarioRegistrado(usuario(rol, EstadoUsuario.ACTIVO));
        dadaContrasenaCorrecta();

        ResultadoAutenticacion resultado = servicio.autenticar(new SolicitudLoginDTO(EMAIL, CONTRASENA), CONTEXTO);

        assertThat(resultado.requiereConfiguracion()).isTrue();
        assertThat(resultado.requiereSegundoFactor()).isFalse();
        verify(auditoria).registrarLoginConfiguracionFactoresRequerida(CONTEXTO, EMAIL, ID_USUARIO);
        verify(auditoria, never()).registrarLoginCorrecto(any(), anyString(), anyString());
        // La contrasena era buena: no suma fallo
        verify(limitador).registrarExito(EMAIL);
        verify(limitador, never()).registrarFallo(anyString(), anyString());
    }

    @ParameterizedTest(name = "rol {0}")
    @EnumSource(value = Rol.class, names = {"ADMIN", "VENDEDOR"})
    void autenticar_rolObligatorioConDosFactoresActivo_pideElCodigoSinPedirConfigurar(Rol rol) { // CP-LOG-47
        Usuario usuario = conDosFactores(rol);
        ReflectionTestUtils.setField(usuario, "tercerFactor", TercerFactor.activo(ACTIVADO));
        dadoUsuarioRegistrado(usuario);
        dadaContrasenaCorrecta();

        ResultadoAutenticacion resultado = servicio.autenticar(new SolicitudLoginDTO(EMAIL, CONTRASENA), CONTEXTO);

        assertThat(resultado.requiereSegundoFactor()).isTrue();
        assertThat(resultado.requiereConfiguracion()).isFalse();
        verify(auditoria).registrarLoginPrimerFactorCorrecto(CONTEXTO, EMAIL, ID_USUARIO);
    }

    @Test
    void autenticar_vendedorConElDosFactoresSinConfirmar_sigueSinEstarActivo() { // CP-LOG-48
        Usuario usuario = usuario(Rol.VENDEDOR, EstadoUsuario.ACTIVO);
        ReflectionTestUtils.setField(usuario, "dosFactores", DosFactores.pendiente(CIFRADO, ACTIVADO));
        dadoUsuarioRegistrado(usuario);
        dadaContrasenaCorrecta();

        ResultadoAutenticacion resultado = servicio.autenticar(new SolicitudLoginDTO(EMAIL, CONTRASENA), CONTEXTO);

        assertThat(resultado.requiereConfiguracion()).isTrue();
    }

    @ParameterizedTest(name = "rol {0}")
    @EnumSource(value = Rol.class, names = {"CLIENTE", "PREMIUM"})
    void autenticar_clienteSinDosFactores_entraSoloConLaContrasena(Rol rol) { // CP-LOG-49
        dadoUsuarioRegistrado(usuario(rol, EstadoUsuario.ACTIVO));
        dadaContrasenaCorrecta();

        ResultadoAutenticacion resultado = servicio.autenticar(new SolicitudLoginDTO(EMAIL, CONTRASENA), CONTEXTO);

        assertThat(resultado.requiereConfiguracion()).isFalse();
        assertThat(resultado.requiereSegundoFactor()).isFalse();
        verify(auditoria).registrarLoginCorrecto(CONTEXTO, EMAIL, ID_USUARIO);
    }

    @Test
    void autenticar_adminSinDosFactoresConContrasenaIncorrecta_esElRechazoGenericoDeSiempre() { // CP-LOG-50
        dadoUsuarioRegistrado(usuario(Rol.ADMIN, EstadoUsuario.ACTIVO));

        assertThrows(CredencialesInvalidasException.class,
                () -> servicio.autenticar(new SolicitudLoginDTO(EMAIL, "otra-contrasena-X9"), CONTEXTO));

        // Que el rol exija configurar factores solo se revela tras acertar la contrasena
        verify(auditoria, never()).registrarLoginConfiguracionFactoresRequerida(any(), anyString(), anyString());
    }

    @ParameterizedTest(name = "estado {0}")
    @EnumSource(value = EstadoUsuario.class, names = {"DESACTIVADO", "BLOQUEADO"})
    void autenticar_adminNoActivoSinDosFactores_recibeElRechazoGenericoYNoLaConfiguracion(EstadoUsuario estado) { // CP-LOG-51
        dadoUsuarioRegistrado(usuario(Rol.ADMIN, estado));
        dadaContrasenaCorrecta();

        assertThrows(CredencialesInvalidasException.class,
                () -> servicio.autenticar(new SolicitudLoginDTO(EMAIL, CONTRASENA), CONTEXTO));

        verify(auditoria, never()).registrarLoginConfiguracionFactoresRequerida(any(), anyString(), anyString());
    }
}
