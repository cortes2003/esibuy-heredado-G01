package com.esibuy.esibuy_backend.servicio;

import com.esibuy.esibuy_backend.excepcion.CodigoError;
import com.esibuy.esibuy_backend.excepcion.ServicioNoDisponibleException;

/*
 * Validaciones comunes a todas las altas de cuenta: el registro (ServicioRegistro) y el alta de administradores
 * (ServicioGestionUsuarios). Anade los errores por campo a los ya acumulados.
 * Tests: los de ambos servicios.
 */
final class ValidacionAlta {

    private static final String CAMPO_EMAIL = "email";
    private static final String CAMPO_CONTRASENA = "contrasena";
    private static final String CAMPO_REPETIR_CONTRASENA = "repetirContrasena";

    private ValidacionAlta() {
    }

    static void validarContrasena(ValidadorContrasena validador, DatosPersonalesContrasena datosPersonales,
            String contrasena, String repetirContrasena, ErroresValidacion errores) {
        errores.anadirTodos(CAMPO_CONTRASENA, validador.validar(contrasena, datosPersonales));
        // Comparacion exacta (tras NFC): una diferencia solo de mayusculas tambien cuenta (CP-PWD-14)
        if (contrasena != null && !contrasena.equals(repetirContrasena)) {
            errores.anadir(CAMPO_REPETIR_CONTRASENA, CodigoError.CONTRASENAS_NO_COINCIDEN);
        }
    }

    /** Si el servicio de dominios falla, se aborta el alta con un error controlado (CP-REG-25). */
    static void comprobarDominioEmail(ValidadorDominioEmail validador, String email, ErroresValidacion errores) {
        boolean dominioValido;
        try {
            dominioValido = validador.tieneDominioValido(email);
        } catch (RuntimeException e) {
            throw new ServicioNoDisponibleException(e);
        }
        if (!dominioValido) {
            errores.anadir(CAMPO_EMAIL, CodigoError.DOMINIO_EMAIL_INEXISTENTE);
        }
    }
}
