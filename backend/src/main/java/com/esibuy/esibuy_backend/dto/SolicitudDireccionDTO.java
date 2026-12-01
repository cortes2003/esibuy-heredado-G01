package com.esibuy.esibuy_backend.dto;

/**
 * Datos de una direccion. Se validan en el servicio (ValidadorDireccion, HU-15), que devuelve los errores por campo:
 * el codigo postal debe ser espanol (01000-52999), calle y ciudad no pueden ser solo numeros, y el numero solo admite
 * cifras. predeterminada solo se tiene en cuenta al crear; para cambiarla despues hay un endpoint propio.
 */
public record SolicitudDireccionDTO(
        String destinatario,
        String calle,
        String numero,
        String pisoPuerta,
        String codigoPostal,
        String ciudad,
        String provincia,
        boolean predeterminada) {
}
