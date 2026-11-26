package com.esibuy.esibuy_backend.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataAccessResourceFailureException;

import com.esibuy.esibuy_backend.dto.ProductoAltaDTO;
import com.esibuy.esibuy_backend.excepcion.ProductoInvalidoException;
import com.esibuy.esibuy_backend.excepcion.ConflictoNegocioException;
import com.esibuy.esibuy_backend.excepcion.ProductoNoEncontradoException;
import com.esibuy.esibuy_backend.excepcion.StockModificadoException;
import com.esibuy.esibuy_backend.modelo.Categoria;
import com.esibuy.esibuy_backend.modelo.PrecioProducto;
import com.esibuy.esibuy_backend.modelo.Producto;
import com.esibuy.esibuy_backend.repositorio.RepositorioCategoria;
import com.esibuy.esibuy_backend.repositorio.RepositorioProducto;

@ExtendWith(MockitoExtension.class)
class ServicioProductoBajadaPrecioTest {
    private static final String VENDEDOR = "64b700000000000000000001";
    private static final String PRODUCTO = "64b700000000000000000002";
    private static final String CATEGORIA = "64b700000000000000000003";
    @Mock private RepositorioProducto productos;
    @Mock private RepositorioCategoria categorias;
    @Mock private ApplicationEventPublisher eventos;

    private ServicioProductoImpl servicio() {
        return new ServicioProductoImpl(productos, categorias, null, null, eventos);
    }

    private Producto preparar(double base, Double descuento, Double premium) {
        Producto producto = Producto.builder().id(PRODUCTO).idVendedor(VENDEDOR)
                .idCategorias(List.of(CATEGORIA)).nombre("Reloj").descripcion("Reloj de prueba.")
                .precio(new PrecioProducto(base, descuento, premium)).stock(4).visible(true).build();
        when(categorias.findAllById(List.of(CATEGORIA)))
                .thenReturn(List.of(new Categoria(CATEGORIA, "Moda", "Ropa y accesorios.")));
        when(productos.findById(PRODUCTO)).thenReturn(Optional.of(producto));
        return producto;
    }

    private ProductoAltaDTO datos(Double base, Double descuento, Double premium) {
        return new ProductoAltaDTO("Reloj actualizado", "Otra descripcion.", base, List.of(CATEGORIA),
                4, null, null, descuento, premium, null);
    }

    @ParameterizedTest
    @CsvSource(nullValues = "-", value = {
        "100, -, -, 80, -, -, true, true",
        "80, -, -, 100, -, -, false, false",
        "100, -, -, 100, -, -, false, false",
        "100, 20, -, 90, -, -, false, false",
        "100, 10, -, 110, 30, -, true, true",
        "100, -, -, 100, -, 20, false, true",
        "100, -, 50, 90, -, -, true, false",
        "100, 20, -, 80, -, -, false, false",
        "100, 10, 10, 100, 5, 15, false, false",
        "79.999, -, -, 80, -, -, false, false",
        "75, -, -, 74.99, -, -, true, true",
        "19.99, 10, 5, 19.99, 10, 6, false, true",
        "100, -, -, 100, 100, -, true, true",
    })
    void cpNot01_comparaPreciosEfectivosPorTipoDeCliente(double baseAnterior, Double descuentoAnterior,
            Double premiumAnterior, double baseNueva, Double descuentoNuevo, Double premiumNuevo,
            boolean bajaNormal, boolean bajaPremium) {
        preparar(baseAnterior, descuentoAnterior, premiumAnterior);
        when(productos.save(any(Producto.class))).thenAnswer(invocacion -> invocacion.getArgument(0));
        servicio().modificarProducto(VENDEDOR, PRODUCTO, datos(baseNueva, descuentoNuevo, premiumNuevo), null);

        if (!bajaNormal && !bajaPremium) {
            verifyNoInteractions(eventos);
            verify(productos).save(any(Producto.class));
            return;
        }
        ArgumentCaptor<BajadaPrecioProducto> captura = ArgumentCaptor.forClass(BajadaPrecioProducto.class);
        var orden = inOrder(productos, eventos);
        orden.verify(productos).save(any(Producto.class));
        orden.verify(eventos).publishEvent(captura.capture());
        orden.verifyNoMoreInteractions();
        BajadaPrecioProducto cambio = captura.getValue();
        assertThat(cambio.idProducto()).isEqualTo(PRODUCTO);
        assertThat(cambio.nombreProducto()).isEqualTo("Reloj actualizado");
        assertThat(cambio.hayBajadaPara(false)).isEqualTo(bajaNormal);
        assertThat(cambio.hayBajadaPara(true)).isEqualTo(bajaPremium);
    }

    @Test
    void cpNot01_conservaLosImportesAunqueElProductoVuelvaACambiar() {
        Producto producto = preparar(100, 10.0, 5.0);
        when(productos.save(any(Producto.class))).thenAnswer(invocacion -> invocacion.getArgument(0));
        servicio().modificarProducto(VENDEDOR, PRODUCTO, datos(80.0, 10.0, 5.0), null);
        ArgumentCaptor<BajadaPrecioProducto> captura = ArgumentCaptor.forClass(BajadaPrecioProducto.class);
        verify(eventos).publishEvent(captura.capture());
        producto.modificarDatos("Otro nombre", "Otra descripcion.", List.of(CATEGORIA), null, 50.0, 0.0);
        assertThat(captura.getValue().precioAnterior()).isEqualTo(90);
        assertThat(captura.getValue().precioNuevo()).isEqualTo(72);
        assertThat(captura.getValue().precioAnteriorPremium()).isEqualTo(85);
        assertThat(captura.getValue().precioNuevoPremium()).isEqualTo(68);
        assertThat(captura.getValue().nombreProducto()).isEqualTo("Reloj actualizado");
    }

    @Test
    void cpNot01_utilizaElPrecioDevueltoPorLaPersistencia() {
        Producto producto = preparar(100, null, null);
        Producto guardado = Producto.builder().id(PRODUCTO).idVendedor(VENDEDOR)
                .idCategorias(List.of(CATEGORIA)).nombre("Nombre guardado")
                .precio(new PrecioProducto(90.0, null, null)).visible(false).soloPremium(true).build();
        when(productos.save(producto)).thenReturn(guardado);
        servicio().modificarProducto(VENDEDOR, PRODUCTO, datos(80.0, null, null), null);
        ArgumentCaptor<BajadaPrecioProducto> captura = ArgumentCaptor.forClass(BajadaPrecioProducto.class);
        verify(eventos).publishEvent(captura.capture());
        assertThat(captura.getValue().precioNuevo()).isEqualTo(90);
        assertThat(captura.getValue().nombreProducto()).isEqualTo("Nombre guardado");
        assertThat(captura.getValue().visible()).isFalse();
        assertThat(captura.getValue().soloPremium()).isTrue();
    }

    @Test
    void cpNot01_falloDeGuardadoNoPublicaElCambio() {
        preparar(100, null, null);
        when(productos.save(any(Producto.class))).thenThrow(new DataAccessResourceFailureException("Sin conexion"));
        assertThatThrownBy(() -> servicio().modificarProducto(VENDEDOR, PRODUCTO, datos(80.0, null, null), null))
                .isInstanceOf(DataAccessResourceFailureException.class);
        verifyNoInteractions(eventos);
    }

    @Test
    void cpNot01_productoAjenoNoSeGuardaNiPublica() {
        Producto producto = preparar(100, null, null);
        when(productos.findById(PRODUCTO)).thenReturn(Optional.of(Producto.builder()
                .id(PRODUCTO).idVendedor("64b700000000000000000099").precio(producto.getPrecio()).build()));
        assertThatThrownBy(() -> servicio().modificarProducto(VENDEDOR, PRODUCTO, datos(80.0, null, null), null))
                .isInstanceOf(ProductoNoEncontradoException.class);
        verify(productos, never()).save(any());
        verifyNoInteractions(eventos);
    }

    @Test
    void cpNot01_conflictoDeStockNoSeGuardaNiPublica() {
        preparar(100, null, null);
        assertThatThrownBy(() -> servicio().modificarProducto(VENDEDOR, PRODUCTO, datos(80.0, null, null), 3))
                .isInstanceOf(StockModificadoException.class);
        verify(productos, never()).save(any());
        verifyNoInteractions(eventos);
    }

    @ParameterizedTest
    @ValueSource(doubles = {-1, 0, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY})
    void cpNot01_precioInvalidoNoSeGuardaNiPublica(double precio) {
        assertThatThrownBy(() -> servicio().modificarProducto(VENDEDOR, PRODUCTO, datos(precio, null, null), null))
                .isInstanceOf(ProductoInvalidoException.class);
        verifyNoInteractions(productos, eventos);
    }

    @ParameterizedTest
    @ValueSource(doubles = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY})
    void cpNot01_descuentosNoFinitosNoSeGuardanNiPublican(double descuento) {
        assertThatThrownBy(() -> servicio().modificarProducto(VENDEDOR, PRODUCTO, datos(80.0, descuento, null), null))
                .isInstanceOf(ProductoInvalidoException.class);
        assertThatThrownBy(() -> servicio().modificarProducto(VENDEDOR, PRODUCTO, datos(80.0, null, descuento), null))
                .isInstanceOf(ProductoInvalidoException.class);
        verifyNoInteractions(productos, eventos);
    }

    @Test
    void cpNot03_conflictoDeEdicionConcurrenteNoPublicaUnSegundoCambio() {
        preparar(100, null, null);
        PersistenciaModificacionProducto persistencia = mock(PersistenciaModificacionProducto.class);
        when(persistencia.guardar(any(Producto.class), any(PrecioProducto.class), any()))
                .thenThrow(new ConflictoNegocioException("PRODUCTO_MODIFICADO", "Recarga el producto"));
        ServicioProductoImpl protegido = new ServicioProductoImpl(productos, categorias, null, null, eventos, persistencia);
        assertThatThrownBy(() -> protegido.modificarProducto(VENDEDOR, PRODUCTO, datos(80.0, null, null), null))
                .isInstanceOf(ConflictoNegocioException.class);
        verify(productos, never()).save(any());
        verifyNoInteractions(eventos);
    }
}
