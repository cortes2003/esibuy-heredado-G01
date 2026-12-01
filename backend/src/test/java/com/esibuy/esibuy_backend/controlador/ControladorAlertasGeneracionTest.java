package com.esibuy.esibuy_backend.controlador;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.esibuy.esibuy_backend.seguridad.ConfiguracionSeguridad;
import com.esibuy.esibuy_backend.servicio.ServicioAlertas;

@WebMvcTest(ControladorAlertas.class)
@Import(ConfiguracionSeguridad.class)
class ControladorAlertasGeneracionTest {
    private static final String RUTA = "/api/cliente/alertas";
    private static final String PETICION_FALSA = """
            {
              "tipo": "BAJADA_PRECIO",
              "idProducto": "64b7f0c2a1b2c3d4e5f60718",
              "precioAnterior": 100,
              "precioNuevo": 50,
              "idCliente": "64b7f0c2a1b2c3d4e5f60222",
              "destinatarios": ["64b7f0c2a1b2c3d4e5f60222"]
            }
            """;

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private ServicioAlertas servicio;

    @Test
    @WithMockUser(username = "64b7f0c2a1b2c3d4e5f60001", roles = "CLIENTE")
    void clienteNoPuedeCrearAlertasEnviandoUnEventoFalso() throws Exception {
        mockMvc.perform(post(RUTA).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(PETICION_FALSA))
                .andExpect(status().isMethodNotAllowed());

        verifyNoInteractions(servicio);
    }
}
