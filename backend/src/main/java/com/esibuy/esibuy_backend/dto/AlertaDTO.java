package com.esibuy.esibuy_backend.dto;

import java.time.Instant;
import com.esibuy.esibuy_backend.modelo.Alerta;
import com.esibuy.esibuy_backend.modelo.TipoAlerta;

public record AlertaDTO(String id, String idProducto, TipoAlerta tipo, String mensaje, Instant fecha, boolean leida,
                        Double precioAnterior, Double precioNuevo) {
    public static AlertaDTO desde(Alerta alerta) {
        return new AlertaDTO(alerta.getId(), alerta.getIdProducto(), alerta.getTipo(),
                alerta.getMensaje(), alerta.getFecha(), alerta.isLeida(), alerta.getPrecioAnterior(),
                alerta.getPrecioNuevo());
    }
}
