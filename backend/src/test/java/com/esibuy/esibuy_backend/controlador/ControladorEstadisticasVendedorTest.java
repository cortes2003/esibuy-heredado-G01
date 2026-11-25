package com.esibuy.esibuy_backend.controlador;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

import com.esibuy.esibuy_backend.dto.EstadisticasProductosVendidosDTO;
import com.esibuy.esibuy_backend.dto.EstadisticasProductosVendidosDTO.ProductoVendido;
import com.esibuy.esibuy_backend.dto.RespuestaRankingValoracionesDTO;
import com.esibuy.esibuy_backend.dto.RespuestaRankingValoracionesDTO.ProductoValorado;
import com.esibuy.esibuy_backend.seguridad.ConfiguracionSeguridad;
import com.esibuy.esibuy_backend.servicio.ServicioEstadisticasValoraciones;
import com.esibuy.esibuy_backend.servicio.ServicioEstadisticasVendedor;

@WebMvcTest(ControladorEstadisticasVendedor.class)
@Import(ConfiguracionSeguridad.class)
class ControladorEstadisticasVendedorTest {

    private static final String RUTA = "/api/vendedor/estadisticas/productos-vendidos";
    private static final String RUTA_VALORACIONES = "/api/vendedor/estadisticas/valoraciones";
    private static final String VENDEDOR = "64c000000000000000000001";
    private static final String VENDEDOR_AJENO = "64c000000000000000000002";
    private static final String PRODUCTO = "64c000000000000000000021";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ServicioEstadisticasVendedor servicio;

    @MockitoBean
    private ServicioEstadisticasValoraciones servicioValoraciones;

    @Test
    @WithMockUser(username = VENDEDOR, roles = "VENDEDOR")
    void cpEst11Y14DevuelveSoloDatosAgregadosDelVendedorAutenticado() throws Exception {
        var fila = new ProductoValorado(PRODUCTO, "Producto propio", 4.5, 2);
        when(servicioValoraciones.consultar(VENDEDOR)).thenReturn(
                new RespuestaRankingValoracionesDTO(List.of(fila), List.of(fila), 4.5, 2, 1));

        mockMvc.perform(get(RUTA_VALORACIONES))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {
                          "mejorValorados": [{"idProducto": "%s", "nombre": "Producto propio",
                                              "media": 4.5, "numeroValoraciones": 2}],
                          "peorValorados": [{"idProducto": "%s", "nombre": "Producto propio",
                                             "media": 4.5, "numeroValoraciones": 2}],
                          "mediaGlobal": 4.5,
                          "totalValoraciones": 2,
                          "productosValorados": 1
                        }
                        """.formatted(PRODUCTO, PRODUCTO), JsonCompareMode.STRICT));
        verify(servicioValoraciones).consultar(VENDEDOR);
        verifyNoMoreInteractions(servicioValoraciones);
    }

    @Test
    @WithMockUser(username = VENDEDOR, roles = "VENDEDOR")
    void cpEst11ConservaElResultadoVacioDelPrincipalAunqueSeEnvieOtroVendedor() throws Exception {
        when(servicioValoraciones.consultar(VENDEDOR)).thenReturn(
                new RespuestaRankingValoracionesDTO(List.of(), List.of(), null, 0, 0));

        mockMvc.perform(get(RUTA_VALORACIONES).param("vendedorId", VENDEDOR_AJENO))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {
                          "mejorValorados": [],
                          "peorValorados": [],
                          "mediaGlobal": null,
                          "totalValoraciones": 0,
                          "productosValorados": 0
                        }
                        """, JsonCompareMode.STRICT));
        verify(servicioValoraciones).consultar(VENDEDOR);
        verifyNoMoreInteractions(servicioValoraciones);
    }

    @Test
    @WithMockUser(username = VENDEDOR, roles = "VENDEDOR")
    void cpEst11ElManejadorGlobalConvierteUnFalloDeValoracionesEn500() throws Exception {
        when(servicioValoraciones.consultar(VENDEDOR)).thenThrow(new IllegalStateException("Fallo simulado"));

        mockMvc.perform(get(RUTA_VALORACIONES)).andExpect(status().isInternalServerError());
        verify(servicioValoraciones).consultar(VENDEDOR);
    }

    @Test
    @WithMockUser(username = VENDEDOR, roles = "VENDEDOR")
    void devuelveElDtoDelPrincipalAunqueSeEnvieOtroVendedor() throws Exception {
        var fila = new ProductoVendido(PRODUCTO, "Producto propio", 12);
        when(servicio.consultar(VENDEDOR)).thenReturn(
                new EstadisticasProductosVendidosDTO(List.of(fila), List.of(fila)));

        mockMvc.perform(get(RUTA).param("vendedorId", VENDEDOR_AJENO))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {
                          "masVendidos": [{"idProducto": "%s", "nombre": "Producto propio", "unidadesVendidas": 12}],
                          "menosVendidos": [{"idProducto": "%s", "nombre": "Producto propio", "unidadesVendidas": 12}]
                        }
                        """.formatted(PRODUCTO, PRODUCTO), JsonCompareMode.STRICT));
        verify(servicio).consultar(VENDEDOR);
        verifyNoMoreInteractions(servicio);
    }

    @Test
    @WithMockUser(username = VENDEDOR, roles = "VENDEDOR")
    void devuelveDosListasVaciasParaUnVendedorSinVentas() throws Exception {
        when(servicio.consultar(VENDEDOR)).thenReturn(new EstadisticasProductosVendidosDTO(List.of(), List.of()));

        mockMvc.perform(get(RUTA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.masVendidos").isEmpty())
                .andExpect(jsonPath("$.menosVendidos").isEmpty());
    }

    @Test
    @WithMockUser(username = VENDEDOR, roles = "VENDEDOR")
    void elManejadorGlobalConvierteUnFalloDelServicioEn500() throws Exception {
        when(servicio.consultar(VENDEDOR)).thenThrow(new IllegalStateException("Fallo simulado"));

        mockMvc.perform(get(RUTA)).andExpect(status().isInternalServerError());
    }

    @Test
    void sinAutenticacionDevuelve401() throws Exception {
        mockMvc.perform(get(RUTA)).andExpect(status().isUnauthorized());
        verifyNoInteractions(servicio);
    }

    @Test
    void cpEst14RechazaValoracionesSinSesion() throws Exception {
        mockMvc.perform(get(RUTA_VALORACIONES)).andExpect(status().isUnauthorized());
        verifyNoInteractions(servicioValoraciones);
    }

    @ParameterizedTest
    @ValueSource(strings = {"CLIENTE", "PREMIUM", "ADMIN"})
    void cpEst14RechazaValoracionesParaOtrosRoles(String rol) throws Exception {
        mockMvc.perform(get(RUTA_VALORACIONES).with(user(VENDEDOR).roles(rol)))
                .andExpect(status().isForbidden());
        verifyNoInteractions(servicioValoraciones);
    }

    @Test
    @WithMockUser(roles = "CLIENTE")
    void comoClienteDevuelve403() throws Exception {
        mockMvc.perform(get(RUTA)).andExpect(status().isForbidden());
        verifyNoInteractions(servicio);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void comoAdministradorDevuelve403() throws Exception {
        mockMvc.perform(get(RUTA)).andExpect(status().isForbidden());
        verifyNoInteractions(servicio);
    }
}
