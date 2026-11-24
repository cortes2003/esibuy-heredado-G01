package com.esibuy.esibuy_backend.dto;

import java.time.Instant;

// perfil ya Premium y justificante ("•••• 4242")
public record RespuestaPremiumDTO(PerfilDTO perfil, double importe, String ultimosDigitos, Instant fecha, String idMetodoPago,
        com.esibuy.esibuy_backend.modelo.TipoMetodoPago tipo, String descripcion) {
    public RespuestaPremiumDTO(PerfilDTO perfil, double importe, String ultimosDigitos, Instant fecha) {
        this(perfil, importe, ultimosDigitos, fecha, null,
                com.esibuy.esibuy_backend.modelo.TipoMetodoPago.TARJETA, "**** **** **** " + ultimosDigitos);
    }
}
