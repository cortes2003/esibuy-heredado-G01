package com.esibuy.esibuy_backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import static com.fasterxml.jackson.annotation.JsonProperty.Access.WRITE_ONLY;

/**
 * Entrada transitoria: el numero se cifra antes de persistir y el CVV solo se valida, nunca se guarda.
 */
public record MetodoPagoAltaDTO(String titular, @JsonProperty(access = WRITE_ONLY) String numeroTarjeta,
                               String caducidad, @JsonProperty(access = WRITE_ONLY) String cvv,
                               com.esibuy.esibuy_backend.modelo.TipoMetodoPago tipo,
                               @JsonProperty(access = WRITE_ONLY) String correo,
                               @JsonProperty(access = WRITE_ONLY) String telefono) {
    public MetodoPagoAltaDTO(String titular, String numeroTarjeta, String caducidad, String cvv) {
        this(titular, numeroTarjeta, caducidad, cvv, null, null, null);
    }

    /** Nunca se escriben el numero ni el CVV en un log. */
    @Override
    public String toString() {
        return "MetodoPagoAltaDTO[datos=OCULTOS]";
    }
}