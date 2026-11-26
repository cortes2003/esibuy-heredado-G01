package com.esibuy.esibuy_backend.dto;

import java.util.List;

import com.esibuy.esibuy_backend.dto.RespuestaRankingValoracionesDTO.ProductoValorado;
import com.esibuy.esibuy_backend.servicio.ServicioEstadisticasAdmin.Rankings;

public record EstadisticasAdminDTO(Ventas ventas, Valoraciones valoraciones, Vendedores vendedores) {

    public static EstadisticasAdminDTO desde(Rankings rankings) {
        return new EstadisticasAdminDTO(
                new Ventas(rankings.productosMasVendidos().stream()
                        .map(fila -> new ProductoVendido(fila.idProducto(), fila.nombre(), fila.nombreVendedor(),
                                fila.unidadesVendidas()))
                        .toList()),
                new Valoraciones(rankings.productosMejorValorados().stream()
                        .map(fila -> new ProductoValorado(fila.idProducto(), fila.nombre(), fila.media(),
                                fila.numeroValoraciones()))
                        .toList()),
                new Vendedores(rankings.vendedoresMejorValorados().stream()
                        .map(fila -> new VendedorValorado(fila.idVendedor(), fila.nombre(), fila.media()))
                        .toList()));
    }

    public record Ventas(List<ProductoVendido> productosMasVendidos) {
    }

    public record Valoraciones(List<ProductoValorado> productosMejorValorados) {
    }

    public record Vendedores(List<VendedorValorado> vendedoresMejorValorados) {
    }

    public record ProductoVendido(String idProducto, String nombre, String nombreVendedor, long unidadesVendidas) {
    }

    public record VendedorValorado(String idVendedor, String nombre, double media) {
    }
}
