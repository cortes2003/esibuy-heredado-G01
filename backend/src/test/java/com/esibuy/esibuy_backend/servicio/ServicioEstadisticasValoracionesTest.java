package com.esibuy.esibuy_backend.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;

import com.esibuy.esibuy_backend.dto.RespuestaRankingValoracionesDTO;
import com.esibuy.esibuy_backend.dto.RespuestaRankingValoracionesDTO.ProductoValorado;
import com.esibuy.esibuy_backend.repositorio.RepositorioValoracion;
import com.esibuy.esibuy_backend.repositorio.RepositorioValoracion.ClasificacionValoraciones;
import com.esibuy.esibuy_backend.repositorio.RepositorioValoracion.TotalesValoraciones;
import com.esibuy.esibuy_backend.repositorio.RepositorioValoracion.ValoracionProducto;

class ServicioEstadisticasValoracionesTest {

    private final RepositorioValoracion repositorio = mock(RepositorioValoracion.class);
    private final ServicioEstadisticasValoraciones servicio = new ServicioEstadisticasValoraciones(repositorio);
    private final ObjectId vendedor = new ObjectId();

    @Test
    void cpEst13MantieneElOrdenYCalculaLaMediaGlobalPonderadaSinRedondear() {
        var mejor = new ValoracionProducto("p1", "Mejor", 5.0, 1);
        var peor = new ValoracionProducto("p2", "Peor", 8.0 / 6, 6);
        when(repositorio.clasificarPorVendedor(vendedor)).thenReturn(new ClasificacionValoraciones(
                List.of(mejor, peor), List.of(peor, mejor), List.of(new TotalesValoraciones(13, 7, 2))));

        var dto = servicio.consultar(vendedor.toHexString());

        var filaMejor = new ProductoValorado("p1", "Mejor", 5.0, 1);
        var filaPeor = new ProductoValorado("p2", "Peor", 8.0 / 6, 6);
        assertThat(dto).isEqualTo(new RespuestaRankingValoracionesDTO(
                List.of(filaMejor, filaPeor), List.of(filaPeor, filaMejor), 13.0 / 7, 7, 2));
        verify(repositorio).clasificarPorVendedor(vendedor);
        verifyNoMoreInteractions(repositorio);
    }

    @Test
    void cpEst13DevuelveRankingsVaciosYMediaNulaSiNoHayValoraciones() {
        when(repositorio.clasificarPorVendedor(vendedor))
                .thenReturn(new ClasificacionValoraciones(List.of(), List.of(), List.of()));

        assertThat(servicio.consultar(vendedor.toHexString())).isEqualTo(
                new RespuestaRankingValoracionesDTO(List.of(), List.of(), null, 0, 0));
    }
}
