
package com.esibuy.esibuy_backend.servicio;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CifradorDniTest {

    private CifradorDni cifrador;

    private static final String DNI = "12345678Z";
    private static final String EMAIL = "prueba@esibuy.test";

    @BeforeEach
    void preparar() {
        // Clave ficticia de 32 bytes, exclusiva para pruebas.
        byte[] clave = new byte[32];

        for (int i = 0; i < clave.length; i++) {
            clave[i] = (byte) (i + 1);
        }

        String claveBase64 = Base64.getEncoder()
                .encodeToString(clave);

        cifrador = new CifradorDni(claveBase64);
    }

    @Test
    void cifraElDniSinGuardarTextoPlano() {
        String cifrado = cifrador.cifrar(DNI, EMAIL);

        assertNotEquals(DNI, cifrado);
        assertTrue(cifrado.startsWith("dni:"));
        assertFalse(cifrado.contains(DNI));
        assertTrue(cifrador.estaCifrado(cifrado));
    }

    @Test
    void puedeDescifrarElDniOriginal() {
        String cifrado = cifrador.cifrar(DNI, EMAIL);

        String descifrado = cifrador.descifrar(
                cifrado, EMAIL);

        assertEquals(DNI, descifrado);
    }

    @Test
    void noVuelveACifrarUnDniYaCifrado() {
        String primerCifrado = cifrador.cifrar(
                DNI, EMAIL);

        String segundoCifrado = cifrador.cifrar(
                primerCifrado, EMAIL);

        assertEquals(primerCifrado, segundoCifrado);
    }

    @Test
    void permiteDniNuloSinErrores() {
        assertNull(cifrador.cifrar(null, EMAIL));
        assertNull(cifrador.descifrar(null, EMAIL));
        assertFalse(cifrador.estaCifrado(null));
    }

    @Test
    void permiteDniVacioSinErrores() {
        assertEquals("", cifrador.cifrar("", EMAIL));
        assertEquals("", cifrador.descifrar("", EMAIL));
    }

    @Test
    void mantieneCompatibilidadConDniAntiguo() {
        assertEquals(DNI, cifrador.descifrar(DNI, EMAIL));
    }

    @Test
    void rechazaClaveNoConfigurada() {
        assertThrows(
                IllegalStateException.class,
                () -> new CifradorDni(""));
    }

    @Test
    void rechazaClaveBase64Invalida() {
        assertThrows(
                IllegalStateException.class,
                () -> new CifradorDni("clave-invalida"));
    }

    @Test
    void rechazaClaveConLongitudIncorrecta() {
        String claveCorta = Base64.getEncoder()
                .encodeToString(
                        "clave-corta".getBytes(
                                StandardCharsets.UTF_8));

        assertThrows(
                IllegalStateException.class,
                () -> new CifradorDni(claveCorta));
    }
}
