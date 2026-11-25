package com.esibuy.esibuy_backend.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

/** HU-14, T14.2/T14.8: el codigo de seis cifras del tercer factor y su hash. Casos CP-3FA-01 a CP-3FA-08. */
class GeneradorCodigoTercerFactorTest {

    private static final String PEPPER = "pepper-de-prueba";

    private final GeneradorCodigoTercerFactor generador = new GeneradorCodigoTercerFactor(PEPPER);

    @Test
    void nuevoCodigo_sonSeisCifras() { // CP-3FA-01
        for (int i = 0; i < 500; i++) {
            assertThat(generador.nuevoCodigo()).matches("\\d{6}");
        }
    }

    @Test
    void nuevoCodigo_noSeRepiteSiempreElMismo() { // CP-3FA-02
        Set<String> distintos = new HashSet<>();
        for (int i = 0; i < 50; i++) {
            distintos.add(generador.nuevoCodigo());
        }
        assertThat(distintos.size()).isGreaterThan(40);
    }

    @Test
    void hash_noContieneElCodigoYEsDeterminista() { // CP-3FA-03
        String hash = generador.hash("012345");
        assertThat(hash).matches("[0-9a-f]{64}").doesNotContain("012345").isEqualTo(generador.hash("012345"));
        assertThat(generador.hash("012346")).isNotEqualTo(hash);
    }

    @Test
    void hash_dependeDelPepper() { // CP-3FA-04
        assertThat(new GeneradorCodigoTercerFactor("otro-pepper").hash("012345")).isNotEqualTo(generador.hash("012345"));
    }

    @Test
    void coincide_aceptaElCodigoCorrectoConEspacios() { // CP-3FA-05
        String hash = generador.hash("004217");
        assertThat(generador.coincide(hash, "004217")).isTrue();
        assertThat(generador.coincide(hash, " 004 217 ")).isTrue();
    }

    @Test
    void coincide_rechazaOtroCodigoYFormatosInvalidosSinLanzar() { // CP-3FA-06
        String hash = generador.hash("004217");
        assertThat(generador.coincide(hash, "004218")).isFalse();
        assertThat(generador.coincide(hash, "4217")).isFalse();
        assertThat(generador.coincide(hash, "00421a")).isFalse();
        assertThat(generador.coincide(hash, "0042170")).isFalse();
        assertThat(generador.coincide(hash, null)).isFalse();
        assertThat(generador.coincide(null, "004217")).isFalse();
    }

    @Test
    void hash_conUnFormatoInvalido_lanza() { // CP-3FA-07
        assertThrows(IllegalArgumentException.class, () -> generador.hash("12"));
        assertThrows(IllegalArgumentException.class, () -> generador.hash(null));
    }

    @Test
    void sinPepper_noSeConstruye() { // CP-3FA-08
        assertThrows(IllegalStateException.class, () -> new GeneradorCodigoTercerFactor(""));
        assertThrows(IllegalStateException.class, () -> new GeneradorCodigoTercerFactor(null));
    }
}
