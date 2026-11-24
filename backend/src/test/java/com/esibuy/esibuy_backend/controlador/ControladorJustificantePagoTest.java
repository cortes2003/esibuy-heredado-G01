package com.esibuy.esibuy_backend.controlador;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import com.esibuy.esibuy_backend.seguridad.ConfiguracionSeguridad;
import com.esibuy.esibuy_backend.servicio.ServicioJustificantePago;
/** CP-PAG-10: historial requiere sesion y rol de cliente. */
@WebMvcTest(ControladorJustificantePago.class)
@Import(ConfiguracionSeguridad.class)
class ControladorJustificantePagoTest {
    @Autowired MockMvc mvc;
    @MockitoBean ServicioJustificantePago servicio;
    @Test void cpPag10_sinSesion() throws Exception {
        mvc.perform(get("/api/pedidos/123/pago")).andExpect(status().isUnauthorized());
        verifyNoInteractions(servicio);
    }
    @Test @WithMockUser(roles="VENDEDOR") void cpPag10_sinRol() throws Exception {
        mvc.perform(get("/api/pedidos/123/pago")).andExpect(status().isForbidden());
        verifyNoInteractions(servicio);
    }
    @Test @WithMockUser(username="cliente", roles="CLIENTE") void cpPag10_identidadDeSesion() throws Exception {
        mvc.perform(get("/api/pedidos/123/pago")).andExpect(status().isOk());
        verify(servicio).consultar("cliente", "123");
    }
}
