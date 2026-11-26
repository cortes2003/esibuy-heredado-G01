package com.esibuy.esibuy_backend.servicio;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record BajadaPrecioProducto(
        String idCambioPrecio,
        Instant fecha,
        String idProducto,
        String nombreProducto,
        double precioAnterior,
        double precioNuevo,
        double precioAnteriorPremium,
        double precioNuevoPremium,
        boolean visible,
        boolean soloPremium) {

    public BajadaPrecioProducto {
        UUID.fromString(Objects.requireNonNull(idCambioPrecio, "idCambioPrecio"));
        Objects.requireNonNull(fecha, "fecha");
    }

    public BajadaPrecioProducto(String idProducto, String nombreProducto, double precioAnterior, double precioNuevo,
                               double precioAnteriorPremium, double precioNuevoPremium,
                               boolean visible, boolean soloPremium) {
        this(UUID.randomUUID().toString(), Instant.now(), idProducto, nombreProducto, precioAnterior, precioNuevo,
                precioAnteriorPremium, precioNuevoPremium, visible, soloPremium);
    }

    public boolean hayBajadaPara(boolean premium) {
        return premium ? precioNuevoPremium < precioAnteriorPremium : precioNuevo < precioAnterior;
    }
}
