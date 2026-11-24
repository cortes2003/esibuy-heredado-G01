
package com.esibuy.esibuy_backend.servicio;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import com.esibuy.esibuy_backend.excepcion.CodigoError;

class ReglasCamposTest {

    private static final String CAMPO_DNI = "dni";

    @Test
    void dniConOchoNumerosYLetraEsValido() {
        ErroresValidacion errores = new ErroresValidacion();

        ReglasCampos.validarDni(
                CAMPO_DNI, "12345678Z", errores);

        assertFalse(errores.hayErrores());
    }

    @Test
    void dniConSoloLetrasEsInvalido() {
        comprobarDniInvalido("AAAAAAAAA");
    }

    @Test
    void dniSinLetraEsInvalido() {
        comprobarDniInvalido("123456789");
    }

    @Test
    void dniDemasiadoCortoEsInvalido() {
        comprobarDniInvalido("1234567Z");
    }

    @Test
    void dniDemasiadoLargoEsInvalido() {
        comprobarDniInvalido("123456789Z");
    }

    @Test
    void dniNuloEsObligatorio() {
        ErroresValidacion errores = new ErroresValidacion();

        ReglasCampos.validarDni(
                CAMPO_DNI, null, errores);

        assertTrue(errores.comoMapa()
                .get(CAMPO_DNI)
                .contains(CodigoError.OBLIGATORIO));
    }

    @Test
    void vendedorPuedeUtilizarCif() {
        ErroresValidacion errores = new ErroresValidacion();

        ReglasCampos.validarDniOCif(
                CAMPO_DNI, "B12345678", errores);

        assertFalse(errores.hayErrores());
    }

    @Test
    void vendedorNoPuedeUtilizarDniInvalido() {
        ErroresValidacion errores = new ErroresValidacion();

        ReglasCampos.validarDniOCif(
                CAMPO_DNI, "AAAAAAAAA", errores);

        assertTrue(errores.comoMapa()
                .get(CAMPO_DNI)
                .contains(CodigoError.FORMATO_INVALIDO));
    }

    @Test
    void dniOpcionalNuloNoProduceError() {
        ErroresValidacion errores = new ErroresValidacion();

        ReglasCampos.validarDniOpcional(
                CAMPO_DNI, null, errores);

        assertFalse(errores.hayErrores());
    }

    private void comprobarDniInvalido(String dni) {
        ErroresValidacion errores = new ErroresValidacion();

        ReglasCampos.validarDni(
                CAMPO_DNI, dni, errores);

        assertTrue(errores.comoMapa()
                .get(CAMPO_DNI)
                .contains(CodigoError.FORMATO_INVALIDO));
    }
}
