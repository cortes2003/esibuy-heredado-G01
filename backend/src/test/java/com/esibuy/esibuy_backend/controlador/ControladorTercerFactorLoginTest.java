package com.esibuy.esibuy_backend.controlador;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;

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
import com.esibuy.esibuy_backend.excepcion.CodigoError;
import com.esibuy.esibuy_backend.excepcion.DatosDosFactoresInvalidosException;
import com.esibuy.esibuy_backend.excepcion.DemasiadosIntentosDosFactoresException;
import com.esibuy.esibuy_backend.excepcion.SegundoFactorNoVigenteException;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.seguridad.ConfiguracionSeguridad;
import com.esibuy.esibuy_backend.seguridad.EstablecedorSesion;
import com.esibuy.esibuy_backend.seguridad.GestorDesafioSegundoFactor;
import com.esibuy.esibuy_backend.servicio.AuditoriaSeguridad;
import com.esibuy.esibuy_backend.servicio.ResultadoAutenticacion;
import com.esibuy.esibuy_backend.servicio.ServicioAutenticacion;
import com.esibuy.esibuy_backend.servicio.ServicioDosFactores;
import com.esibuy.esibuy_backend.servicio.ServicioTercerFactor;
import com.jayway.jsonpath.JsonPath;

/**
 * HU-14, T14.2: respuestas HTTP del tercer factor del login. Casos CP-3FA-40 a CP-3FA-50. Seguridad, CSRF, sesion y
 * ManejadorExcepciones reales; los servicios, mockeados.
 *
 * Login: una cuenta con 3FA y sin TOTP recibe {"requiereTercerFactor": true} y NO sesion (se manda el codigo). Con TOTP y
 * 3FA, el TOTP correcto da la misma respuesta. POST /api/auth/3fa/verificar con el codigo correcto crea la sesion definitiva;
 * uno incorrecto es un 400 con el campo "codigo"; sin desafio vigente (o al quinto fallo) es un 401; reenviar es un 204, o 429.
 */
@WebMvcTest({ControladorLogin.class, ControladorSegundoFactorLogin.class, ControladorTercerFactorLogin.class,
        ControladorSesion.class})
@Import({ConfiguracionSeguridad.class, ConfiguracionAplicacion.class, ConfiguracionLogin.class})
class ControladorTercerFactorLoginTest {

    private static final String ID = "665f1c2e9b1e8a3d4c5b6a79";
    private static final String EMAIL = "ana@ejemplo.es";
    private static final String CUERPO_LOGIN = "{\"email\":\"" + EMAIL + "\",\"contrasena\":\"Clave-De-Prueba-42!\"}";
    private static final String CUERPO_CODIGO = "{\"codigo\":\"123456\"}";
    private static final ResultadoAutenticacion SOLO_TERCER_FACTOR =
            new ResultadoAutenticacion(ID, EMAIL, "Ana", Rol.CLIENTE, "avatar-01", false, false, true);
    private static final ResultadoAutenticacion SEGUNDO_Y_TERCER =
            new ResultadoAutenticacion(ID, EMAIL, "Ana", Rol.VENDEDOR, "avatar-01", true, false, true);
    private static final ResultadoAutenticacion AUTENTICADO =
            new ResultadoAutenticacion(ID, EMAIL, "Ana", Rol.CLIENTE, "avatar-01");

    @Autowired
    private WebApplicationContext contexto;
    @Autowired
    private GestorDesafioSegundoFactor gestor;
    @MockitoBean
    private ServicioAutenticacion servicioAutenticacion;
    @MockitoBean
    private ServicioDosFactores servicioDosFactores;
    @MockitoBean
    private ServicioTercerFactor servicioTercerFactor;
    @MockitoBean
    private AuditoriaSeguridad auditoria;

    private MockMvc mockMvc;

    @BeforeEach
    void prepararMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(contexto)
                .addFilters(new FiltroCorrelacionId())
                .apply(springSecurity())
                .build();
    }

    private static boolean estaAutenticada(MvcResult resultado) {
        var sesion = resultado.getRequest().getSession(false);
        return sesion != null && sesion.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY) != null;
    }

    private MvcResult postJson(String ruta, String cuerpo, MockHttpSession sesion) throws Exception {
        var peticion = post(ruta).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(cuerpo);
        if (sesion != null) {
            peticion = peticion.session(sesion);
        }
        return mockMvc.perform(peticion).andReturn();
    }

    @Test
    void login_cuentaConSoloTercerFactor_mandaElCodigoYNoDaSesion() throws Exception { // CP-3FA-40
        when(servicioAutenticacion.autenticar(any(), any())).thenReturn(SOLO_TERCER_FACTOR);

        MvcResult resultado = mockMvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(CUERPO_LOGIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requiereTercerFactor").value(true))
                .andReturn();

        String cuerpo = resultado.getResponse().getContentAsString(StandardCharsets.UTF_8);
        Map<String, Object> campos = JsonPath.read(cuerpo, "$");
        assertThat(campos.keySet()).containsExactlyInAnyOrder("requiereTercerFactor", "mensaje");
        assertThat(cuerpo).doesNotContain(EMAIL, ID, "avatar-01");
        assertThat(estaAutenticada(resultado)).isFalse();
        verify(servicioTercerFactor).iniciar(any(), eq(AUTENTICADO), any());
    }

    @Test
    void login_cuentaConSegundoYTercerFactor_primeroPideElTotpYNoManda_elCorreo() throws Exception { // CP-3FA-41
        when(servicioAutenticacion.autenticar(any(), any())).thenReturn(SEGUNDO_Y_TERCER);

        MvcResult resultado = mockMvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(CUERPO_LOGIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requiereSegundoFactor").value(true))
                .andReturn();

        assertThat(estaAutenticada(resultado)).isFalse();
        // El correo solo se manda cuando el TOTP ya es correcto
        verify(servicioTercerFactor, never()).iniciar(any(), any(), any());
    }

    @Test
    void segundoFactor_totpCorrectoConTercerFactor_mandaElCodigoYNoDaSesion() throws Exception { // CP-3FA-42
        when(servicioAutenticacion.autenticar(any(), any())).thenReturn(SEGUNDO_Y_TERCER);
        MvcResult primero = postJson("/api/auth/login", CUERPO_LOGIN, null);

        MvcResult segundo = mockMvc.perform(post("/api/auth/2fa/verificar").with(csrf())
                        .session((MockHttpSession) primero.getRequest().getSession(false))
                        .contentType(MediaType.APPLICATION_JSON).content(CUERPO_CODIGO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requiereTercerFactor").value(true))
                .andReturn();

        assertThat(estaAutenticada(segundo)).isFalse();
        verify(servicioTercerFactor).iniciar(any(), eq(
                new ResultadoAutenticacion(ID, EMAIL, "Ana", Rol.VENDEDOR, "avatar-01")), any());
        assertThat(segundo.getResponse().getContentAsString(StandardCharsets.UTF_8)).doesNotContain(EMAIL, ID);
    }

    @Test
    void verificar_codigoCorrecto_creaLaSesionDefinitivaYResponde200ComoUnLogin() throws Exception { // CP-3FA-43
        when(servicioTercerFactor.verificar(any(), eq("123456"), any())).thenReturn(AUTENTICADO);

        MvcResult resultado = mockMvc.perform(post("/api/auth/3fa/verificar").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(CUERPO_CODIGO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ID))
                .andExpect(jsonPath("$.rol").value("CLIENTE"))
                .andExpect(jsonPath("$.mensaje").value(ControladorLogin.MENSAJE_LOGIN_CORRECTO))
                .andReturn();

        assertThat(estaAutenticada(resultado)).isTrue();
        assertThat(resultado.getRequest().getSession(false).getAttribute(EstablecedorSesion.ATRIBUTO_USUARIO))
                .isEqualTo(AUTENTICADO);
        assertThat(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8)).doesNotContain("123456");
    }

    @Test
    void verificar_codigoIncorrecto_es400ConElCampoCodigoYNoDaSesion() throws Exception { // CP-3FA-44
        when(servicioTercerFactor.verificar(any(), any(), any())).thenThrow(new DatosDosFactoresInvalidosException(
                Map.of("codigo", Set.of(CodigoError.CODIGO_INCORRECTO))));

        MvcResult resultado = mockMvc.perform(post("/api/auth/3fa/verificar").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(CUERPO_CODIGO))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.codigo[0]").value("CODIGO_INCORRECTO"))
                .andReturn();

        assertThat(estaAutenticada(resultado)).isFalse();
        assertThat(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8)).doesNotContain("123456");
    }

    @Test
    void verificar_sinDesafioVigente_es401() throws Exception { // CP-3FA-45
        when(servicioTercerFactor.verificar(any(), any(), any())).thenThrow(new SegundoFactorNoVigenteException());

        mockMvc.perform(post("/api/auth/3fa/verificar").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(CUERPO_CODIGO))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void reenviar_responde204_y429SiEsPronto() throws Exception { // CP-3FA-46
        mockMvc.perform(post("/api/auth/3fa/reenviar").with(csrf())).andExpect(status().isNoContent());

        doThrow(new DemasiadosIntentosDosFactoresException()).when(servicioTercerFactor).reenviar(any(), any());
        mockMvc.perform(post("/api/auth/3fa/reenviar").with(csrf())).andExpect(status().isTooManyRequests());
    }

    @Test
    void verificar_sinTokenCsrf_es403() throws Exception { // CP-3FA-47
        mockMvc.perform(post("/api/auth/3fa/verificar").contentType(MediaType.APPLICATION_JSON).content(CUERPO_CODIGO))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/auth/3fa/reenviar")).andExpect(status().isForbidden());
        verify(servicioTercerFactor, never()).verificar(any(), any(), any());
    }

    @Test
    void verificar_elCodigoEnLaUrl_seRechazaAunqueElCuerpoSeaValido() throws Exception { // CP-3FA-48
        mockMvc.perform(post("/api/auth/3fa/verificar").param("codigo", "123456").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(CUERPO_CODIGO))
                .andExpect(status().isBadRequest());
        verify(servicioTercerFactor, never()).verificar(any(), any(), any());
    }

    @Test
    void verificar_camposDesconocidos_seRechazan() throws Exception { // CP-3FA-49
        mockMvc.perform(post("/api/auth/3fa/verificar").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"123456\",\"rol\":\"ADMIN\"}"))
                .andExpect(status().isBadRequest());
        verify(servicioTercerFactor, never()).verificar(any(), any(), any());
    }

    @Test
    void sinSesionDefinitiva_elDesafioPendienteNoDaAccesoANada() throws Exception { // CP-3FA-50
        when(servicioAutenticacion.autenticar(any(), any())).thenReturn(SOLO_TERCER_FACTOR);
        MvcResult login = postJson("/api/auth/login", CUERPO_LOGIN, null);
        assertThat(estaAutenticada(login)).isFalse();

        // Tras el primer paso, ni /me ni nada protegido responde (el desafio vive en una sesion anonima)
        var peticion = get("/api/auth/me");
        if (login.getRequest().getSession(false) != null) {
            peticion = peticion.session((MockHttpSession) login.getRequest().getSession(false));
        }
        mockMvc.perform(peticion).andExpect(status().isUnauthorized());
    }
}
