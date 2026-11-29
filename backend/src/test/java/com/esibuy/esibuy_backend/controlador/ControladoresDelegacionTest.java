package com.esibuy.esibuy_backend.controlador;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;

import com.esibuy.esibuy_backend.dto.DireccionDTO;
import com.esibuy.esibuy_backend.dto.ListaDTO;
import com.esibuy.esibuy_backend.dto.ListaDetalleDTO;
import com.esibuy.esibuy_backend.dto.SolicitudAltaAdministradorDTO;
import com.esibuy.esibuy_backend.dto.SolicitudListaDTO;
import com.esibuy.esibuy_backend.dto.SolicitudModificacionUsuarioDTO;
import com.esibuy.esibuy_backend.modelo.EstadoUsuario;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.servicio.ServicioDireccion;
import com.esibuy.esibuy_backend.servicio.ServicioGestionUsuarios;
import com.esibuy.esibuy_backend.servicio.ServicioListas;

/**
 * Los controladores de listas, gestion de usuarios y direcciones solo delegan: el usuario sale siempre de la sesion
 * (nunca de un parametro) y la respuesta es la del servicio.
 */
class ControladoresDelegacionTest {

    private static final String USUARIO = "665f1c2e9b1d4a0012345678";
    private static final String ID = "665f1c2e9b1d4a0087654321";
    private static final String PRODUCTO = "665f1c2e9b1d4a00bbbbbbbb";

    private static Authentication sesion(String rol) {
        return new TestingAuthenticationToken(USUARIO, null, "ROLE_" + rol);
    }

    @Test
    void listas_usanElUsuarioDeLaSesionYSuPlan() {
        ServicioListas servicio = mock(ServicioListas.class);
        ControladorListas controlador = new ControladorListas(servicio);
        ListaDTO lista = mock(ListaDTO.class);
        ListaDetalleDTO detalle = new ListaDetalleDTO(ID, "Regalos", false, List.of());
        when(servicio.listar(USUARIO)).thenReturn(List.of(lista));
        when(servicio.obtener(USUARIO, ID, true)).thenReturn(detalle);
        when(servicio.crear(USUARIO, "Regalos")).thenReturn(lista);
        when(servicio.renombrar(USUARIO, ID, "Casa")).thenReturn(lista);
        when(servicio.anadirProducto(USUARIO, ID, PRODUCTO, false)).thenReturn(lista);
        when(servicio.quitarProducto(USUARIO, ID, PRODUCTO)).thenReturn(lista);

        assertThat(controlador.listar(sesion("CLIENTE"))).containsExactly(lista);
        assertThat(controlador.obtener(ID, sesion("PREMIUM"))).isSameAs(detalle);
        assertThat(controlador.crear(new SolicitudListaDTO("Regalos"), sesion("CLIENTE")).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
        assertThat(controlador.renombrar(ID, new SolicitudListaDTO("Casa"), sesion("CLIENTE"))).isSameAs(lista);
        assertThat(controlador.anadirProducto(ID, PRODUCTO, sesion("CLIENTE"))).isSameAs(lista);
        assertThat(controlador.quitarProducto(ID, PRODUCTO, sesion("CLIENTE"))).isSameAs(lista);
        assertThat(controlador.eliminar(ID, sesion("CLIENTE")).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(servicio).eliminar(USUARIO, ID);
    }

    @Test
    void gestionDeUsuarios_delegaConElAdministradorDeLaSesion() {
        ServicioGestionUsuarios servicio = mock(ServicioGestionUsuarios.class);
        ControladorGestionUsuarios controlador = new ControladorGestionUsuarios(servicio);
        SolicitudAltaAdministradorDTO alta = mock(SolicitudAltaAdministradorDTO.class);
        SolicitudModificacionUsuarioDTO cambios = new SolicitudModificacionUsuarioDTO("Ana", "Garcia", null, null,
                null, null, null, null, null);

        assertThat(controlador.crearAdministrador(alta).getStatusCode()).isEqualTo(HttpStatus.CREATED);
        controlador.listar(1, 10, Rol.CLIENTE, EstadoUsuario.ACTIVO, "ana");
        controlador.modificar(ID, cambios);
        controlador.bloquear(ID, sesion("ADMIN"));
        controlador.desbloquear(ID, sesion("ADMIN"));
        assertThat(controlador.eliminar(ID, sesion("ADMIN")).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        verify(servicio).crearAdministrador(alta);
        verify(servicio).listar(1, 10, Rol.CLIENTE, EstadoUsuario.ACTIVO, "ana");
        verify(servicio).modificar(ID, cambios);
        verify(servicio).bloquear(ID, USUARIO);
        verify(servicio).desbloquear(ID, USUARIO);
        verify(servicio).eliminar(ID, USUARIO);
    }

    @Test
    void direcciones_lecturaPredeterminadaYBorrado_usanElUsuarioDeLaSesion() {
        ServicioDireccion servicio = mock(ServicioDireccion.class);
        ControladorDireccion controlador = new ControladorDireccion(servicio);
        DireccionDTO direccion = mock(DireccionDTO.class);
        when(servicio.listar(USUARIO)).thenReturn(List.of(direccion));
        when(servicio.obtener(USUARIO, ID)).thenReturn(direccion);
        when(servicio.marcarPredeterminada(USUARIO, ID)).thenReturn(direccion);

        assertThat(controlador.listar(sesion("CLIENTE"))).containsExactly(direccion);
        assertThat(controlador.obtener(ID, sesion("CLIENTE"))).isSameAs(direccion);
        assertThat(controlador.marcarPredeterminada(ID, sesion("CLIENTE"))).isSameAs(direccion);
        assertThat(controlador.eliminar(ID, sesion("CLIENTE")).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(servicio).eliminar(USUARIO, ID);
    }
}
