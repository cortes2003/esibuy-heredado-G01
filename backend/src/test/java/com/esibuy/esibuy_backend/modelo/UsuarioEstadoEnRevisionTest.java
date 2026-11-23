package com.esibuy.esibuy_backend.modelo;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * HU-13, T13.1, CP-LOG-29: el estado EN_REVISION existe en EstadoUsuario y un usuario puede pasar a el.
 * La cuenta en revision es la que aun no puede entrar mientras el equipo la revisa (el login la trata en
 * ServicioAutenticacion; ver ServicioAutenticacionCuentaEnRevisionTest).
 */
class UsuarioEstadoEnRevisionTest {

    private static Usuario usuario() {
        return new Usuario("cliente@ejemplo.es", "hash-de-prueba", Rol.CLIENTE,
                PerfilUsuario.builder().nombre("Ana").apellidos("Garcia").telefono("612345678").build());
    }

    @Test
    void cpLog29_estadoUsuario_incluyeEnRevisionSinQuitarLosAnteriores() {
        assertThat(EstadoUsuario.values())
                .containsExactlyInAnyOrder(EstadoUsuario.ACTIVO, EstadoUsuario.DESACTIVADO,
                        EstadoUsuario.BLOQUEADO, EstadoUsuario.EN_REVISION);
        assertThat(EstadoUsuario.valueOf("EN_REVISION")).isEqualTo(EstadoUsuario.EN_REVISION);
    }

    @Test
    void cpLog29_cambiarEstado_admiteEnRevisionYSePuedeSalirDeEl() {
        Usuario usuario = usuario();

        usuario.cambiarEstado(EstadoUsuario.EN_REVISION);
        assertThat(usuario.getEstado()).isEqualTo(EstadoUsuario.EN_REVISION);

        usuario.cambiarEstado(EstadoUsuario.ACTIVO);
        assertThat(usuario.getEstado()).isEqualTo(EstadoUsuario.ACTIVO);
    }
}
