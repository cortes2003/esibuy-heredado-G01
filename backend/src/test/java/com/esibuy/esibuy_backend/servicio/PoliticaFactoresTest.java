package com.esibuy.esibuy_backend.servicio;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.esibuy.esibuy_backend.modelo.Rol;

/**
 * HU-14, T14.1: que factores exige cada rol. ADMIN y VENDEDOR tienen obligatorios el 2FA (TOTP) y el 3FA (codigo por
 * correo) y no pueden desactivarlos; CLIENTE y PREMIUM los tienen opcionales (decision del PO). Casos CP-SEG-19 a CP-SEG-22.
 */
class PoliticaFactoresTest {

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = {"ADMIN", "VENDEDOR"})
    void rolesConPrivilegios_exigenSegundoYTercerFactor(Rol rol) { // CP-SEG-19
        assertThat(PoliticaFactores.exigeSegundoFactor(rol)).isTrue();
        assertThat(PoliticaFactores.exigeTercerFactor(rol)).isTrue();
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = {"CLIENTE", "PREMIUM"})
    void clientes_tienenLosFactoresOpcionales(Rol rol) { // CP-SEG-20
        assertThat(PoliticaFactores.exigeSegundoFactor(rol)).isFalse();
        assertThat(PoliticaFactores.exigeTercerFactor(rol)).isFalse();
    }

    @ParameterizedTest
    @EnumSource(Rol.class)
    void unFactorSoloSePuedeDesactivarSiNoEsObligatorio(Rol rol) { // CP-SEG-21
        boolean obligatorio = rol == Rol.ADMIN || rol == Rol.VENDEDOR;
        assertThat(PoliticaFactores.puedeDesactivarFactores(rol)).isEqualTo(!obligatorio);
    }

    @Test
    void sinRol_fallaCerrado() { // CP-SEG-22
        // Un rol desconocido nunca debe quedar con menos factores de los debidos
        assertThat(PoliticaFactores.exigeSegundoFactor(null)).isTrue();
        assertThat(PoliticaFactores.exigeTercerFactor(null)).isTrue();
        assertThat(PoliticaFactores.puedeDesactivarFactores(null)).isFalse();
    }
}
