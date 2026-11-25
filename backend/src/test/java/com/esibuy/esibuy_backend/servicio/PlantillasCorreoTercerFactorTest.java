package com.esibuy.esibuy_backend.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import com.esibuy.esibuy_backend.util.PropiedadesCorreoPrueba;

/** HU-14, T14.2: correo con el codigo del tercer factor. Casos CP-3FA-51 a CP-3FA-54. */
class PlantillasCorreoTercerFactorTest {

    private static final String DESTINATARIO = "ana@ejemplo.es";

    private final PlantillasCorreo plantillas = new PlantillasCorreo(PropiedadesCorreoPrueba.remoto().construir());

    @Test
    void codigoTercerFactor_llevaElCodigoLaValidezYNingunEnlace() { // CP-3FA-51
        MensajeCorreo correo = plantillas.codigoTercerFactor(DESTINATARIO, "048213", Duration.ofMinutes(10));

        assertThat(correo.destinatario()).isEqualTo(DESTINATARIO);
        assertThat(correo.cuerpo()).contains("048213").contains("10 minutos").doesNotContain("http", "<", ">");
        assertThat(correo.asunto()).isNotBlank().doesNotContain("048213", "\n", "\r");
    }

    @Test
    void codigoTercerFactor_advierteDeNoCompartirloYDeCambiarLaContrasena() { // CP-3FA-52
        MensajeCorreo correo = plantillas.codigoTercerFactor(DESTINATARIO, "048213", Duration.ofMinutes(10));

        assertThat(correo.cuerpo()).contains("No lo compartas").contains("cámbiala");
    }

    @Test
    void codigoTercerFactor_rechazaUnCodigoQueNoSeaDeSeisCifras() { // CP-3FA-53
        for (String malo : new String[] {null, "", "12345", "1234567", "12345a", "123 45"}) {
            assertThrows(IllegalArgumentException.class,
                    () -> plantillas.codigoTercerFactor(DESTINATARIO, malo, Duration.ofMinutes(10)));
        }
    }

    @Test
    void codigoTercerFactor_rechazaUnaValidezNoPositiva() { // CP-3FA-54
        assertThrows(IllegalArgumentException.class,
                () -> plantillas.codigoTercerFactor(DESTINATARIO, "048213", Duration.ZERO));
        assertThrows(IllegalArgumentException.class,
                () -> plantillas.codigoTercerFactor(DESTINATARIO, "048213", null));
    }
}
