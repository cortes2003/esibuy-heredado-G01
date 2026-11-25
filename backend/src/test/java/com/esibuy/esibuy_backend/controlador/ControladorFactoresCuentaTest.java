package com.esibuy.esibuy_backend.controlador;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.esibuy.esibuy_backend.configuracion.ConfiguracionAplicacion;
import com.esibuy.esibuy_backend.configuracion.ConfiguracionLogin;
import com.esibuy.esibuy_backend.configuracion.FiltroCorrelacionId;
import com.esibuy.esibuy_backend.dto.EstadoFactoresDTO;
import com.esibuy.esibuy_backend.excepcion.DemasiadosIntentosDosFactoresException;
import com.esibuy.esibuy_backend.excepcion.OperacionNoPermitidaException;
import com.esibuy.esibuy_backend.excepcion.SegundoFactorNoVigenteException;
import com.esibuy.esibuy_backend.seguridad.ConfiguracionSeguridad;
import com.esibuy.esibuy_backend.servicio.ServicioDosFactores;
import com.esibuy.esibuy_backend.servicio.ServicioFactoresCuenta;

/**
 * HU-14, T14.5: las respuestas HTTP de los factores de la cuenta desde el perfil. Casos CP-3FA-166 a CP-3FA-178. Seguridad,
 * CSRF y ManejadorExcepciones reales; los servicios, mockeados. Exigen sesion (401 sin ella) y token CSRF (403); la cuenta es la de
 * la sesion (el principal); un codigo o una contrasena en la URL se rechazan; un rol que no puede desactivar recibe 409; y no
 * hay ningun parametro que permita tocar la cuenta de otro.
 */
@WebMvcTest({ControladorFactoresCuenta.class, ControladorDosFactores.class})
@Import({ConfiguracionSeguridad.class, ConfiguracionAplicacion.class, ConfiguracionLogin.class})
class ControladorFactoresCuentaTest {

    private static final String ID = "665f1c2e9b1e8a3d4c5b6a79";

    @Autowired
    private WebApplicationContext contexto;
    @MockitoBean
    private ServicioFactoresCuenta servicio;
    @MockitoBean
    private ServicioDosFactores servicioDosFactores;

    private MockMvc mockMvc;

    @BeforeEach
    void prepararMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(contexto)
                .addFilters(new FiltroCorrelacionId())
                .apply(springSecurity())
                .build();
    }

    private static RequestPostProcessor sesionDe(String rol) {
        return user(ID).roles(rol);
    }

    @Test
    void estado_sinSesion_es401() throws Exception { // CP-3FA-166
        mockMvc.perform(get("/api/factores")).andExpect(status().isUnauthorized());
    }

    @Test
    void estado_conSesion_devuelveElEstadoDeLaCuentaDeLaSesion() throws Exception { // CP-3FA-167
        when(servicio.estado(ID)).thenReturn(new EstadoFactoresDTO(true, false, false, false, true));

        mockMvc.perform(get("/api/factores").with(sesionDe("CLIENTE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dosFactoresActivo").value(true))
                .andExpect(jsonPath("$.tercerFactorActivo").value(false))
                .andExpect(jsonPath("$.puedeDesactivar").value(true));
    }

    @Test
    void solicitarCodigo_con204_yLaContrasenaSoloViajaEnElCuerpo() throws Exception { // CP-3FA-168
        mockMvc.perform(post("/api/3fa/codigo").with(sesionDe("CLIENTE")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"contrasena\":\"Tren-Azul-Lluvia-77\"}"))
                .andExpect(status().isNoContent());

        verify(servicio).solicitarCodigo(any(), eq(ID), eq("Tren-Azul-Lluvia-77"), any());
    }

    @Test
    void lasOperaciones_sinTokenCsrf_son403() throws Exception { // CP-3FA-169
        for (String ruta : new String[] {"/api/3fa/codigo", "/api/3fa/activar", "/api/3fa/desactivar", "/api/3fa/reenviar",
                "/api/2fa/desactivar"}) {
            mockMvc.perform(post(ruta).with(sesionDe("CLIENTE")).contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isForbidden());
        }
        verify(servicio, never()).activar(any(), any(), any(), any());
    }

    @Test
    void lasOperaciones_sinSesion_son401() throws Exception { // CP-3FA-170
        for (String ruta : new String[] {"/api/3fa/codigo", "/api/3fa/activar", "/api/3fa/desactivar", "/api/3fa/reenviar",
                "/api/2fa/desactivar"}) {
            mockMvc.perform(post(ruta).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Test
    void datosEnLaUrl_seRechazanAunqueElCuerpoSeaValido() throws Exception { // CP-3FA-171
        mockMvc.perform(post("/api/3fa/codigo").param("contrasena", "x").with(sesionDe("CLIENTE")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"contrasena\":\"Tren-Azul-Lluvia-77\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/3fa/activar").param("codigo", "123456").with(sesionDe("CLIENTE")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"codigo\":\"123456\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/2fa/desactivar").param("codigo", "123456").with(sesionDe("CLIENTE")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contrasena\":\"Tren-Azul-Lluvia-77\",\"codigo\":\"123456\"}"))
                .andExpect(status().isBadRequest());

        verify(servicio, never()).solicitarCodigo(any(), any(), any(), any());
        verify(servicio, never()).activar(any(), any(), any(), any());
    }

    @Test
    void camposDesconocidos_seRechazan_sinPoderIndicarOtraCuenta() throws Exception { // CP-3FA-172
        mockMvc.perform(post("/api/3fa/activar").with(sesionDe("CLIENTE")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"codigo\":\"123456\",\"idUsuario\":\"otro\"}"))
                .andExpect(status().isBadRequest());

        verify(servicio, never()).activar(any(), any(), any(), any());
    }

    @Test
    void activar_conElCodigoDeLaSesion_responde204() throws Exception { // CP-3FA-173
        mockMvc.perform(post("/api/3fa/activar").with(sesionDe("CLIENTE")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"codigo\":\"123456\"}"))
                .andExpect(status().isNoContent());

        verify(servicio).activar(any(), eq(ID), eq("123456"), any());
    }

    @Test
    void desactivar_enUnRolObligatorio_es409() throws Exception { // CP-3FA-174
        doThrow(new OperacionNoPermitidaException()).when(servicio).desactivar(any(), eq(ID), any(), any());
        doThrow(new OperacionNoPermitidaException()).when(servicio).solicitarCodigo(any(), eq(ID), any(), any());

        mockMvc.perform(post("/api/3fa/desactivar").with(sesionDe("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"codigo\":\"123456\"}"))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/3fa/codigo").with(sesionDe("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"contrasena\":\"Tren-Azul-Lluvia-77\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void sinDesafioVigente_es401YReenviarDemasiadoPronto_es429() throws Exception { // CP-3FA-175
        doThrow(new SegundoFactorNoVigenteException()).when(servicio).activar(any(), any(), any(), any());
        doThrow(new DemasiadosIntentosDosFactoresException()).when(servicio).reenviarCodigo(any(), any());

        mockMvc.perform(post("/api/3fa/activar").with(sesionDe("CLIENTE")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"codigo\":\"123456\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/3fa/reenviar").with(sesionDe("CLIENTE")).with(csrf()))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void desactivarElDosFactores_responde204_yEnUnRolObligatorioEs409() throws Exception { // CP-3FA-176
        mockMvc.perform(post("/api/2fa/desactivar").with(sesionDe("CLIENTE")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contrasena\":\"Tren-Azul-Lluvia-77\",\"codigo\":\"123456\"}"))
                .andExpect(status().isNoContent());
        verify(servicioDosFactores).desactivar(eq(ID), eq("Tren-Azul-Lluvia-77"), eq("123456"), any());

        doThrow(new OperacionNoPermitidaException()).when(servicioDosFactores).desactivar(any(), any(), any(), any());
        mockMvc.perform(post("/api/2fa/desactivar").with(sesionDe("VENDEDOR")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contrasena\":\"Tren-Azul-Lluvia-77\",\"codigo\":\"123456\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void ningunaRespuesta_repiteLaContrasenaNiElCodigo() throws Exception { // CP-3FA-177
        String cuerpo = mockMvc.perform(post("/api/3fa/activar").with(sesionDe("CLIENTE")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"codigo\":\"123456\"}"))
                .andReturn().getResponse().getContentAsString();

        org.assertj.core.api.Assertions.assertThat(cuerpo).doesNotContain("123456");
    }

    @Test
    void elTextoDeLasSolicitudes_noMuestraLaContrasenaNiElCodigo() { // CP-3FA-178
        org.assertj.core.api.Assertions
                .assertThat(new com.esibuy.esibuy_backend.dto.SolicitudConfirmacionDosFactoresDTO("123456").toString())
                .doesNotContain("123456");
        org.assertj.core.api.Assertions
                .assertThat(new com.esibuy.esibuy_backend.dto.SolicitudActivacionDosFactoresDTO("Tren-Azul-Lluvia-77")
                        .toString()).doesNotContain("Tren-Azul-Lluvia-77");
    }
}
