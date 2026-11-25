package com.esibuy.esibuy_backend.controlador;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.esibuy.esibuy_backend.configuracion.ConfiguracionAplicacion;
import com.esibuy.esibuy_backend.configuracion.ConfiguracionLogin;
import com.esibuy.esibuy_backend.configuracion.FiltroCorrelacionId;
import com.esibuy.esibuy_backend.excepcion.CodigoError;
import com.esibuy.esibuy_backend.excepcion.DatosRegistroInvalidosException;
import com.esibuy.esibuy_backend.excepcion.DemasiadosIntentosDosFactoresException;
import com.esibuy.esibuy_backend.seguridad.ConfiguracionSeguridad;
import com.esibuy.esibuy_backend.servicio.ServicioRegistroTercerFactor;

/**
 * HU-14, T14.3: POST /api/auth/registro/3fa. Casos CP-3FA-77 a CP-3FA-82. 204 con un correo valido (exista o no una cuenta con
 * el: el controlador no lo mira), 400 si el correo no tiene formato, 429 si es pronto, CSRF obligatorio, correo en la URL
 * rechazado y campos desconocidos rechazados. Seguridad y ManejadorExcepciones reales; el servicio, mockeado.
 */
@WebMvcTest(ControladorRegistroTercerFactor.class)
@Import({ConfiguracionSeguridad.class, ConfiguracionAplicacion.class, ConfiguracionLogin.class})
class ControladorRegistroTercerFactorTest {

    private static final String RUTA = "/api/auth/registro/3fa";
    private static final String CUERPO = "{\"email\":\"ana@ejemplo.es\"}";

    @Autowired
    private WebApplicationContext contexto;
    @MockitoBean
    private ServicioRegistroTercerFactor servicio;

    private MockMvc mockMvc;

    @BeforeEach
    void prepararMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(contexto)
                .addFilters(new FiltroCorrelacionId())
                .apply(springSecurity())
                .build();
    }

    @Test
    void enviar_conUnCorreoValido_responde204SinCuerpo() throws Exception { // CP-3FA-77
        mockMvc.perform(post(RUTA).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isNoContent());

        verify(servicio).enviar(any(), eq("ana@ejemplo.es"), any());
    }

    @Test
    void enviar_conUnCorreoMalFormado_es400ConElCampo() throws Exception { // CP-3FA-78
        doThrow(new DatosRegistroInvalidosException(Map.of("email", Set.of(CodigoError.FORMATO_INVALIDO))))
                .when(servicio).enviar(any(), any(), any());

        mockMvc.perform(post(RUTA).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"x\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.email[0]").value("FORMATO_INVALIDO"));
    }

    @Test
    void enviar_antesDeTiempo_es429() throws Exception { // CP-3FA-79
        doThrow(new DemasiadosIntentosDosFactoresException()).when(servicio).enviar(any(), any(), any());

        mockMvc.perform(post(RUTA).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void enviar_sinTokenCsrf_es403() throws Exception { // CP-3FA-80
        mockMvc.perform(post(RUTA).contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isForbidden());

        verify(servicio, never()).enviar(any(), any(), any());
    }

    @Test
    void enviar_conElCorreoEnLaUrl_seRechazaAunqueElCuerpoSeaValido() throws Exception { // CP-3FA-81
        mockMvc.perform(post(RUTA).param("email", "ana@ejemplo.es").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isBadRequest());

        verify(servicio, never()).enviar(any(), any(), any());
    }

    @Test
    void enviar_conCamposDesconocidos_seRechaza() throws Exception { // CP-3FA-82
        mockMvc.perform(post(RUTA).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ana@ejemplo.es\",\"rol\":\"ADMIN\"}"))
                .andExpect(status().isBadRequest());

        verify(servicio, never()).enviar(any(), any(), any());
    }
}
