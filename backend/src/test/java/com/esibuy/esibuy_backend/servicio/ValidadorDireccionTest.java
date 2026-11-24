package com.esibuy.esibuy_backend.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.esibuy.esibuy_backend.dto.SolicitudDireccionDTO;
import com.esibuy.esibuy_backend.excepcion.CodigoError;
import com.esibuy.esibuy_backend.excepcion.DatosDireccionInvalidosException;

/**
 * HU-15 T15.1 (CP-DIR-01 a CP-DIR-08). Reglas de los campos de texto de una direccion: calle, ciudad, provincia y
 * destinatario. Calle y ciudad no pueden ser solo numeros ni solo simbolos; cada campo restringe caracteres y longitud.
 * Los errores salen por campo y con codigo, todos a la vez.
 */
class ValidadorDireccionTest {

    private static SolicitudDireccionDTO con(String destinatario, String calle, String ciudad, String provincia) {
        return new SolicitudDireccionDTO(destinatario, calle, "5", null, "13001", ciudad, provincia, false);
    }

    private static Map<String, Set<CodigoError>> errores(SolicitudDireccionDTO solicitud) {
        return org.assertj.core.api.Assertions.catchThrowableOfType(DatosDireccionInvalidosException.class,
                () -> ValidadorDireccion.validar(solicitud)).getErrores();
    }

    @Test
    void CP_DIR_01_direccion_valida_se_acepta() {
        assertThatCode(() -> ValidadorDireccion.validar(
                con("Ana López Ñíguez", "Calle Mayor", "Ciudad Real", "Ciudad Real"))).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Calle 2 de Mayo", "Avenida 9 de Octubre", "Paseo d'Aragó", "Calle San Juan, bajo",
            "Camino Real-Norte", "Plaza 1º de Mayo"})
    void CP_DIR_02_calle_con_letras_admite_numeros_y_signos_habituales(String calle) {
        assertThatCode(() -> ValidadorDireccion.validar(con("Ana", calle, "Madrid", "Madrid")))
                .doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {"223", "0", "12 34", "  223  "})
    void CP_DIR_03_calle_formada_solo_por_numeros_se_rechaza(String calle) {
        assertThat(errores(con("Ana", calle, "Madrid", "Madrid")))
                .containsOnlyKeys("calle").containsEntry("calle", Set.of(CodigoError.SIN_LETRAS));
    }

    @ParameterizedTest
    @ValueSource(strings = {"232333", "0", "28 001", "  232333 "})
    void CP_DIR_04_ciudad_formada_solo_por_numeros_se_rechaza(String ciudad) {
        assertThat(errores(con("Ana", "Calle Mayor", ciudad, "Madrid")))
                .containsOnlyKeys("ciudad").containsEntry("ciudad", Set.of(CodigoError.SIN_LETRAS));
    }

    @ParameterizedTest
    @ValueSource(strings = {"---", "...", "'", ",,,", "º"})
    void CP_DIR_05_texto_formado_solo_por_simbolos_se_rechaza(String valor) {
        assertThat(errores(con("Ana", valor, valor, valor)).keySet()).containsExactlyInAnyOrder("calle", "ciudad",
                "provincia");
        assertThat(errores(con("Ana", valor, "Madrid", "Madrid"))).containsEntry("calle", Set.of(CodigoError.SIN_LETRAS));
    }

    @ParameterizedTest
    @ValueSource(strings = {"<script>alert(1)</script>", "Calle {x}", "Calle $ne", "Calle\u0000Mayor", "Calle\nMayor",
            "Calle <b>", "Calle; DROP", "Calle \"x\"", "Calle @ casa"})
    void CP_DIR_06_caracteres_no_permitidos_se_rechazan_en_calle(String calle) {
        assertThat(errores(con("Ana", calle, "Madrid", "Madrid")))
                .containsOnlyKeys("calle").containsEntry("calle", Set.of(CodigoError.FORMATO_INVALIDO));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Madrid 2", "Mad<rid>", "M4drid", "Ma$drid", "Madrid;"})
    void CP_DIR_06b_ciudad_y_provincia_solo_admiten_letras_y_signos_de_nombre(String valor) {
        assertThat(errores(con("Ana", "Calle Mayor", valor, valor)).keySet())
                .containsExactlyInAnyOrder("ciudad", "provincia");
    }

    @Test
    void CP_DIR_07_destinatario_con_numeros_o_simbolos_se_rechaza() {
        assertThat(errores(con("Ana 2", "Calle Mayor", "Madrid", "Madrid"))).containsOnlyKeys("destinatario");
        assertThat(errores(con("<b>Ana</b>", "Calle Mayor", "Madrid", "Madrid"))).containsOnlyKeys("destinatario");
        assertThatCode(() -> ValidadorDireccion.validar(con("María-José O'Neil Jr.", "Calle Mayor", "Madrid", "Madrid")))
                .doesNotThrowAnyException();
    }

    @Test
    void CP_DIR_08_vacio_nulo_y_longitudes_excesivas_se_rechazan_por_campo() {
        assertThat(errores(con(null, null, null, null))).containsOnlyKeys("destinatario", "calle", "ciudad", "provincia")
                .allSatisfy((campo, codigos) -> assertThat(codigos).containsExactly(CodigoError.OBLIGATORIO));
        assertThat(errores(con("  ", " ", "", "   "))).containsOnlyKeys("destinatario", "calle", "ciudad", "provincia")
                .allSatisfy((campo, codigos) -> assertThat(codigos).containsExactly(CodigoError.OBLIGATORIO));
        assertThat(errores(con("A".repeat(101), "C".repeat(101), "M".repeat(81), "P".repeat(81))))
                .containsOnlyKeys("destinatario", "calle", "ciudad", "provincia")
                .allSatisfy((campo, codigos) -> assertThat(codigos).containsExactly(CodigoError.LONGITUD_EXCESIVA));
        assertThatCode(() -> ValidadorDireccion.validar(
                con("A".repeat(100), "C".repeat(100), "M".repeat(80), "P".repeat(80)))).doesNotThrowAnyException();
    }

    @Test
    void CP_DIR_08b_el_mensaje_de_la_excepcion_no_incluye_lo_enviado() {
        assertThatThrownBy(() -> ValidadorDireccion.validar(con("Ana", "<script>", "Madrid", "Madrid")))
                .isInstanceOf(DatosDireccionInvalidosException.class)
                .hasMessageNotContaining("script");
    }
}
