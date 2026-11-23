package com.esibuy.esibuy_backend.seguridad;

import static org.assertj.core.api.Assertions.*;
import java.security.SecureRandom;
import java.util.Base64;
import org.junit.jupiter.api.Test;

/** HU-18: CP-TAR-01 a 04, cifrado autenticado con clave independiente. */
class CifradorTarjetasTest {
    public static String claveDePrueba() {
        byte[] clave = new byte[32];
        new SecureRandom().nextBytes(clave);
        return Base64.getEncoder().encodeToString(clave);
    }

    @Test void cpTar01_cifraDescifraConNonceAleatorio() {
        var cifrador = new CifradorTarjetas(claveDePrueba());
        String numero = "4242424242424242";
        String primero = cifrador.cifrar(numero, "tarjeta-1");
        String segundo = cifrador.cifrar(numero, "tarjeta-1");
        assertThat(primero).isNotEqualTo(segundo).doesNotContain(numero);
        assertThat(cifrador.descifrar(primero, "tarjeta-1")).isEqualTo(numero);
    }

    @Test void cpTar02_rechazaManipulacionOtraClaveYOtraTarjeta() {
        var cifrador = new CifradorTarjetas(claveDePrueba());
        String cifrado = cifrador.cifrar("4242424242424242", "tarjeta-1");
        assertThatThrownBy(() -> cifrador.descifrar(cifrado, "tarjeta-2")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new CifradorTarjetas(claveDePrueba()).descifrar(cifrado, "tarjeta-1"))
                .isInstanceOf(IllegalStateException.class);
        String[] partes = cifrado.split(":");
        byte[] datos = Base64.getDecoder().decode(partes[2]);
        datos[0] ^= 1;
        assertThatThrownBy(() -> cifrador.descifrar(partes[0] + ":" + partes[1] + ":"
                + Base64.getEncoder().encodeToString(datos), "tarjeta-1")).isInstanceOf(IllegalStateException.class);
    }

    @Test void cpTar03_sinClaveNoPermiteAltasYNoInventaClaves() {
        assertThatThrownBy(() -> new CifradorTarjetas("").cifrar("4242424242424242", "id"))
                .isInstanceOf(IllegalStateException.class).hasMessageNotContaining("4242424242424242");
        assertThatThrownBy(() -> new CifradorTarjetas("invalida")).isInstanceOf(IllegalStateException.class);
    }
}
