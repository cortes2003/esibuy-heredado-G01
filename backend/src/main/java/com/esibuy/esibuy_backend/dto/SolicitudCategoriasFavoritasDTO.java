package com.esibuy.esibuy_backend.dto;

import java.util.List;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record SolicitudCategoriasFavoritasDTO(
        @NotNull List<@NotNull @Pattern(regexp = "^[0-9a-fA-F]{24}$") String> categoriasFavoritas) {
}
