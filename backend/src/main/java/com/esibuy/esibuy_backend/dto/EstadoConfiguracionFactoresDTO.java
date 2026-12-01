package com.esibuy.esibuy_backend.dto;

/**
 * Que le falta configurar a quien tiene una configuracion forzada de factores en curso (HU-14): el 2FA (aplicacion autenticadora)
 * y/o el 3FA (codigo por correo). Cuando no falta ninguno, la persona puede pedir terminar. Sin ningun dato de la cuenta.
 */
public record EstadoConfiguracionFactoresDTO(boolean faltaDosFactores, boolean faltaTercerFactor) {
}
