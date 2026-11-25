package com.esibuy.esibuy_backend.dto;

/**
 * Respuesta del login cuando solo falta el tercer factor: contrasena (y codigo TOTP, si la cuenta lo tiene) correctos, y se
 * ha mandado un codigo al correo de la cuenta. Todavia no hay sesion. No lleva ningun dato del usuario, ni siquiera el correo.
 */
public record RespuestaTercerFactorRequeridoDTO(boolean requiereTercerFactor, String mensaje) {
}
