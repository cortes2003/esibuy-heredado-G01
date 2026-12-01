
package com.esibuy.esibuy_backend.dto;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class DniProtegidoTest {

    @Test
    void enmascaraElDniMostrandoSoloLosTresUltimosCaracteres() {
        String resultado = DniProtegido.enmascarar("12345678Z");

        assertEquals("******78Z", resultado);
    }

    @Test
    void noMuestraElDniCompleto() {
        String dni = "12345678Z";

        String resultado = DniProtegido.enmascarar(dni);

        assertNotEquals(dni, resultado);
        assertFalse(resultado.contains(dni));
    }

    @Test
    void conservaLosTresUltimosCaracteres() {
        String resultado = DniProtegido.enmascarar("87654321X");

        assertTrue(resultado.endsWith("21X"));
        assertEquals(9, resultado.length());
    }

    @Test
    void dniNuloDevuelveNull() {
        assertNull(DniProtegido.enmascarar(null));
    }

    @Test
    void dniVacioDevuelveCadenaVacia() {
        assertEquals("", DniProtegido.enmascarar(""));
    }

    @Test
    void dniEnBlancoNoProduceError() {
        assertEquals("   ", DniProtegido.enmascarar("   "));
    }
}
