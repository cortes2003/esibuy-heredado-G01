package com.esibuy.esibuy_backend.servicio;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import com.esibuy.esibuy_backend.repositorio.RepositorioBusquedaCliente;
/** CP-RCM-01: privacidad sin limitar las busquedas al vocabulario ya existente. */
class NormalizadorBusquedaTest {
    @Test void cpRcm01_conservaFrasesModelosYTildesNormalizadas() {
        assertThat(NormalizadorBusqueda.normalizar("  LÁMPARA   salón  ")).isEqualTo("lampara salon");
        assertThat(NormalizadorBusqueda.normalizar("iPhone 16 Pro")).isEqualTo("iphone 16 pro");
        assertThat(NormalizadorBusqueda.normalizar("RTX-4090")).isEqualTo("rtx-4090");
        assertThat(NormalizadorBusqueda.normalizar("tienda nueva desconocida")).isNotEmpty();
        assertThat("Lámpara").containsPattern("(?i)" + NormalizadorBusqueda.patron("lampara"));
    }
    @ParameterizedTest @ValueSource(strings={"", "a", "persona@example.test", "+34 612 345 678", "12345678Z", "token=secreto", "https://ejemplo.test", "contrasena privada"})
    void cpRcm02_descartaEntradasSensiblesSinEscritura(String texto) {
        var repo = mock(RepositorioBusquedaCliente.class);
        new ServicioHistorialBusquedas(repo, Clock.systemUTC()).registrar("id", texto);
        verifyNoInteractions(repo);
    }
}
