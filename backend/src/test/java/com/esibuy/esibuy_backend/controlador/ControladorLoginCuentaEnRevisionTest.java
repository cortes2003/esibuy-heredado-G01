package com.esibuy.esibuy_backend.controlador;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.esibuy.esibuy_backend.configuracion.ConfiguracionAplicacion;
import com.esibuy.esibuy_backend.configuracion.ConfiguracionLogin;
import com.esibuy.esibuy_backend.configuracion.FiltroCorrelacionId;
import com.esibuy.esibuy_backend.excepcion.CuentaEnRevisionException;
import com.esibuy.esibuy_backend.seguridad.ConfiguracionSeguridad;
import com.esibuy.esibuy_backend.servicio.ServicioAutenticacion;
import com.esibuy.esibuy_backend.servicio.ServicioTercerFactor;
import com.jayway.jsonpath.JsonPath;

/**
 * HU-13, T13.2, CP-LOG-35: respuesta HTTP de una cuenta en revision con la contrasena correcta. Es un 403 con
 * {"codigo": "CUENTA_EN_REVISION", "mensaje": ...}: el codigo permite al frontend mostrar el aviso descriptivo, y el
 * mensaje no lleva ningun dato del usuario. No crea sesion autenticada. Seguridad, CSRF y ManejadorExcepciones reales;
 * ServicioAutenticacion mockeado.
 */
@WebMvcTest(ControladorLogin.class)
@Import({ConfiguracionSeguridad.class, ConfiguracionAplicacion.class, ConfiguracionLogin.class})
class ControladorLoginCuentaEnRevisionTest {

    private static final String EMAIL = "ana.garcia@ejemplo.es";
    private static final String CONTRASENA = "Tren-Azul-Lluvia-77";

    @Autowired
    private WebApplicationContext contexto;
    @MockitoBean
    private ServicioAutenticacion servicioAutenticacion;
    @MockitoBean
    private ServicioTercerFactor servicioTercerFactor;

    private MockMvc mockMvc;

    @BeforeEach
    void prepararMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(contexto)
                .addFilters(new FiltroCorrelacionId())
                .apply(springSecurity())
                .build();
    }

    @Test
    void login_cuentaEnRevision_devuelve403ConElCodigoYUnMensajeDescriptivoSinSesion() throws Exception { // CP-LOG-35
        when(servicioAutenticacion.autenticar(any(), any())).thenThrow(new CuentaEnRevisionException());

        MvcResult resultado = mockMvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + EMAIL + "\",\"contrasena\":\"" + CONTRASENA + "\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("CUENTA_EN_REVISION"))
                .andExpect(jsonPath("$.mensaje").isNotEmpty())
                .andReturn();

        String cuerpo = resultado.getResponse().getContentAsString(StandardCharsets.UTF_8);
        Map<String, Object> campos = JsonPath.read(cuerpo, "$");
        assertThat(campos.keySet()).containsExactlyInAnyOrder("codigo", "mensaje");
        assertThat(cuerpo).doesNotContain(EMAIL).doesNotContain(CONTRASENA);
        // Sin sesion autenticada: la cuenta todavia no puede entrar
        assertThat(resultado.getRequest().getSession(false)).isNull();
    }
}
