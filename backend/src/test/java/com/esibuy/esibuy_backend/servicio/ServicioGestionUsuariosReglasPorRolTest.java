package com.esibuy.esibuy_backend.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DuplicateKeyException;

import com.esibuy.esibuy_backend.dto.SolicitudModificacionUsuarioDTO;
import com.esibuy.esibuy_backend.excepcion.CodigoError;
import com.esibuy.esibuy_backend.excepcion.DatosInvalidosException;
import com.esibuy.esibuy_backend.excepcion.RegistroNoCompletadoException;
import com.esibuy.esibuy_backend.excepcion.UsuarioConProductosException;
import com.esibuy.esibuy_backend.excepcion.UsuarioNoEncontradoException;
import com.esibuy.esibuy_backend.modelo.EstadoUsuario;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.modelo.Usuario;

/**
 * Reglas de la gestion de usuarios que dependen del rol o del estado de la base: modificacion (DNI o CIF, nombre
 * comercial, categoria, avatar, fecha), borrado y alta simultanea.
 */
class ServicioGestionUsuariosReglasPorRolTest extends ServicioGestionUsuariosBase {

    private static final String CATEGORIA = "665f1c2e9b1d4a0012345678";

    private static SolicitudModificacionUsuarioDTO solicitud(String dni, LocalDate nacimiento, String comercial,
            String categoria, String avatar) {
        return new SolicitudModificacionUsuarioDTO("Ana", "Garcia", dni, "612345678", "Ciudad Real", nacimiento,
                comercial, categoria, avatar);
    }

    private Usuario existente(Rol rol) {
        Usuario usuario = usuario(ID_USUARIO, rol, EstadoUsuario.ACTIVO);
        existeEnBaseDeDatos(usuario);
        return usuario;
    }

    @Test
    void modificar_vendedorConCifNombreComercialYCategoria_losGuarda() {
        Usuario usuario = existente(Rol.VENDEDOR);
        guardarDevuelveLoMismo();
        when(repositorioCategoria.existsById(CATEGORIA)).thenReturn(true);

        servicio.modificar(ID_USUARIO, solicitud("B12345678", null, "Tazas Ana", CATEGORIA, null));

        assertThat(usuario.getPerfil().getNombreComercial()).isEqualTo("Tazas Ana");
        verify(repositorioUsuario).save(usuario);
    }

    @Test
    void modificar_vendedorConNombreOcupadoYCategoriaInexistente_informaDeAmbos() {
        existente(Rol.VENDEDOR);
        when(repositorioUsuario.existePorNombreComercial(any())).thenReturn(true);
        when(repositorioCategoria.existsById(CATEGORIA)).thenReturn(false);

        assertThatThrownBy(() -> servicio.modificar(ID_USUARIO,
                solicitud(null, null, "Tazas Ana", CATEGORIA, null)))
                .isInstanceOfSatisfying(DatosInvalidosException.class, e -> assertThat(e.getErrores().toString())
                        .contains(CodigoError.NOMBRE_COMERCIAL_DUPLICADO.name())
                        .contains(CodigoError.CATEGORIA_INEXISTENTE.name()));
        verify(repositorioUsuario, never()).save(any());
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"CLIENTE", "PREMIUM"})
    void modificar_cliente_ignoraLosCamposDeVendedor(String rol) {
        Usuario usuario = existente(Rol.valueOf(rol));
        guardarDevuelveLoMismo();

        servicio.modificar(ID_USUARIO,
                solicitud("12345678Z", LocalDate.of(1990, 1, 1), "Tazas Ana", CATEGORIA, null));

        assertThat(usuario.getPerfil().getNombreComercial()).isNull();
        verify(repositorioCategoria, never()).existsById(any());
    }

    @Test
    void modificar_administrador_ignoraLaFechaDeNacimiento() {
        Usuario usuario = existente(Rol.ADMIN);
        guardarDevuelveLoMismo();

        servicio.modificar(ID_USUARIO, solicitud(null, LocalDate.of(1990, 1, 1), null, null, null));

        assertThat(usuario.getPerfil().getFechaNacimiento()).isNull();
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"CLIENTE", "VENDEDOR"})
    void modificar_dniMalFormado_seRechaza(String rol) {
        existente(Rol.valueOf(rol));

        assertThatThrownBy(() -> servicio.modificar(ID_USUARIO, solicitud("123", null, null, null, null)))
                .isInstanceOf(DatosInvalidosException.class);
        verify(repositorioUsuario, never()).save(any());
    }

    @Test
    void modificar_fechaFuturaCategoriaMalFormadaYAvatarNoPermitido_seRechazanSinConsultarLaBase() {
        assertThatThrownBy(() -> servicio.modificar(ID_USUARIO,
                solicitud(null, LocalDate.of(2090, 1, 1), null, "<x>", "avatar-99")))
                .isInstanceOfSatisfying(DatosInvalidosException.class, e -> assertThat(e.getErrores().toString())
                        .contains("fechaNacimiento", "categoriaPrincipalId", "avatar"));
        verify(repositorioUsuario, never()).findById(any());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"no-es-un-id"})
    void bloquear_idNoValido_usuarioNoEncontrado(String id) {
        assertThatThrownBy(() -> servicio.bloquear(id, ID_ADMIN)).isInstanceOf(UsuarioNoEncontradoException.class);
    }

    @ParameterizedTest(name = "{0} productos")
    @ValueSource(longs = {1, 3})
    void eliminar_administradorConProductos_seRechaza(long productos) {
        existente(Rol.ADMIN);
        when(repositorioProducto.contarPorVendedor(any())).thenReturn(productos);

        assertThatThrownBy(() -> servicio.eliminar(ID_USUARIO, ID_ADMIN))
                .isInstanceOf(UsuarioConProductosException.class)
                .hasMessageContaining(productos == 1 ? "1 producto " : "3 productos");
        verify(repositorioUsuario, never()).deleteById(any());
    }

    @Test
    void crearAdministrador_altaSimultaneaConElMismoEmail_respuestaGenerica() {
        when(validadorDominioEmail.tieneDominioValido(EMAIL_NUEVO_ADMIN)).thenReturn(true);
        when(codificadorContrasena.encode(CONTRASENA)).thenReturn("hash");
        when(repositorioUsuario.save(any())).thenThrow(new DuplicateKeyException("duplicada"));

        assertThatThrownBy(() -> servicio.crearAdministrador(solicitudAlta(CONTRASENA, CONTRASENA)))
                .isInstanceOf(RegistroNoCompletadoException.class);
    }
}
