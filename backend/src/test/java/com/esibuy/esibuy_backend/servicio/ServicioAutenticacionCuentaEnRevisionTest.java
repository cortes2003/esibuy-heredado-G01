package com.esibuy.esibuy_backend.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;

import com.esibuy.esibuy_backend.dto.SolicitudLoginDTO;
import com.esibuy.esibuy_backend.excepcion.CredencialesInvalidasException;
import com.esibuy.esibuy_backend.excepcion.CuentaEnRevisionException;
import com.esibuy.esibuy_backend.modelo.EstadoUsuario;
import com.esibuy.esibuy_backend.modelo.Rol;

/**
 * HU-13, T13.2: cuenta EN_REVISION. El aviso descriptivo solo se da despues de comprobar la contrasena.
 *
 * Reglas que fijan estas pruebas:
 *  - CP-LOG-32: EN_REVISION con la contrasena correcta lanza CuentaEnRevisionException, verifica la contrasena una sola
 *    vez, no cuenta como fallo ni como exito del limitador y no se audita como login correcto ni como fallido.
 *  - CP-LOG-33: EN_REVISION con la contrasena incorrecta recibe el rechazo generico de siempre (sin revelar el estado) y
 *    suma un fallo.
 *  - CP-LOG-34: un correo inexistente sigue recibiendo el rechazo generico y la contrasena se verifica igualmente una vez.
 */
class ServicioAutenticacionCuentaEnRevisionTest extends ServicioAutenticacionBaseTest {

    private static final String CONTRASENA_INCORRECTA = "Otra-Contrasena-99";

    @Test
    void autenticar_cuentaEnRevisionConContrasenaCorrecta_lanzaElAvisoSinContarFalloNiExito() { // CP-LOG-32
        // Given
        dadoUsuarioRegistrado(usuario(Rol.CLIENTE, EstadoUsuario.EN_REVISION));
        dadaContrasenaCorrecta();

        // When
        CuentaEnRevisionException excepcion = assertThrows(CuentaEnRevisionException.class,
                () -> servicio.autenticar(new SolicitudLoginDTO(EMAIL, CONTRASENA), CONTEXTO));

        // Then: el aviso explica el estado y los siguientes pasos, sin datos del usuario ni de la contrasena
        assertThat(excepcion.getMessage()).containsIgnoringCase("revision").containsIgnoringCase("soporte")
                .doesNotContain(EMAIL).doesNotContain(CONTRASENA).doesNotContain(HASH_USUARIO);
        verify(codificador, times(1)).matches(CONTRASENA, HASH_USUARIO);
        // Then: la contrasena era buena, asi que no es un fallo ni un exito para el limitador ni un login fallido
        verify(limitador, never()).registrarFallo(any(), any());
        verify(limitador, never()).registrarExito(any());
        verify(auditoria, never()).registrarLoginFallido(any(), any(), any());
        verify(auditoria, never()).registrarLoginCorrecto(any(), any(), any());
        verify(auditoria, never()).registrarLoginPrimerFactorCorrecto(any(), any(), any());
        // Then (HU-13, T13.7, CP-LOG-45): queda constancia con su evento propio
        verify(auditoria).registrarLoginCuentaEnRevision(CONTEXTO, EMAIL, ID_USUARIO);
    }

    @Test
    void autenticar_cuentaEnRevisionConContrasenaIncorrecta_lanzaElRechazoGenericoYSumaFallo() { // CP-LOG-33
        // Given
        dadoUsuarioRegistrado(usuario(Rol.CLIENTE, EstadoUsuario.EN_REVISION));

        // When
        CredencialesInvalidasException excepcion = assertThrows(CredencialesInvalidasException.class,
                () -> servicio.autenticar(new SolicitudLoginDTO(EMAIL, CONTRASENA_INCORRECTA), CONTEXTO));

        // Then: ni el mensaje ni el efecto revelan que la cuenta esta en revision
        assertThat(excepcion.getMessage()).isEqualTo("Credenciales invalidas")
                .doesNotContainIgnoringCase("revision");
        verify(limitador).registrarFallo(EMAIL, CONTEXTO.ip());
        verify(auditoria).registrarLoginFallido(CONTEXTO, EMAIL, MotivoFalloLogin.CONTRASENA_INCORRECTA);
        // Con la contrasena mal no hay aviso de revision en la auditoria: solo el fallo de siempre
        verify(auditoria, never()).registrarLoginCuentaEnRevision(any(), any(), any());
    }

    @Test
    void autenticar_correoInexistente_sigueSiendoElRechazoGenerico() { // CP-LOG-34
        // Given: el repositorio no encuentra a nadie (sin comportamiento, devuelve Optional vacio)

        // When
        CredencialesInvalidasException excepcion = assertThrows(CredencialesInvalidasException.class,
                () -> servicio.autenticar(new SolicitudLoginDTO(EMAIL, CONTRASENA), CONTEXTO));

        // Then
        assertThat(excepcion.getMessage()).isEqualTo("Credenciales invalidas");
        verify(codificador, times(1)).matches(any(), any());
        verify(limitador).registrarFallo(EMAIL, CONTEXTO.ip());
        verify(auditoria).registrarLoginFallido(CONTEXTO, EMAIL, MotivoFalloLogin.CORREO_NO_REGISTRADO);
    }
}
