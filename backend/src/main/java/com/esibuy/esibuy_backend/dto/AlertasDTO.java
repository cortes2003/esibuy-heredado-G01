package com.esibuy.esibuy_backend.dto;

import java.util.List;

public record AlertasDTO(List<AlertaDTO> alertas, long noLeidas) {
    public AlertasDTO {
        alertas = List.copyOf(alertas);
    }
}
