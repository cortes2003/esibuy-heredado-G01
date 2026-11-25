package com.esibuy.esibuy_backend.servicio;

import static org.assertj.core.api.Assertions.assertThat;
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
import com.esibuy.esibuy_backend.modelo.DosFactores;
import com.esibuy.esibuy_backend.modelo.EstadoUsuario;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.modelo.TercerFactor;
import com.esibuy.esibuy_backend.modelo.Usuario;

/**
 * HU-14, T14.2: el tercer factor en el primer paso del login. Casos CP-LOG-55 a CP-LOG-59. ADMIN y VENDEDOR lo tienen
 * obligatorio (sin el, deben configurarlo y no entran); un CLIENTE lo tiene opcional (si lo activo, la contrasena sola no es
 * un login correcto).
 */
class ServicioAutenticacionTercerFactorTest extends ServicioAutenticacionBaseTest {

    private static final Instant ACTIVADO = Instant.parse("2026-10-20T10:00:00Z");

    private static Usuario conFactores(Rol rol, boolean dosFactores, boolean tercerFactor) {
        Usuario usuario = usuario(rol, EstadoUsuario.ACTIVO);
        if (dosFactores) {
            ReflectionTestUtils.setField(usuario, "dosFactores", DosFactores.activo("1:" + "A".repeat(64), ACTIVADO,
                    GeneradorTotp.NINGUN_PASO, List.of(DosFactores.CodigoRecuperacion.nuevo("a".repeat(64)))));
        }
        if (tercerFactor) {
            ReflectionTestUtils.setField(usuario, "tercerFactor", TercerFactor.activo(ACTIVADO));
        }
        return usuario;
    }

    @ParameterizedTest(name = "rol {0}")
    @EnumSource(value = Rol.class, names = {"ADMIN", "VENDEDOR"})
    void autenticar_rolObligatorioConDosFactoresPeroSinTercero_pideConfigurar(Rol rol) { // CP-LOG-55
        dadoUsuarioRegistrado(conFactores(rol, true, false));
        dadaContrasenaCorrecta();

        ResultadoAutenticacion resultado = servicio.autenticar(new SolicitudLoginDTO(EMAIL, CONTRASENA), CONTEXTO);

        // Falta el 3FA: hay que configurarlo, pero antes se pide el codigo de la aplicacion que ya tiene (no se salta el 2FA)
        assertThat(resultado.requiereConfiguracion()).isTrue();
        assertThat(resultado.requiereSegundoFactor()).isTrue();
        assertThat(resultado.requiereTercerFactor()).isFalse();
        verify(auditoria).registrarLoginConfiguracionFactoresRequerida(CONTEXTO, EMAIL, ID_USUARIO);
    }

    @ParameterizedTest(name = "rol {0}")
    @EnumSource(value = Rol.class, names = {"ADMIN", "VENDEDOR"})
    void autenticar_rolObligatorioConLosDosFactores_pideTotpYDespuesElCorreo(Rol rol) { // CP-LOG-56
        dadoUsuarioRegistrado(conFactores(rol, true, true));
        dadaContrasenaCorrecta();

        ResultadoAutenticacion resultado = servicio.autenticar(new SolicitudLoginDTO(EMAIL, CONTRASENA), CONTEXTO);

        assertThat(resultado.requiereConfiguracion()).isFalse();
        assertThat(resultado.requiereSegundoFactor()).isTrue();
        assertThat(resultado.requiereTercerFactor()).isTrue();
        verify(auditoria).registrarLoginPrimerFactorCorrecto(CONTEXTO, EMAIL, ID_USUARIO);
        verify(auditoria, never()).registrarLoginCorrecto(any(), anyString(), anyString());
    }

    @ParameterizedTest(name = "rol {0}")
    @EnumSource(value = Rol.class, names = {"CLIENTE", "PREMIUM"})
    void autenticar_clienteConSoloTercerFactor_pideElCodigoDelCorreo(Rol rol) { // CP-LOG-57
        dadoUsuarioRegistrado(conFactores(rol, false, true));
        dadaContrasenaCorrecta();

        ResultadoAutenticacion resultado = servicio.autenticar(new SolicitudLoginDTO(EMAIL, CONTRASENA), CONTEXTO);

        assertThat(resultado.requiereTercerFactor()).isTrue();
        assertThat(resultado.requiereSegundoFactor()).isFalse();
        assertThat(resultado.requiereConfiguracion()).isFalse();
        verify(auditoria).registrarLoginPrimerFactorCorrecto(CONTEXTO, EMAIL, ID_USUARIO);
        verify(auditoria, never()).registrarLoginCorrecto(any(), anyString(), anyString());
    }

    @Test
    void autenticar_clienteConLosDosFactores_pideTotpYDespuesElCorreo() { // CP-LOG-58
        dadoUsuarioRegistrado(conFactores(Rol.CLIENTE, true, true));
        dadaContrasenaCorrecta();

        ResultadoAutenticacion resultado = servicio.autenticar(new SolicitudLoginDTO(EMAIL, CONTRASENA), CONTEXTO);

        assertThat(resultado.requiereSegundoFactor()).isTrue();
        assertThat(resultado.requiereTercerFactor()).isTrue();
    }

    @Test
    void autenticar_clienteSinFactores_entraSoloConLaContrasena() { // CP-LOG-59
        dadoUsuarioRegistrado(conFactores(Rol.CLIENTE, false, false));
        dadaContrasenaCorrecta();

        ResultadoAutenticacion resultado = servicio.autenticar(new SolicitudLoginDTO(EMAIL, CONTRASENA), CONTEXTO);

        assertThat(resultado.requiereSegundoFactor()).isFalse();
        assertThat(resultado.requiereTercerFactor()).isFalse();
        assertThat(resultado.requiereConfiguracion()).isFalse();
        verify(auditoria).registrarLoginCorrecto(CONTEXTO, EMAIL, ID_USUARIO);
    }
}
