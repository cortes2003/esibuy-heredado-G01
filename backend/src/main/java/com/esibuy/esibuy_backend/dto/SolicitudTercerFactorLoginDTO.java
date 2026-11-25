package com.esibuy.esibuy_backend.dto;

/*
 * Paso del codigo por correo del login (3FA). El toString() no incluye el codigo.
 */
public record SolicitudTercerFactorLoginDTO(String codigo) {

    @Override
    public String toString() {
        return "SolicitudTercerFactorLoginDTO[codigo=" + DatosSensibles.OCULTO + "]";
    }
}
