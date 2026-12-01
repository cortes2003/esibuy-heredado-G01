package com.esibuy.esibuy_backend.servicio;

import java.util.List;

import org.springframework.stereotype.Service;

import com.esibuy.esibuy_backend.repositorio.RepositorioValoracion;
import com.esibuy.esibuy_backend.repositorio.RepositorioValoracion.ValoracionProducto;
import com.esibuy.esibuy_backend.repositorio.RepositorioValoracion.VendedorValorado;
import com.esibuy.esibuy_backend.repositorio.RepositorioVentasVendedor;
import com.esibuy.esibuy_backend.repositorio.RepositorioVentasVendedor.VentaGlobal;

@Service
public class ServicioEstadisticasAdmin {

    private final RepositorioVentasVendedor ventas;
    private final RepositorioValoracion valoraciones;

    public ServicioEstadisticasAdmin(RepositorioVentasVendedor ventas, RepositorioValoracion valoraciones) {
        this.ventas = ventas;
        this.valoraciones = valoraciones;
    }

    public Rankings consultar() {
        return new Rankings(ventas.clasificarGlobal(), valoraciones.clasificarProductosGlobal(),
                valoraciones.clasificarVendedoresGlobal());
    }

    public record Rankings(List<VentaGlobal> productosMasVendidos, List<ValoracionProducto> productosMejorValorados,
                           List<VendedorValorado> vendedoresMejorValorados) {
    }
}
