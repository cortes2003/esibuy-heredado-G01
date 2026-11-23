package com.esibuy.esibuy_backend.dto;

/** HU-18: proyeccion segura, sin numero completo ni material criptografico. */
public record MetodoPagoDTO(String id, String titular, String ultimosDigitos, String caducidad,
                            boolean pendienteRegistro) {
    public MetodoPagoDTO(String id, String titular, String ultimosDigitos, String caducidad) {
        this(id, titular, ultimosDigitos, caducidad, false);
    }
}
