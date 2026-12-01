package com.esibuy.esibuy_backend.modelo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AlertaBajadaPrecioTest {
    private static final String CLIENTE = "64b700000000000000000001";
    private static final String PRODUCTO = "64b700000000000000000002";

    @Test
    void cpNot03_conservaElCambioLosPreciosYElEstadoInicial() {
        String cambio = UUID.randomUUID().toString();
        Alerta alerta = Alerta.bajadaPrecio(CLIENTE, PRODUCTO, "Bajada de precio", Instant.EPOCH, cambio, 100, 80);
        assertThat(alerta.getIdCambioPrecio()).isEqualTo(cambio);
        assertThat(alerta.getTipo()).isEqualTo(TipoAlerta.BAJADA_PRECIO);
        assertThat(alerta.getPrecioAnterior()).isEqualTo(100);
        assertThat(alerta.getPrecioNuevo()).isEqualTo(80);
        assertThat(alerta.isLeida()).isFalse();
    }

    @ParameterizedTest
    @CsvSource({"100, 100", "80, 100", "100, -1", "NaN, 80", "Infinity, 80", "100, NaN"})
    void cpNot03_noAdmitePreciosQueNoRepresentenUnaBajada(double anterior, double nuevo) {
        assertThatThrownBy(() -> Alerta.bajadaPrecio(CLIENTE, PRODUCTO, "Bajada", Instant.EPOCH,
                UUID.randomUUID().toString(), anterior, nuevo)).isInstanceOf(IllegalArgumentException.class);
    }
}
