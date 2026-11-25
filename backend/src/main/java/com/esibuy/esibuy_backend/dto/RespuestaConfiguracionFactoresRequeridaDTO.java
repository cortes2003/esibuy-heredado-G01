package com.esibuy.esibuy_backend.dto;

/**
 * Respuesta del primer paso del login cuando el rol de la cuenta exige factores (2FA/3FA) que aun no tiene configurados
 * (HU-14): la contrasena era correcta pero no hay sesion. No lleva ningun dato del usuario (ni id, ni correo, ni rol).
 */
public record RespuestaConfiguracionFactoresRequeridaDTO(boolean configuracionRequerida, String mensaje) {
}
