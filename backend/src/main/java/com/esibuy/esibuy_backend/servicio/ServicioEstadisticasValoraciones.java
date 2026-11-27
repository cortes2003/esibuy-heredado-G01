package com.esibuy.esibuy_backend.servicio;

import java.util.List;

import org.bson.types.ObjectId;
import org.springframework.stereotype.Service;

import com.esibuy.esibuy_backend.dto.RespuestaRankingValoracionesDTO;
import com.esibuy.esibuy_backend.dto.RespuestaRankingValoracionesDTO.ProductoValorado;
import com.esibuy.esibuy_backend.repositorio.RepositorioValoracion;
import com.esibuy.esibuy_backend.repositorio.RepositorioValoracion.ValoracionProducto;

@Service
public class ServicioEstadisticasValoraciones {

    private final RepositorioValoracion repositorio;

    public ServicioEstadisticasValoraciones(RepositorioValoracion repositorio) {
        this.repositorio = repositorio;
    }

    public RespuestaRankingValoracionesDTO consultar(String idVendedor) {
        var clasificacion = repositorio.clasificarPorVendedor(new ObjectId(idVendedor));
        if (clasificacion.totales().isEmpty()) {
            return new RespuestaRankingValoracionesDTO(List.of(), List.of(), null, 0, 0);
        }

        var totales = clasificacion.totales().getFirst();
        double mediaGlobal = (double) totales.sumaPuntos() / totales.totalValoraciones();
        return new RespuestaRankingValoracionesDTO(
                convertir(clasificacion.mejorValorados()),
                convertir(clasificacion.peorValorados()),
                mediaGlobal, totales.totalValoraciones(), totales.productosValorados());
    }

    private List<ProductoValorado> convertir(List<ValoracionProducto> productos) {
        return productos.stream()
                .map(producto -> new ProductoValorado(producto.idProducto(), producto.nombre(), producto.media(),
                        producto.numeroValoraciones()))
                .toList();
    }
}
