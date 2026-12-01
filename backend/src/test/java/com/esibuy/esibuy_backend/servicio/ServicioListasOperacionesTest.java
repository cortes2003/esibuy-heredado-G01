package com.esibuy.esibuy_backend.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.test.util.ReflectionTestUtils;

import com.esibuy.esibuy_backend.dto.ListaDetalleDTO;
import com.esibuy.esibuy_backend.dto.ProductoEnListaDTO;
import com.esibuy.esibuy_backend.excepcion.ConflictoNegocioException;
import com.esibuy.esibuy_backend.excepcion.RecursoNoEncontradoException;
import com.esibuy.esibuy_backend.modelo.Favorito;
import com.esibuy.esibuy_backend.modelo.ListaProductos;
import com.esibuy.esibuy_backend.modelo.PrecioProducto;
import com.esibuy.esibuy_backend.modelo.Producto;
import com.esibuy.esibuy_backend.repositorio.RepositorioFavorito;
import com.esibuy.esibuy_backend.repositorio.RepositorioListaProductos;

/**
 * Operaciones sobre las listas del cliente: detalle, alta, cambio de nombre, borrado, productos y migracion de los
 * favoritos antiguos. Complementa a ServicioListasTest.
 */
@ExtendWith(MockitoExtension.class)
class ServicioListasOperacionesTest {

    private static final String USUARIO = "665f1c2e9b1d4a0012345678";
    private static final String LISTA = "665f1c2e9b1d4a0087654321";
    private static final String PRODUCTO = "665f1c2e9b1d4a00bbbbbbbb";
    private static final String OTRO = "665f1c2e9b1d4a00cccccccc";
    private static final ObjectId ID_USUARIO = new ObjectId(USUARIO);

    @Mock
    private RepositorioListaProductos repositorio;
    @Mock
    private RepositorioFavorito repositorioFavorito;
    @Mock
    private MongoTemplate mongoTemplate;
    @InjectMocks
    private ServicioListas servicio;

    private ListaProductos existe(ListaProductos lista, String... productos) {
        ReflectionTestUtils.setField(lista, "id", LISTA);
        for (String producto : productos) {
            lista.anadirProducto(producto);
        }
        when(repositorio.buscarPorIdYUsuario(new ObjectId(LISTA), ID_USUARIO)).thenReturn(Optional.of(lista));
        return lista;
    }

    private static ListaProductos propia() {
        return ListaProductos.nueva(USUARIO, "Regalos");
    }

    private static Producto producto(String id, boolean visible, boolean soloPremium, PrecioProducto precio) {
        return Producto.builder().id(id).nombre("Taza").imagen("taza.png").visible(visible)
                .soloPremium(soloPremium).precio(precio).build();
    }

    @Test
    void obtener_devuelveLosUltimosPrimeroSinLosBorradosYMarcaLaDisponibilidad() {
        String borrado = "665f1c2e9b1d4a00dddddddd";
        existe(propia(), PRODUCTO, borrado, OTRO);
        when(mongoTemplate.find(any(Query.class), org.mockito.ArgumentMatchers.eq(Producto.class)))
                .thenReturn(List.of(producto(PRODUCTO, true, false, new PrecioProducto(12.5, null, null)),
                        producto(OTRO, true, true, null)));

        ListaDetalleDTO detalle = servicio.obtener(USUARIO, LISTA, false);

        assertThat(detalle.productos()).extracting(ProductoEnListaDTO::id).containsExactly(OTRO, PRODUCTO);
        assertThat(detalle.productos()).extracting(ProductoEnListaDTO::disponible).containsExactly(false, true);
        assertThat(detalle.productos()).extracting(ProductoEnListaDTO::precio).containsExactly(null, 12.5);
    }

    @Test
    void obtener_premium_disponeDeLosSoloPremiumPeroNoDeLosOcultos() {
        existe(propia(), PRODUCTO, OTRO);
        when(mongoTemplate.find(any(Query.class), org.mockito.ArgumentMatchers.eq(Producto.class)))
                .thenReturn(List.of(producto(PRODUCTO, false, false, null), producto(OTRO, true, true, null)));

        ListaDetalleDTO detalle = servicio.obtener(USUARIO, LISTA, true);

        assertThat(detalle.productos()).extracting(ProductoEnListaDTO::disponible).containsExactly(true, false);
    }

    @Test
    void obtener_listaVacia_noConsultaProductos() {
        existe(propia());

        assertThat(servicio.obtener(USUARIO, LISTA, false).productos()).isEmpty();
        verify(mongoTemplate, never()).find(any(Query.class), org.mockito.ArgumentMatchers.eq(Producto.class));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"no-es-un-id"})
    void obtener_idDeListaNoValido_esInexistente(String idLista) {
        assertThatThrownBy(() -> servicio.obtener(USUARIO, idLista, false))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void obtener_listaAjena_esInexistente() {
        when(repositorio.buscarPorIdYUsuario(new ObjectId(LISTA), ID_USUARIO)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.obtener(USUARIO, LISTA, false))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void listar_poneComoPortadaLasImagenesDeLosUltimosGuardados() {
        ListaProductos lista = propia();
        lista.anadirProducto(PRODUCTO);
        lista.anadirProducto(OTRO);
        when(repositorio.existeFavoritos(ID_USUARIO)).thenReturn(true);
        when(repositorio.buscarPorUsuario(ID_USUARIO)).thenReturn(List.of(lista));
        when(mongoTemplate.find(any(Query.class), org.mockito.ArgumentMatchers.eq(Producto.class)))
                .thenReturn(List.of(producto(PRODUCTO, true, false, null)));

        assertThat(servicio.listar(USUARIO)).hasSize(1);
        verify(mongoTemplate).find(any(Query.class), org.mockito.ArgumentMatchers.eq(Producto.class));
    }

    @Test
    void crear_normalizaElNombreYGuarda() {
        when(repositorio.existeFavoritos(ID_USUARIO)).thenReturn(true);
        when(repositorio.save(any(ListaProductos.class))).thenAnswer(i -> i.getArgument(0));

        assertThat(servicio.crear(USUARIO, "  Para   casa ").nombre()).isEqualTo("Para casa");
    }

    @Test
    void crear_conElMaximoDeListas_seRechaza() {
        when(repositorio.existeFavoritos(ID_USUARIO)).thenReturn(true);
        when(repositorio.contarPorUsuario(ID_USUARIO)).thenReturn((long) ServicioListas.MAXIMO_LISTAS);

        assertThatThrownBy(() -> servicio.crear(USUARIO, "Otra")).isInstanceOf(ConflictoNegocioException.class);
        verify(repositorio, never()).save(any());
    }

    @Test
    void crear_nombreRepetido_seRechaza() {
        when(repositorio.existeFavoritos(ID_USUARIO)).thenReturn(true);
        when(repositorio.existePorUsuarioYNombre(ID_USUARIO, "Regalos")).thenReturn(true);

        assertThatThrownBy(() -> servicio.crear(USUARIO, "Regalos")).isInstanceOf(ConflictoNegocioException.class)
                .hasMessage(ServicioListas.MENSAJE_NOMBRE_DUPLICADO);
    }

    @Test
    void crear_nombreOcupadoPorOtraPeticionALaVez_seRechazaComoDuplicado() {
        when(repositorio.existeFavoritos(ID_USUARIO)).thenReturn(true);
        when(repositorio.save(any(ListaProductos.class))).thenThrow(new DuplicateKeyException("duplicada"));

        assertThatThrownBy(() -> servicio.crear(USUARIO, "Regalos")).isInstanceOf(ConflictoNegocioException.class)
                .hasMessage(ServicioListas.MENSAJE_NOMBRE_DUPLICADO);
    }

    @Test
    void renombrar_nombreNuevoLibre_loGuarda() {
        existe(propia());
        when(repositorio.save(any(ListaProductos.class))).thenAnswer(i -> i.getArgument(0));

        assertThat(servicio.renombrar(USUARIO, LISTA, "Cumple").nombre()).isEqualTo("Cumple");
        verify(repositorio).existePorUsuarioYNombre(ID_USUARIO, "Cumple");
    }

    @Test
    void renombrar_soloCambiaMayusculas_noCompruebaSiEstaOcupado() {
        existe(propia());
        when(repositorio.save(any(ListaProductos.class))).thenAnswer(i -> i.getArgument(0));

        assertThat(servicio.renombrar(USUARIO, LISTA, "REGALOS").nombre()).isEqualTo("REGALOS");
        verify(repositorio, never()).existePorUsuarioYNombre(any(), any());
    }

    @Test
    void renombrarYEliminar_listaPorDefecto_seRechazan() {
        existe(ListaProductos.favoritos(USUARIO));

        assertThatThrownBy(() -> servicio.renombrar(USUARIO, LISTA, "Otra"))
                .isInstanceOf(ConflictoNegocioException.class);
        assertThatThrownBy(() -> servicio.eliminar(USUARIO, LISTA)).isInstanceOf(ConflictoNegocioException.class);
        verify(repositorio, never()).delete(any());
    }

    @Test
    void eliminar_listaPropia_laBorra() {
        ListaProductos lista = existe(propia());

        servicio.eliminar(USUARIO, LISTA);

        verify(repositorio).delete(lista);
    }

    @Test
    void anadirProducto_disponible_loGuarda() {
        ListaProductos lista = existe(propia());
        when(mongoTemplate.exists(any(Query.class), org.mockito.ArgumentMatchers.eq(Producto.class))).thenReturn(true);
        when(repositorio.save(lista)).thenReturn(lista);

        servicio.anadirProducto(USUARIO, LISTA, PRODUCTO, false);

        assertThat(lista.getIdProductos()).containsExactly(PRODUCTO);
    }

    @Test
    void anadirProducto_yaPresente_noVuelveAGuardar() {
        existe(propia(), PRODUCTO);
        when(mongoTemplate.exists(any(Query.class), org.mockito.ArgumentMatchers.eq(Producto.class))).thenReturn(true);

        servicio.anadirProducto(USUARIO, LISTA, PRODUCTO, true);

        verify(repositorio, never()).save(any());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"no-es-un-id", PRODUCTO})
    void anadirProducto_idNoValidoONoDisponible_esInexistente(String idProducto) {
        existe(propia());

        assertThatThrownBy(() -> servicio.anadirProducto(USUARIO, LISTA, idProducto, false))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage(ServicioListas.MENSAJE_PRODUCTO_NO_ENCONTRADO);
    }

    @Test
    void anadirProducto_listaLlena_seRechaza() {
        List<String> productos = new ArrayList<>();
        for (int i = 0; i < ServicioListas.MAXIMO_PRODUCTOS; i++) {
            productos.add(new ObjectId().toHexString());
        }
        existe(propia(), productos.toArray(String[]::new));
        when(mongoTemplate.exists(any(Query.class), org.mockito.ArgumentMatchers.eq(Producto.class))).thenReturn(true);

        assertThatThrownBy(() -> servicio.anadirProducto(USUARIO, LISTA, PRODUCTO, false))
                .isInstanceOf(ConflictoNegocioException.class);
    }

    @Test
    void quitarProducto_soloGuardaSiEstaba() {
        ListaProductos lista = existe(propia(), PRODUCTO);
        when(repositorio.save(lista)).thenReturn(lista);

        servicio.quitarProducto(USUARIO, LISTA, OTRO);
        verify(repositorio, never()).save(any());

        servicio.quitarProducto(USUARIO, LISTA, PRODUCTO);
        verify(repositorio).save(lista);
        assertThat(lista.getIdProductos()).isEmpty();
    }

    @Test
    void favoritos_devuelveLaListaPorDefecto() {
        ListaProductos favoritos = ListaProductos.favoritos(USUARIO);
        when(repositorio.existeFavoritos(ID_USUARIO)).thenReturn(true);
        when(repositorio.buscarFavoritos(ID_USUARIO)).thenReturn(Optional.of(favoritos));

        assertThat(servicio.favoritos(USUARIO)).isSameAs(favoritos);
    }

    @Test
    void favoritos_siNoApareceTrasAsegurarla_fallaClaramente() {
        when(repositorio.existeFavoritos(ID_USUARIO)).thenReturn(true);
        when(repositorio.buscarFavoritos(ID_USUARIO)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.favoritos(USUARIO)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void favoritos_antiguos_sePasanALaListaPorOrdenDeAnadidoYSeBorran() {
        ListaProductos favoritos = ListaProductos.favoritos(USUARIO);
        List<Favorito> antiguos = List.of(
                new Favorito(USUARIO, OTRO, Instant.parse("2026-02-01T00:00:00Z")),
                new Favorito(USUARIO, PRODUCTO, null));
        when(repositorio.existeFavoritos(ID_USUARIO)).thenReturn(true);
        when(repositorioFavorito.buscarPorCliente(ID_USUARIO)).thenReturn(antiguos);
        when(repositorio.buscarFavoritos(ID_USUARIO)).thenReturn(Optional.of(favoritos));

        servicio.favoritos(USUARIO);

        assertThat(favoritos.getIdProductos()).containsExactly(PRODUCTO, OTRO);
        verify(repositorio).save(favoritos);
        verify(repositorioFavorito).deleteAll(anyList());
    }
}
