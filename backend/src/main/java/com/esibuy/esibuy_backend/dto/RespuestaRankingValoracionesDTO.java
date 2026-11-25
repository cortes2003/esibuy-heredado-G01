package com.esibuy.esibuy_backend.dto;

import java.util.List;

public record RespuestaRankingValoracionesDTO(
        List<ProductoValorado> mejorValorados,
        List<ProductoValorado> peorValorados,
        Double mediaGlobal,
        long totalValoraciones,
        long productosValorados) {

    public record ProductoValorado(String idProducto, String nombre, double media, long numeroValoraciones) {
    }
}
