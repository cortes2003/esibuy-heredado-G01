package com.esibuy.esibuy_backend.dto;

import java.util.List;

public record CategoriasFavoritasDTO(List<String> categoriasFavoritas) {

    public CategoriasFavoritasDTO {
        categoriasFavoritas = List.copyOf(categoriasFavoritas);
    }
}
