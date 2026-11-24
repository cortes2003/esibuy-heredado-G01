package com.esibuy.esibuy_backend.dto;

/** Entrada transitoria: no incluir los terminos en logs de Spring MVC. */
public record SolicitudBusquedaDTO(String terminos) {
    @Override
    public String toString() {
        return "SolicitudBusquedaDTO[terminos=OCULTOS]";
    }
}
