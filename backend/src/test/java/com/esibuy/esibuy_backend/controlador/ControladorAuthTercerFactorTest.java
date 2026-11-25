package com.esibuy.esibuy_backend.controlador;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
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
import com.esibuy.esibuy_backend.dto.RespuestaRegistroDosFactoresDTO;
import com.esibuy.esibuy_backend.excepcion.CodigoError;
import com.esibuy.esibuy_backend.excepcion.DatosRegistroInvalidosException;
import com.esibuy.esibuy_backend.seguridad.ConfiguracionSeguridad;
import com.esibuy.esibuy_backend.servicio.AuditoriaSeguridad;
import com.esibuy.esibuy_backend.servicio.ServicioRegistro;
import com.esibuy.esibuy_backend.servicio.ServicioRegistroTercerFactor;
import com.esibuy.esibuy_backend.util.ConstructorSolicitudCliente;
import com.esibuy.esibuy_backend.util.ConstructorSolicitudVendedor;

import tools.jackson.databind.ObjectMapper;

/**
 * HU-14, T14.3: como el registro reparte el 3FA segun el rol. Casos CP-REG-63 a CP-REG-67. El codigo del correo se comprueba
 * (sin consumirlo) antes de crear la cuenta; es obligatorio para un vendedor y opcional para un cliente; si no vale, no se
 * crea nada; y solo se descarta cuando la cuenta ya existe. Seguridad y CSRF reales; servicios mockeados.
 */
@WebMvcTest(ControladorAuth.class)
@Import({ConfiguracionSeguridad.class, ConfiguracionAplicacion.class, ConfiguracionLogin.class})
class ControladorAuthTercerFactorTest {

    private static final String RUTA = "/api/auth/registro";
    private static final RespuestaRegistroDosFactoresDTO RESPUESTA = new RespuestaRegistroDosFactoresDTO(
            "id-1", "ana.garcia@ejemplo.es", "Ana", "Tu cuenta se ha creado", List.of());

    @Autowired
    private WebApplicationContext contexto;
    @Autowired
    private ObjectMapper objectMapper;
    @MockitoBean
    private ServicioRegistro servicioRegistro;
    @MockitoBean
    private ServicioRegistroTercerFactor registroTercerFactor;
    @MockitoBean
    private AuditoriaSeguridad auditoria;

    private MockMvc mockMvc;

    @BeforeEach
    void preparar() {
        mockMvc = MockMvcBuilders.webAppContextSetup(contexto)
                .addFilters(new FiltroCorrelacionId())
                .apply(springSecurity())
                .build();
        when(servicioRegistro.registrarCliente(any(), any(), any())).thenReturn(RESPUESTA);
        when(servicioRegistro.registrarCliente(any(), any(), anyBoolean(), any())).thenReturn(RESPUESTA);
        when(servicioRegistro.registrarVendedor(any(), any(), anyBoolean(), any())).thenReturn(RESPUESTA);
    }

    private org.springframework.test.web.servlet.ResultActions enviar(Object solicitud) throws Exception {
        return mockMvc.perform(post(RUTA).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(solicitud)));
    }

    @Test
    void cliente_sinCodigoDelCorreo_seRegistraSinTercerFactorYElCodigoEsOpcional() throws Exception { // CP-REG-63
        when(registroTercerFactor.verificar(any(), any(), any(), eq(false), any())).thenReturn(false);

        enviar(ConstructorSolicitudCliente.unaSolicitudValida().construir()).andExpect(status().isCreated());

        verify(servicioRegistro).registrarCliente(any(), any(), any());
        verify(servicioRegistro, never()).registrarCliente(any(), any(), eq(true), any());
    }

    @Test
    void cliente_conElCodigoDelCorreoComprobado_seRegistraConTercerFactorYSeDescartaElCodigo() throws Exception { // CP-REG-64
        when(registroTercerFactor.verificar(any(), any(), any(), eq(false), any())).thenReturn(true);

        enviar(ConstructorSolicitudCliente.unaSolicitudValida().construir()).andExpect(status().isCreated());

        verify(servicioRegistro).registrarCliente(any(), any(), eq(true), any());
        verify(registroTercerFactor).descartar(any());
    }

    @Test
    void vendedor_elCodigoDelCorreoEsObligatorio() throws Exception { // CP-REG-65
        when(registroTercerFactor.verificar(any(), any(), any(), eq(true), any())).thenReturn(true);

        enviar(ConstructorSolicitudVendedor.unaSolicitudValida().construir()).andExpect(status().isCreated());

        verify(registroTercerFactor).verificar(any(), any(), any(), eq(true), any());
        verify(servicioRegistro).registrarVendedor(any(), any(), eq(true), any());
    }

    @Test
    void siElCodigoDelCorreoNoVale_noSeCreaNadaYElErrorSaleEnSuCampo() throws Exception { // CP-REG-66
        when(registroTercerFactor.verificar(any(), any(), any(), anyBoolean(), any())).thenThrow(
                new DatosRegistroInvalidosException(Map.of("codigoTercerFactor", Set.of(CodigoError.CODIGO_INCORRECTO))));

        enviar(ConstructorSolicitudVendedor.unaSolicitudValida().construir())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.codigoTercerFactor[0]").value("CODIGO_INCORRECTO"));

        verify(servicioRegistro, never()).registrarVendedor(any(), any(), anyBoolean(), any());
        verify(registroTercerFactor, never()).descartar(any());
    }

    @Test
    void siLaCuentaNoSeCrea_elCodigoDelCorreoNoSeDescartaYSePuedeReintentar() throws Exception { // CP-REG-67
        when(registroTercerFactor.verificar(any(), any(), any(), anyBoolean(), any())).thenReturn(true);
        when(servicioRegistro.registrarVendedor(any(), any(), anyBoolean(), any())).thenThrow(
                new DatosRegistroInvalidosException(Map.of("email", Set.of(CodigoError.DOMINIO_EMAIL_INEXISTENTE))));

        enviar(ConstructorSolicitudVendedor.unaSolicitudValida().construir()).andExpect(status().isBadRequest());

        verify(registroTercerFactor, never()).descartar(any());
    }
}
