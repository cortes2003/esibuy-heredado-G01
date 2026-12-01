package com.esibuy.esibuy_backend.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.esibuy.esibuy_backend.modelo.EstadoUsuario;
import com.esibuy.esibuy_backend.modelo.PerfilUsuario;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.modelo.Usuario;
import com.esibuy.esibuy_backend.repositorio.RepositorioUsuario;

/**
 * HU-13: una sesion abierta deja de valer cuando la cuenta deja de estar ACTIVA (CP-SEG-15 a CP-SEG-17).
 *
 * Caso real: un administrador desactiva a un cliente o vendedor que ya tenia la sesion iniciada. La sesion vive en la
 * memoria de Tomcat y no se puede cerrar desde fuera, asi que cada peticion autenticada comprueba el estado actual del
 * usuario (el mismo punto donde ya se comprueba la marca de cambio de contrasena).
 *
 *  - CP-SEG-15: con la cuenta DESACTIVADA, BLOQUEADA o EN_REVISION la sesion no vale, aunque no haya cambiado la contrasena.
 *  - CP-SEG-16: con la cuenta ACTIVA la sesion sigue valiendo.
 *  - CP-SEG-17: un usuario sin estado informado no vale (se falla cerrado).
 */
@ExtendWith(MockitoExtension.class)
class ValidadorSesionUsuarioEstadoTest {

    private static final String ID = "665f1c2e9b1e8a3d4c5b6a79";
    private static final Instant INICIO = Instant.parse("2026-10-19T10:00:00.000Z");

    @Mock
    private RepositorioUsuario repositorioUsuario;

    private ValidadorSesionUsuario validador;

    @BeforeEach
    void prepararValidador() {
        validador = new ValidadorSesionUsuario(repositorioUsuario);
    }

    private void dadoUsuarioConEstado(EstadoUsuario estado) {
        Usuario usuario = new Usuario("ana@ejemplo.es", "hash", Rol.CLIENTE,
                PerfilUsuario.builder().nombre("Ana").build());
        ReflectionTestUtils.setField(usuario, "id", ID);
        ReflectionTestUtils.setField(usuario, "estado", estado);
        when(repositorioUsuario.buscarMarcaDeCredenciales(ID)).thenReturn(Optional.of(usuario));
    }

    @ParameterizedTest(name = "estado {0}")
    @EnumSource(value = EstadoUsuario.class, names = { "DESACTIVADO", "BLOQUEADO", "EN_REVISION" })
    void sigueVigente_cuentaQueYaNoEstaActiva_noVale(EstadoUsuario estado) { // CP-SEG-15
        dadoUsuarioConEstado(estado);

        assertThat(validador.sigueVigente(ID, INICIO)).isFalse();
    }

    @Test
    void sigueVigente_cuentaActiva_vale() { // CP-SEG-16
        dadoUsuarioConEstado(EstadoUsuario.ACTIVO);

        assertThat(validador.sigueVigente(ID, INICIO)).isTrue();
    }

    @Test
    void sigueVigente_usuarioSinEstado_noVale() { // CP-SEG-17
        dadoUsuarioConEstado(null);

        assertThat(validador.sigueVigente(ID, INICIO)).isFalse();
    }
}
