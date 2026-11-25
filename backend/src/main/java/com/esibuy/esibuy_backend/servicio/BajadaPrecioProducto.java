package com.esibuy.esibuy_backend.servicio;

public record BajadaPrecioProducto(
        String idProducto,
        String nombreProducto,
        double precioAnterior,
        double precioNuevo,
        double precioAnteriorPremium,
        double precioNuevoPremium,
        boolean visible,
        boolean soloPremium) {

    public boolean hayBajadaPara(boolean premium) {
        return premium ? precioNuevoPremium < precioAnteriorPremium : precioNuevo < precioAnterior;
    }
}
