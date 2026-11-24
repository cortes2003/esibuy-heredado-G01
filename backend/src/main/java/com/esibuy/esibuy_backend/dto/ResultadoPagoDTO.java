package com.esibuy.esibuy_backend.dto;

/** Resultado del pago: el pedido creado (ya PAGADO) y la tarjeta con la que se pago ("•••• 4242"). */
public record ResultadoPagoDTO(PedidoDTO pedido, String ultimosDigitos, String idMetodoPago,
        com.esibuy.esibuy_backend.modelo.TipoMetodoPago tipo, String descripcion) {
    public ResultadoPagoDTO(PedidoDTO pedido, String ultimosDigitos) {
        this(pedido, ultimosDigitos, null, com.esibuy.esibuy_backend.modelo.TipoMetodoPago.TARJETA, "**** **** **** " + ultimosDigitos);
    }
}