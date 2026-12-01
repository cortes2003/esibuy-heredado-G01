package com.esibuy.esibuy_backend.controlador;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.Set;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.esibuy.esibuy_backend.dto.SolicitudDireccionDTO;
import com.esibuy.esibuy_backend.excepcion.CodigoError;
import com.esibuy.esibuy_backend.excepcion.DatosDireccionInvalidosException;
import com.esibuy.esibuy_backend.seguridad.ConfiguracionSeguridad;
import com.esibuy.esibuy_backend.servicio.ServicioDireccion;

/**
 * HU-15 T15.2 (CP-DIR-16 a CP-DIR-18). /api/cliente/direcciones: los errores de validacion llegan al navegador por
 * campo ({"errores": {campo: [codigos]}}), sin repetir lo enviado, y el usuario sale siempre de la sesion.
 */
@WebMvcTest(ControladorDireccion.class)
@Import(ConfiguracionSeguridad.class)
class ControladorDireccionTest {

    private static final String CLIENTE = "64b7f0c2a1b2c3d4e5f60001";
    private static final String ID_DIRECCION = "64b7f0c2a1b2c3d4e5f60777";
    private static final String RUTA = "/api/cliente/direcciones";
    private static final String CUERPO = """
            {"destinatario":"Ana","calle":"223","numero":"mm","pisoPuerta":null,"codigoPostal":"13001",
             "ciudad":"Madrid","provincia":"Madrid","predeterminada":false}""";

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private ServicioDireccion servicio;

    private static DatosDireccionInvalidosException invalida() {
        return new DatosDireccionInvalidosException(Map.of("calle", Set.of(CodigoError.SIN_LETRAS),
                "numero", Set.of(CodigoError.SOLO_NUMEROS)));
    }

    @Test
    @WithMockUser(username = CLIENTE, roles = "CLIENTE")
    void CP_DIR_16_crear_conDatosInvalidos_devuelve400ConErroresPorCampo() throws Exception {
        when(servicio.crear(eq(CLIENTE), any(SolicitudDireccionDTO.class))).thenThrow(invalida());

        mockMvc.perform(post(RUTA).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.calle[0]").value("SIN_LETRAS"))
                .andExpect(jsonPath("$.errores.numero[0]").value("SOLO_NUMEROS"))
                .andExpect(content().string(Matchers.not(Matchers.containsString("223"))));
    }

    @Test
    @WithMockUser(username = CLIENTE, roles = "PREMIUM")
    void CP_DIR_17_modificar_conDatosInvalidos_devuelve400ConErroresPorCampo() throws Exception {
        when(servicio.modificar(eq(CLIENTE), eq(ID_DIRECCION), any(SolicitudDireccionDTO.class)))
                .thenThrow(invalida());

        mockMvc.perform(put(RUTA + "/" + ID_DIRECCION).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.calle[0]").value("SIN_LETRAS"));
    }

    @Test
    @WithMockUser(username = CLIENTE, roles = "CLIENTE")
    void CP_DIR_18_crear_conPropiedadDesconocidaOCuerpoRoto_devuelve400SinLlegarAlServicio() throws Exception {
        mockMvc.perform(post(RUTA).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"calle\":\"Calle\",\"idUsuario\":\"otro\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(RUTA).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest());
        verify(servicio, never()).crear(any(), any());
    }
}
