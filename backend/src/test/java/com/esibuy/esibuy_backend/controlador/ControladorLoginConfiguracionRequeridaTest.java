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
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.esibuy.esibuy_backend.configuracion.ConfiguracionAplicacion;
import com.esibuy.esibuy_backend.configuracion.ConfiguracionLogin;
import com.esibuy.esibuy_backend.configuracion.FiltroCorrelacionId;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.seguridad.ConfiguracionSeguridad;
import com.esibuy.esibuy_backend.seguridad.EstablecedorSesion;
import com.esibuy.esibuy_backend.servicio.ResultadoAutenticacion;
import com.esibuy.esibuy_backend.servicio.ServicioAutenticacion;
import com.esibuy.esibuy_backend.servicio.ServicioTercerFactor;
import com.jayway.jsonpath.JsonPath;

/**
 * HU-14, T14.1, CP-LOG-52: un ADMIN o VENDEDOR sin el 2FA configurado, con la contrasena correcta, recibe 200
 * {"configuracionRequerida": true, "mensaje": ...} y NO obtiene sesion autenticada: la respuesta no lleva ningun dato del
 * usuario. Seguridad y CSRF reales; ServicioAutenticacion mockeado.
 */
@WebMvcTest(ControladorLogin.class)
@Import({ConfiguracionSeguridad.class, ConfiguracionAplicacion.class, ConfiguracionLogin.class})
class ControladorLoginConfiguracionRequeridaTest {

    private static final String ID = "665f1c2e9b1e8a3d4c5b6a79";
    private static final String EMAIL = "admin@ejemplo.es";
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
    void login_rolObligatorioSinFactores_respondeConfiguracionRequeridaSinSesionNiDatos() throws Exception { // CP-LOG-52
        when(servicioAutenticacion.autenticar(any(), any())).thenReturn(
                new ResultadoAutenticacion(ID, EMAIL, "Ana", Rol.ADMIN, "avatar-01", false, true));

        MvcResult resultado = mockMvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + EMAIL + "\",\"contrasena\":\"" + CONTRASENA + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.configuracionRequerida").value(true))
                .andExpect(jsonPath("$.mensaje").isNotEmpty())
                .andReturn();

        String cuerpo = resultado.getResponse().getContentAsString(StandardCharsets.UTF_8);
        Map<String, Object> campos = JsonPath.read(cuerpo, "$");
        assertThat(campos.keySet()).containsExactlyInAnyOrder("configuracionRequerida", "mensaje");
        assertThat(cuerpo).doesNotContain(EMAIL, ID, "ADMIN", "avatar-01");

        // Sin sesion autenticada: ni usuario ni contexto de seguridad
        MockHttpSession sesion = (MockHttpSession) resultado.getRequest().getSession(false);
        if (sesion != null) {
            assertThat(sesion.getAttribute(EstablecedorSesion.ATRIBUTO_USUARIO)).isNull();
            assertThat(sesion.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)).isNull();
        }
    }
}
