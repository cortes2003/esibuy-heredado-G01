package com.esibuy.esibuy_backend.seguridad;

import java.time.Clock;
import java.time.Duration;

/*
 * Comprobacion de los parametros comunes de los gestores de codigos de un solo uso del tercer factor (HU-14).
 * Tests: GestorDesafioTercerFactorTest y GestorRegistroTercerFactorTest.
 */
final class ParametrosCodigo {

    private ParametrosCodigo() {
    }

    static void comprobar(Duration caducidad, int maxIntentos, Clock reloj) {
        if (caducidad == null || caducidad.isZero() || caducidad.isNegative()) {
            throw new IllegalArgumentException("La caducidad del codigo debe ser una duracion positiva");
        }
        if (maxIntentos < 1) {
            throw new IllegalArgumentException("El maximo de intentos debe ser al menos 1");
        }
        if (reloj == null) {
            throw new IllegalArgumentException("El reloj es obligatorio");
        }
    }
}
