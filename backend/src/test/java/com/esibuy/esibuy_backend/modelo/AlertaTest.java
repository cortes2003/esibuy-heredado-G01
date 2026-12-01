package com.esibuy.esibuy_backend.modelo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class AlertaTest {

    private static final String CLIENTE = "64b7f0c2a1b2c3d4e5f60001";
    private static final String PRODUCTO = "64b7f0c2a1b2c3d4e5f60718";
    private static final Instant FECHA = Instant.parse("2026-11-23T10:00:00Z");

    @ParameterizedTest
    @EnumSource(TipoAlerta.class)
    void cpNot01_unaAlertaNueva_conservaSusDatosYEmpiezaSinLeer(TipoAlerta tipo) {
        Alerta alerta = new Alerta(CLIENTE.toUpperCase(Locale.ROOT), PRODUCTO.toUpperCase(Locale.ROOT),
                tipo, "Hay novedades en este producto.", FECHA);

        assertThat(alerta.getId()).isNull();
        assertThat(alerta.getIdCliente()).isEqualTo(CLIENTE);
        assertThat(alerta.getIdProducto()).isEqualTo(PRODUCTO);
        assertThat(alerta.getTipo()).isEqualTo(tipo);
        assertThat(alerta.getMensaje()).isEqualTo("Hay novedades en este producto.");
        assertThat(alerta.getFecha()).isEqualTo(FECHA);
        assertThat(alerta.isLeida()).isFalse();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"invalido", "64b7f0c2a1b2c3d4e5f6000Z", " 64b7f0c2a1b2c3d4e5f60001"})
    void cpNot01_clienteInvalido_noPermiteCrearLaAlerta(String cliente) {
        assertThatThrownBy(() -> new Alerta(cliente, PRODUCTO, TipoAlerta.NUEVO_PRODUCTO, "Nuevo producto", FECHA))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"invalido", "64b7f0c2a1b2c3d4e5f6071Z", " 64b7f0c2a1b2c3d4e5f60718"})
    void cpNot01_productoInvalido_noPermiteCrearLaAlerta(String producto) {
        assertThatThrownBy(() -> new Alerta(CLIENTE, producto, TipoAlerta.DISPONIBILIDAD, "Producto disponible", FECHA))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\n\t"})
    void cpNot01_mensajeVacio_noPermiteCrearLaAlerta(String mensaje) {
        assertThatThrownBy(() -> new Alerta(CLIENTE, PRODUCTO, TipoAlerta.BAJADA_PRECIO, mensaje, FECHA))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void cpNot01_elLimiteDelMensaje_cuentaCaracteresUnicode() {
        String mensaje = "\uD83D\uDCE6".repeat(500);

        Alerta alerta = new Alerta(CLIENTE, PRODUCTO, TipoAlerta.NUEVO_PRODUCTO, mensaje, FECHA);

        assertThat(alerta.getMensaje()).isEqualTo(mensaje);
        assertThatThrownBy(() -> new Alerta(CLIENTE, PRODUCTO, TipoAlerta.NUEVO_PRODUCTO, mensaje + "x", FECHA))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void cpNot01_sinTipoOSinFecha_noPermiteCrearLaAlerta() {
        assertThatThrownBy(() -> new Alerta(CLIENTE, PRODUCTO, null, "Nuevo producto", FECHA))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Alerta(CLIENTE, PRODUCTO, TipoAlerta.NUEVO_PRODUCTO, "Nuevo producto", null))
                .isInstanceOf(NullPointerException.class);
    }
}
