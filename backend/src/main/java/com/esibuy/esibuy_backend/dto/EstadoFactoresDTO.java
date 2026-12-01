package com.esibuy.esibuy_backend.dto;

/**
 * Estado de los factores de autenticacion de la cuenta de la sesion (HU-14): si tiene activos el 2FA (aplicacion autenticadora) y
 * el 3FA (codigo por correo), si su rol los exige (ADMIN y VENDEDOR) y si puede desactivarlos (solo cuando ninguno es
 * obligatorio). La interfaz solo lo usa para decidir que botones muestra: el servidor vuelve a comprobar el rol en cada operacion.
 */
public record EstadoFactoresDTO(boolean dosFactoresActivo, boolean tercerFactorActivo, boolean dosFactoresObligatorio,
        boolean tercerFactorObligatorio, boolean puedeDesactivar) {
}
