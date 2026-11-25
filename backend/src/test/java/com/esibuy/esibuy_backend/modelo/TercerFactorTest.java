package com.esibuy.esibuy_backend.modelo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/** HU-14, T14.2: el estado del tercer factor en la cuenta. Casos CP-3FA-37 a CP-3FA-39. */
class TercerFactorTest {

    private static final Instant ACTIVADO = Instant.parse("2026-11-25T10:00:00Z");

    private static Usuario usuario() {
        return new Usuario("ana@ejemplo.es", "hash", Rol.CLIENTE, PerfilUsuario.builder().nombre("Ana").build());
    }

    @Test
    void unaCuentaNueva_noTieneTercerFactor() { // CP-3FA-37
        assertThat(usuario().getTercerFactor()).isNull();
        assertThat(usuario().tieneTercerFactorActivo()).isFalse();
    }

    @Test
    void activo_guardaCuandoSeActivoYNoLlevaSecretos() { // CP-3FA-38
        TercerFactor tercerFactor = TercerFactor.activo(ACTIVADO);
        Usuario usuario = usuario();
        ReflectionTestUtils.setField(usuario, "tercerFactor", tercerFactor);

        assertThat(usuario.tieneTercerFactorActivo()).isTrue();
        assertThat(tercerFactor.getActivadoEn()).isEqualTo(ACTIVADO);
        // Solo dos propiedades: no hay ningun campo para un secreto o un codigo permanente
        assertThat(TercerFactor.class.getDeclaredFields()).extracting(f -> f.getName())
                .containsExactlyInAnyOrder("activo", "activadoEn");
    }

    @Test
    void activo_exigeLaFechaDeActivacion() { // CP-3FA-39
        assertThrows(NullPointerException.class, () -> TercerFactor.activo(null));
    }
}
