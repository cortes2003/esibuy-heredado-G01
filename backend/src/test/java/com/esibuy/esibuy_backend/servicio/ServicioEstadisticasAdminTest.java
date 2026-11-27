package com.esibuy.esibuy_backend.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.esibuy.esibuy_backend.repositorio.RepositorioValoracion;
import com.esibuy.esibuy_backend.repositorio.RepositorioValoracion.ValoracionProducto;
import com.esibuy.esibuy_backend.repositorio.RepositorioVentasVendedor;
import com.esibuy.esibuy_backend.repositorio.RepositorioVentasVendedor.VentaGlobal;

class ServicioEstadisticasAdminTest {

    @Test
    void cpEst16ComponeLosRankingsGlobalesConUnBloqueVacio() {
        var ventas = mock(RepositorioVentasVendedor.class);
        var valoraciones = mock(RepositorioValoracion.class);
        var venta = new VentaGlobal("producto", "Producto", "Tienda", 12);
        var valoracion = new ValoracionProducto("otro", "Otro producto", 4.5, 2);
        when(ventas.clasificarGlobal()).thenReturn(List.of(venta));
        when(valoraciones.clasificarProductosGlobal()).thenReturn(List.of(valoracion));
        when(valoraciones.clasificarVendedoresGlobal()).thenReturn(List.of());

        var rankings = new ServicioEstadisticasAdmin(ventas, valoraciones).consultar();

        assertThat(rankings.productosMasVendidos()).containsExactly(venta);
        assertThat(rankings.productosMejorValorados()).containsExactly(valoracion);
        assertThat(rankings.vendedoresMejorValorados()).isEmpty();
    }

    @Test
    void cpEst19ConservaElOrdenEnEmpatesYDelegaCadaRankingUnaVez() {
        var ventas = mock(RepositorioVentasVendedor.class);
        var valoraciones = mock(RepositorioValoracion.class);
        var primera = new VentaGlobal("p1", "Teclado", "Tienda Z", 30);
        var segunda = new VentaGlobal("p2", "Monitor", "Tienda A", 30);
        when(ventas.clasificarGlobal()).thenReturn(List.of(primera, segunda));
        when(valoraciones.clasificarProductosGlobal()).thenReturn(List.of());
        when(valoraciones.clasificarVendedoresGlobal()).thenReturn(List.of());

        var rankings = new ServicioEstadisticasAdmin(ventas, valoraciones).consultar();

        assertThat(rankings.productosMasVendidos()).containsExactly(primera, segunda);
        verify(ventas).clasificarGlobal();
        verify(valoraciones).clasificarProductosGlobal();
        verify(valoraciones).clasificarVendedoresGlobal();
        verifyNoMoreInteractions(ventas, valoraciones);
    }
}
