package com.esibuy.esibuy_backend.controlador;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import com.esibuy.esibuy_backend.seguridad.ConfiguracionSeguridad;
import com.esibuy.esibuy_backend.servicio.ServicioRecomendaciones;
import com.esibuy.esibuy_backend.servicio.ServicioHistorialBusquedas;
/** CP-RCM-07: sesion, roles, CSRF y ruta publica independiente del cliente. */
@WebMvcTest({ControladorRecomendaciones.class, ControladorBusquedas.class})
@Import(ConfiguracionSeguridad.class)
class ControladorRecomendacionesTest {
    @Autowired MockMvc mvc;
    @MockitoBean ServicioRecomendaciones servicio;
    @MockitoBean ServicioHistorialBusquedas busquedas;
    @Test void cpRcm07_visitanteSoloGenerales() throws Exception {
        when(servicio.obtener(null,false)).thenReturn(List.of());
        mvc.perform(get("/api/public/recomendaciones")).andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"));
        verify(servicio).obtener(null,false);
        mvc.perform(get("/api/cliente/recomendaciones")).andExpect(status().isUnauthorized());
    }
    @Test @WithMockUser(username="propio",roles="PREMIUM") void cpRcm08_sesionYPremium() throws Exception {
        mvc.perform(get("/api/cliente/recomendaciones?idCliente=ajeno")).andExpect(status().isOk());
        verify(servicio).obtener("propio",true);
        mvc.perform(get("/api/public/recomendaciones")).andExpect(status().isOk());
        verify(servicio).obtener(null,false);
    }
    @Test @WithMockUser(username="propio",roles="CLIENTE") void cpRcm09_postExigeCsrfYUsaSesion() throws Exception {
        String cuerpo="{\"terminos\":\"lampara\"}";
        mvc.perform(post("/api/cliente/busquedas").contentType(MediaType.APPLICATION_JSON).content(cuerpo)).andExpect(status().isForbidden());
        verifyNoInteractions(busquedas);
        mvc.perform(post("/api/cliente/busquedas").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(cuerpo)).andExpect(status().isNoContent());
        verify(busquedas).registrar("propio","lampara");
    }
    @Test @WithMockUser(roles="VENDEDOR") void cpRcm10_rechazaOtrosRoles() throws Exception {
        mvc.perform(get("/api/cliente/recomendaciones")).andExpect(status().isForbidden());
        mvc.perform(post("/api/cliente/busquedas").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"terminos\":\"lampara\"}")).andExpect(status().isForbidden());
        verifyNoInteractions(servicio,busquedas);
    }
}
