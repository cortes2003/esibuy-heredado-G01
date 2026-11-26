package com.esibuy.esibuy_backend.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;

import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;

import com.esibuy.esibuy_backend.modelo.EstadoUsuario;
import com.esibuy.esibuy_backend.modelo.Favorito;
import com.esibuy.esibuy_backend.modelo.ListaProductos;
import com.esibuy.esibuy_backend.modelo.PerfilUsuario;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.modelo.Usuario;
import com.esibuy.esibuy_backend.repositorio.RepositorioFavorito;
import com.esibuy.esibuy_backend.repositorio.RepositorioListaProductos;
import com.esibuy.esibuy_backend.repositorio.RepositorioUsuario;
import com.esibuy.esibuy_backend.servicio.ServicioDestinatariosBajadaPrecio.Destinatario;

@ExtendWith(MockitoExtension.class)
class ServicioDestinatariosBajadaPrecioTest {
    private static final String PRODUCTO = "64b700000000000000000001";
    private static final String CLIENTE = "64b700000000000000000002";
    private static final String PREMIUM = "64b700000000000000000003";
    @Mock private RepositorioListaProductos listas;
    @Mock private RepositorioFavorito antiguos;
    @Mock private RepositorioUsuario usuarios;
    @InjectMocks private ServicioDestinatariosBajadaPrecio servicio;

    private BajadaPrecioProducto cambio(boolean visible, boolean exclusivo) {
        return new BajadaPrecioProducto(PRODUCTO, "Reloj", 100, 80, 90, 70, visible, exclusivo);
    }

    private ListaProductos favorito(String idCliente) {
        ListaProductos lista = ListaProductos.favoritos(idCliente);
        lista.anadirProducto(PRODUCTO);
        return lista;
    }

    private Usuario usuario(String id, Rol rol) {
        Usuario usuario = new Usuario(id, "prueba@ejemplo.es", "hash", rol,
                PerfilUsuario.builder().nombre("Ana").apellidos("Garcia").build(), null, null);
        usuario.cambiarEstado(EstadoUsuario.ACTIVO);
        return usuario;
    }

    private void dosClientes() {
        when(listas.buscarFavoritosPorProducto(new ObjectId(PRODUCTO)))
                .thenReturn(List.of(favorito(CLIENTE), favorito(PREMIUM)));
        when(usuarios.buscarClientesActivosPorIds(List.of(new ObjectId(CLIENTE), new ObjectId(PREMIUM))))
                .thenReturn(List.of(usuario(CLIENTE, Rol.CLIENTE), usuario(PREMIUM, Rol.PREMIUM)));
    }

    @Test
    void cpNot02_productoNormalIncluyeAmbosRolesConSusPrecios() {
        dosClientes();
        assertThat(servicio.obtener(cambio(true, false))).containsExactly(
                new Destinatario(CLIENTE, 100, 80), new Destinatario(PREMIUM, 90, 70));
        verify(usuarios).buscarClientesActivosPorIds(List.of(new ObjectId(CLIENTE), new ObjectId(PREMIUM)));
        verify(listas, never()).save(any());
        verify(antiguos, never()).deleteAll(any());
    }

    @Test
    void cpNot02_productoExclusivoSoloIncluyePremium() {
        dosClientes();
        assertThat(servicio.obtener(cambio(true, true))).containsExactly(new Destinatario(PREMIUM, 90, 70));
    }

    @Test
    void cpNot02_descuentoSoloPremiumNoNotificaAlClienteNormal() {
        dosClientes();
        assertThat(servicio.obtener(new BajadaPrecioProducto(PRODUCTO, "Reloj", 100, 100, 100, 80, true, false)))
                .containsExactly(new Destinatario(PREMIUM, 100, 80));
    }

    @Test
    void cpNot02_bajadaNormalConSubidaPremiumSoloNotificaAlNormal() {
        dosClientes();
        assertThat(servicio.obtener(new BajadaPrecioProducto(PRODUCTO, "Reloj", 100, 90, 50, 90, true, false)))
                .containsExactly(new Destinatario(CLIENTE, 100, 90));
    }

    @Test
    void cpNot02_sinBajadaParaNingunRolNoConsultaDestinatarios() {
        assertThat(servicio.obtener(new BajadaPrecioProducto(PRODUCTO, "Reloj", 100, 100, 80, 90, true, false)))
                .isEmpty();
        verifyNoInteractions(listas, antiguos, usuarios);
    }

    @Test
    void cpNot02_productoInactivoNoConsultaDestinatarios() {
        assertThat(servicio.obtener(cambio(false, false))).isEmpty();
        verifyNoInteractions(listas, antiguos, usuarios);
    }

    @Test
    void cpNot02_productoSinFavoritosNoConsultaUsuarios() {
        assertThat(servicio.obtener(cambio(true, false))).isEmpty();
        verifyNoInteractions(usuarios);
    }

    @Test
    void cpNot02_otraListaYFavoritoDeOtroProductoNoCuentan() {
        ListaProductos otra = ListaProductos.nueva(CLIENTE, "Regalos");
        otra.anadirProducto(PRODUCTO);
        ListaProductos favoritoSinProducto = ListaProductos.favoritos(PREMIUM);
        when(listas.buscarFavoritosPorProducto(new ObjectId(PRODUCTO))).thenReturn(List.of(otra, favoritoSinProducto));
        assertThat(servicio.obtener(cambio(true, false))).isEmpty();
        verifyNoInteractions(usuarios);
    }

    @Test
    void cpNot02_favoritosPendientesDeMigrarTambienCuentan() {
        when(antiguos.buscarPorProducto(new ObjectId(PRODUCTO)))
                .thenReturn(List.of(new Favorito(CLIENTE, PRODUCTO, Instant.EPOCH)));
        when(usuarios.buscarClientesActivosPorIds(List.of(new ObjectId(CLIENTE))))
                .thenReturn(List.of(usuario(CLIENTE, Rol.CLIENTE)));
        assertThat(servicio.obtener(cambio(true, false))).containsExactly(new Destinatario(CLIENTE, 100, 80));
        verify(antiguos, never()).deleteAll(any());
    }

    @Test
    void cpNot02_deduplicaListasFavoritosAntiguosYUsuarios() {
        ListaProductos lista = favorito(CLIENTE);
        when(listas.buscarFavoritosPorProducto(new ObjectId(PRODUCTO))).thenReturn(List.of(lista, lista));
        Favorito antiguo = new Favorito(CLIENTE, PRODUCTO, Instant.EPOCH);
        when(antiguos.buscarPorProducto(new ObjectId(PRODUCTO))).thenReturn(List.of(antiguo, antiguo));
        when(usuarios.buscarClientesActivosPorIds(List.of(new ObjectId(CLIENTE))))
                .thenReturn(List.of(usuario(CLIENTE, Rol.CLIENTE), usuario(CLIENTE, Rol.CLIENTE)));
        var resultado = servicio.obtener(cambio(true, false));
        assertThat(resultado).containsExactly(new Destinatario(CLIENTE, 100, 80));
        assertThatThrownBy(resultado::clear).isInstanceOf(UnsupportedOperationException.class);
    }

    @ParameterizedTest
    @EnumSource(value = EstadoUsuario.class, names = "ACTIVO", mode = EnumSource.Mode.EXCLUDE)
    void cpNot02_cuentasNoActivasQuedanExcluidas(EstadoUsuario estado) {
        when(listas.buscarFavoritosPorProducto(new ObjectId(PRODUCTO))).thenReturn(List.of(favorito(CLIENTE)));
        Usuario usuario = usuario(CLIENTE, Rol.CLIENTE);
        usuario.cambiarEstado(estado);
        when(usuarios.buscarClientesActivosPorIds(List.of(new ObjectId(CLIENTE)))).thenReturn(List.of(usuario));
        assertThat(servicio.obtener(cambio(true, false))).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = {"ADMIN", "VENDEDOR"})
    void cpNot02_rolesNoClienteQuedanExcluidos(Rol rol) {
        when(listas.buscarFavoritosPorProducto(new ObjectId(PRODUCTO))).thenReturn(List.of(favorito(CLIENTE)));
        when(usuarios.buscarClientesActivosPorIds(List.of(new ObjectId(CLIENTE))))
                .thenReturn(List.of(usuario(CLIENTE, rol)));
        assertThat(servicio.obtener(cambio(true, false))).isEmpty();
    }

    @Test
    void cpNot02_noIncluyeUsuariosQueNoSonCandidatos() {
        when(listas.buscarFavoritosPorProducto(new ObjectId(PRODUCTO))).thenReturn(List.of(favorito(CLIENTE)));
        when(usuarios.buscarClientesActivosPorIds(List.of(new ObjectId(CLIENTE))))
                .thenReturn(List.of(usuario(PREMIUM, Rol.PREMIUM)));
        assertThat(servicio.obtener(cambio(true, false))).isEmpty();
    }

    @Test
    void cpNot02_idDeProductoInvalidoNoConsultaLaBase() {
        assertThat(servicio.obtener(new BajadaPrecioProducto("invalido", "Reloj", 100, 80, 90, 70, true, false)))
                .isEmpty();
        assertThat(servicio.obtener(null)).isEmpty();
        verifyNoInteractions(listas, antiguos, usuarios);
    }

    @Test
    void cpNot02_falloAlConsultarFavoritosSePropagaSinSeleccionParcial() {
        when(listas.buscarFavoritosPorProducto(new ObjectId(PRODUCTO)))
                .thenThrow(new DataAccessResourceFailureException("Sin conexion"));
        assertThatThrownBy(() -> servicio.obtener(cambio(true, false)))
                .isInstanceOf(DataAccessResourceFailureException.class);
        verifyNoInteractions(usuarios);
    }
}
