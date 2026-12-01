package com.esibuy.esibuy_backend.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import javax.naming.directory.BasicAttribute;
import javax.naming.directory.BasicAttributes;
import javax.naming.directory.InitialDirContext;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedConstruction;

/**
 * La consulta DNS real (JNDI) con el contexto de directorio simulado, sin red, y casos limite del null MX.
 * Complementa a ValidadorDominioEmailMxTest.
 */
class ValidadorDominioEmailMxJndiTest {

    @Test
    void conJndi_leeLosRegistrosMxYCierraElContexto() throws Exception {
        BasicAttributes atributos = new BasicAttributes();
        atributos.put(new BasicAttribute("MX", "10 mail.ejemplo.es."));

        try (MockedConstruction<InitialDirContext> contextos = mockConstruction(InitialDirContext.class,
                (contexto, datos) -> when(contexto.getAttributes(eq("ejemplo.es"), any(String[].class)))
                        .thenReturn(atributos))) {

            assertThat(new ValidadorDominioEmailMx().tieneDominioValido("ana@ejemplo.es")).isTrue();
            assertThat(contextos.constructed()).hasSize(1);
            verify(contextos.constructed().get(0)).close();
        }
    }

    @Test
    void conJndi_sinNingunRegistro_noEsValidoTrasConsultarMxAYAaaa() throws Exception {
        try (MockedConstruction<InitialDirContext> contextos = mockConstruction(InitialDirContext.class,
                (contexto, datos) -> when(contexto.getAttributes(eq("vacio.es"), any(String[].class)))
                        .thenReturn(new BasicAttributes()))) {

            assertThat(new ValidadorDominioEmailMx().tieneDominioValido("ana@vacio.es")).isFalse();
            assertThat(contextos.constructed()).hasSize(3);
        }
    }

    @ParameterizedTest(name = "MX \"{0}\"")
    @ValueSource(strings = {"0 mail.ejemplo.es.", "mail.ejemplo.es."})
    void unSoloMxQueNoEsNullMx_esValido(String registro) {
        ValidadorDominioEmailMx validador = new ValidadorDominioEmailMx((dominio, tipo) -> List.of(registro));

        assertThat(validador.tieneDominioValido("ana@ejemplo.es")).isTrue();
    }

    @Test
    void variosRegistrosMx_sonValidosAunqueUnoSeaNullMx() {
        ValidadorDominioEmailMx validador =
                new ValidadorDominioEmailMx((dominio, tipo) -> List.of("0 .", "10 mail.ejemplo.es."));

        assertThat(validador.tieneDominioValido("ana@ejemplo.es")).isTrue();
    }

    @Test
    void sinMxNiDireccionAPeroConAaaa_esValido() {
        ValidadorDominioEmailMx validador = new ValidadorDominioEmailMx(
                (dominio, tipo) -> "AAAA".equals(tipo) ? List.of("2001:db8::1") : List.of());

        assertThat(validador.tieneDominioValido("ana@ejemplo.es")).isTrue();
    }

    @Test
    void dominioConCaracteresNoPermitidos_noEsValido() {
        ValidadorDominioEmailMx validador = new ValidadorDominioEmailMx((dominio, tipo) -> List.of("10 x."));

        assertThat(validador.tieneDominioValido("ana@dominio_malo.es")).isFalse();
    }
}
