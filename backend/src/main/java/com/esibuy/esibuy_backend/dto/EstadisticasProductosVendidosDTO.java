package com.esibuy.esibuy_backend.dto;

import java.util.List;

public record EstadisticasProductosVendidosDTO(
        List<ProductoVendido> masVendidos,
        List<ProductoVendido> menosVendidos) {

    public record ProductoVendido(String idProducto, String nombre, long unidadesVendidas) {
    }
}
