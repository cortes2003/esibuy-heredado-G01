
package com.esibuy.esibuy_backend.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import com.esibuy.esibuy_backend.modelo.PerfilUsuario;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.modelo.Usuario;

import java.util.List;

class ProteccionDniDTOTest {

    private static final String DNI = "12345678Z";
    private static final String DNI_OCULTO = "******78Z";

    @Test
    void perfilDtoOcultaElDni() {
        Usuario usuario = usuarioDePrueba();

        PerfilDTO resultado = PerfilDTO.desde(usuario);

        assertEquals(DNI_OCULTO, resultado.dni());
        assertNotEquals(DNI, resultado.dni());
    }

    @Test
    void usuarioDtoOcultaElDni() {
        Usuario usuario = usuarioDePrueba();

        UsuarioDTO resultado = UsuarioDTO.desde(usuario);

        assertEquals(DNI_OCULTO, resultado.dni());
        assertNotEquals(DNI, resultado.dni());
    }

    private Usuario usuarioDePrueba() {
        Usuario usuario = mock(Usuario.class);
        PerfilUsuario perfil = mock(PerfilUsuario.class);

        when(usuario.getPerfil()).thenReturn(perfil);
        when(usuario.getRoles()).thenReturn(List.of(Rol.CLIENTE));

        when(perfil.getDni()).thenReturn(DNI);

        return usuario;
    }
}
