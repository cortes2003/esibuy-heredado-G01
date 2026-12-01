package com.esibuy.esibuy_backend.controlador;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.esibuy.esibuy_backend.configuracion.ConfiguracionAplicacion;
import com.esibuy.esibuy_backend.configuracion.ConfiguracionLogin;
import com.esibuy.esibuy_backend.configuracion.FiltroCorrelacionId;
import com.esibuy.esibuy_backend.dto.EstadoConfiguracionFactoresDTO;
import com.esibuy.esibuy_backend.dto.RespuestaActivacionDosFactoresDTO;
import com.esibuy.esibuy_backend.dto.RespuestaCodigosRecuperacionDTO;
import com.esibuy.esibuy_backend.excepcion.OperacionNoPermitidaException;
import com.esibuy.esibuy_backend.excepcion.SegundoFactorNoVigenteException;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.seguridad.ConfiguracionSeguridad;
import com.esibuy.esibuy_backend.seguridad.EstablecedorSesion;
import com.esibuy.esibuy_backend.servicio.ResultadoAutenticacion;
import com.esibuy.esibuy_backend.servicio.ServicioConfiguracionFactores;

/**
 * HU-14, T14.5: las respuestas HTTP de la configuracion forzada de factores. Casos CP-3FA-151 a CP-3FA-160. Seguridad, CSRF y
 * ManejadorExcepciones reales; el servicio, mockeado. Sin configuracion pendiente la respuesta es un 401; el codigo en la URL se
 * rechaza; y solo completar crea la sesion definitiva (o pide el codigo del login).
 */
@WebMvcTest(ControladorConfiguracionFactores.class)
@Import({ConfiguracionSeguridad.class, ConfiguracionAplicacion.class, ConfiguracionLogin.class})
class ControladorConfiguracionFactoresTest {

    private static final String BASE = "/api/auth/configuracion-factores/";
    private static final ResultadoAutenticacion ADMIN =
            new ResultadoAutenticacion("665f1c2e9b1e8a3d4c5b6a79", "admin@ejemplo.es", "Ana", Rol.ADMIN, "avatar-01");

    @Autowired
    private WebApplicationContext contexto;
    @MockitoBean
    private ServicioConfiguracionFactores servicio;

    private MockMvc mockMvc;

    @BeforeEach
    void prepararMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(contexto)
                .addFilters(new FiltroCorrelacionId())
                .apply(springSecurity())
                .build();
    }

    @Test
    void sinConfiguracionPendiente_todasLasOperacionesSonUn401() throws Exception { // CP-3FA-151
        when(servicio.estado(any())).thenThrow(new SegundoFactorNoVigenteException());
        when(servicio.iniciarDosFactores(any(), any())).thenThrow(new SegundoFactorNoVigenteException());
        when(servicio.confirmarDosFactores(any(), any(), any())).thenThrow(new SegundoFactorNoVigenteException());
        when(servicio.completar(any(), any())).thenThrow(new SegundoFactorNoVigenteException());

        for (String ruta : new String[] {"estado", "2fa/activacion", "completar"}) {
            mockMvc.perform(post(BASE + ruta).with(csrf())).andExpect(status().isUnauthorized());
        }
        mockMvc.perform(post(BASE + "2fa/confirmar").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"codigo\":\"123456\"}")).andExpect(status().isUnauthorized());
    }

    @Test
    void todasLasOperaciones_sinTokenCsrf_son403() throws Exception { // CP-3FA-152
        for (String ruta : new String[] {"estado", "2fa/activacion", "2fa/confirmar", "3fa/enviar", "3fa/reenviar",
                "3fa/confirmar", "completar"}) {
            mockMvc.perform(post(BASE + ruta).contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isForbidden());
        }
        verify(servicio, never()).completar(any(), any());
    }

    @Test
    void estado_diceQueFalta() throws Exception { // CP-3FA-153
        when(servicio.estado(any())).thenReturn(new EstadoConfiguracionFactoresDTO(true, false));

        mockMvc.perform(post(BASE + "estado").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.faltaDosFactores").value(true))
                .andExpect(jsonPath("$.faltaTercerFactor").value(false));
    }

    @Test
    void activacionYConfirmacionDelDosFactores_devuelvenElQrYLosCodigosDeRecuperacion() throws Exception { // CP-3FA-154
        when(servicio.iniciarDosFactores(any(), any())).thenReturn(new RespuestaActivacionDosFactoresDTO("otpauth://x", "SECRETO"));
        when(servicio.confirmarDosFactores(any(), eq("123456"), any()))
                .thenReturn(new RespuestaCodigosRecuperacionDTO(List.of("ABCD-EFGH-IJKL-MNOP")));

        mockMvc.perform(post(BASE + "2fa/activacion").with(csrf()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.secreto").value("SECRETO"));
        mockMvc.perform(post(BASE + "2fa/confirmar").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"123456\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.codigosRecuperacion[0]").value("ABCD-EFGH-IJKL-MNOP"));
    }

    @Test
    void elCodigoEnLaUrl_seRechazaAunqueElCuerpoSeaValido() throws Exception { // CP-3FA-155
        for (String ruta : new String[] {"2fa/confirmar", "3fa/confirmar"}) {
            mockMvc.perform(post(BASE + ruta).param("codigo", "123456").with(csrf())
                            .contentType(MediaType.APPLICATION_JSON).content("{\"codigo\":\"123456\"}"))
                    .andExpect(status().isBadRequest());
        }
        verify(servicio, never()).confirmarDosFactores(any(), any(), any());
        verify(servicio, never()).confirmarTercerFactor(any(), any(), any());
    }

    @Test
    void camposDesconocidos_seRechazan() throws Exception { // CP-3FA-156
        mockMvc.perform(post(BASE + "3fa/confirmar").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"123456\",\"idUsuario\":\"otro\"}"))
                .andExpect(status().isBadRequest());

        verify(servicio, never()).confirmarTercerFactor(any(), any(), any());
    }

    @Test
    void enviarConfirmarYReenviarElCodigoDelCorreo_responden204() throws Exception { // CP-3FA-157
        mockMvc.perform(post(BASE + "3fa/enviar").with(csrf())).andExpect(status().isNoContent());
        mockMvc.perform(post(BASE + "3fa/reenviar").with(csrf())).andExpect(status().isNoContent());
        mockMvc.perform(post(BASE + "3fa/confirmar").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"codigo\":\"123456\"}")).andExpect(status().isNoContent());

        verify(servicio).confirmarTercerFactor(any(), eq("123456"), any());
    }

    @Test
    void completar_concedeLaSesionDefinitivaConLaRespuestaDeUnLogin() throws Exception { // CP-3FA-158
        when(servicio.completar(any(), any())).thenReturn(new ServicioConfiguracionFactores.Completado(true, ADMIN));

        MvcResult resultado = mockMvc.perform(post(BASE + "completar").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ADMIN.id()))
                .andExpect(jsonPath("$.rol").value("ADMIN"))
                .andExpect(jsonPath("$.mensaje").value(ControladorLogin.MENSAJE_LOGIN_CORRECTO))
                .andReturn();

        var sesion = resultado.getRequest().getSession(false);
        assertThat(sesion).isNotNull();
        assertThat(sesion.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)).isNotNull();
        assertThat(sesion.getAttribute(EstablecedorSesion.ATRIBUTO_USUARIO)).isEqualTo(ADMIN);
    }

    @Test
    void completar_siFaltaElCodigoDelLogin_noDaSesionYLoDice() throws Exception { // CP-3FA-159
        when(servicio.completar(any(), any())).thenReturn(new ServicioConfiguracionFactores.Completado(false, ADMIN));

        MvcResult resultado = mockMvc.perform(post(BASE + "completar").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requiereTercerFactor").value(true))
                .andReturn();

        var sesion = resultado.getRequest().getSession(false);
        assertThat(sesion == null || sesion.getAttribute(EstablecedorSesion.ATRIBUTO_USUARIO) == null).isTrue();
        assertThat(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8)).doesNotContain(ADMIN.email(), ADMIN.id());
    }

    @Test
    void completar_sinTenerTodo_es409YNoDaSesion() throws Exception { // CP-3FA-160
        when(servicio.completar(any(), any())).thenThrow(new OperacionNoPermitidaException());

        MvcResult resultado = mockMvc.perform(post(BASE + "completar").with(csrf()))
                .andExpect(status().isConflict()).andReturn();

        var sesion = resultado.getRequest().getSession(false);
        assertThat(sesion == null || sesion.getAttribute(EstablecedorSesion.ATRIBUTO_USUARIO) == null).isTrue();
    }
}
