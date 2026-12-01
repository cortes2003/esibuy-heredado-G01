package com.esibuy.esibuy_backend.controlador;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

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

import com.esibuy.esibuy_backend.configuracion.FiltroCorrelacionId;
import com.esibuy.esibuy_backend.repositorio.RepositorioValoracion.ValoracionProducto;
import com.esibuy.esibuy_backend.repositorio.RepositorioValoracion.VendedorValorado;
import com.esibuy.esibuy_backend.repositorio.RepositorioVentasVendedor.VentaGlobal;
import com.esibuy.esibuy_backend.seguridad.ConfiguracionSeguridad;
import com.esibuy.esibuy_backend.servicio.ServicioEstadisticasAdmin;
import com.esibuy.esibuy_backend.servicio.ServicioEstadisticasAdmin.Rankings;
import com.esibuy.esibuy_backend.util.CapturadorLogs;

@WebMvcTest(ControladorEstadisticasAdmin.class)
@Import({ConfiguracionSeguridad.class, FiltroCorrelacionId.class})
class ControladorEstadisticasAdminTest {

    private static final String RUTA = "/api/admin/estadisticas";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ServicioEstadisticasAdmin servicio;

    @Test
    @WithMockUser(roles = "ADMIN")
    void cpEst17DevuelveSoloLosCamposPublicosDeLosTresBloques() throws Exception {
        when(servicio.consultar()).thenReturn(new Rankings(
                List.of(new VentaGlobal("p1", "Teclado", "Tienda A", 30),
                        new VentaGlobal("p2", "Monitor", "Tienda B", 15)),
                List.of(new ValoracionProducto("p2", "Monitor", 4.5, 8)),
                List.of(new VendedorValorado("v2", "Tienda B", 4.25))));

        mockMvc.perform(get(RUTA))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {
                          "ventas": {"productosMasVendidos": [
                            {"idProducto": "p1", "nombre": "Teclado", "nombreVendedor": "Tienda A", "unidadesVendidas": 30},
                            {"idProducto": "p2", "nombre": "Monitor", "nombreVendedor": "Tienda B", "unidadesVendidas": 15}
                          ]},
                          "valoraciones": {"productosMejorValorados": [
                            {"idProducto": "p2", "nombre": "Monitor", "media": 4.5, "numeroValoraciones": 8}
                          ]},
                          "vendedores": {"vendedoresMejorValorados": [
                            {"idVendedor": "v2", "nombre": "Tienda B", "media": 4.25}
                          ]}
                        }
                        """, JsonCompareMode.STRICT));
        verify(servicio).consultar();
        verifyNoMoreInteractions(servicio);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void cpEst17ConservaLosTresBloquesCuandoEstanVacios() throws Exception {
        when(servicio.consultar()).thenReturn(new Rankings(List.of(), List.of(), List.of()));

        mockMvc.perform(get(RUTA))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {
                          "ventas": {"productosMasVendidos": []},
                          "valoraciones": {"productosMejorValorados": []},
                          "vendedores": {"vendedoresMejorValorados": []}
                        }
                        """, JsonCompareMode.STRICT));
        verify(servicio).consultar();
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void cpEst21CorrelacionaElErrorInternoSinExponerDetalles() throws Exception {
        when(servicio.consultar()).thenThrow(new IllegalStateException(
                "Fallo de prueba: db.pedidos.aggregate([]), cliente@ejemplo.test, token=valor-ficticio"));

        try (var logs = CapturadorLogs.iniciar()) {
            String primero = comprobarErrorInternoCorrelacionado();
            String segundo = comprobarErrorInternoCorrelacionado();

            assertThat(segundo).isNotEqualTo(primero);
            assertThat(logs.eventos())
                    .filteredOn(evento -> evento.getLoggerName().equals(ManejadorExcepciones.class.getName())
                            && evento.getLevel() == ch.qos.logback.classic.Level.ERROR)
                    .extracting(evento -> evento.getMDCPropertyMap().get(FiltroCorrelacionId.CLAVE_MDC))
                    .containsExactly(primero, segundo);
            assertThat(logs.eventos())
                    .filteredOn(evento -> evento.getLoggerName().equals(ManejadorExcepciones.class.getName())
                            && evento.getLevel() == ch.qos.logback.classic.Level.ERROR)
                    .extracting(evento -> evento.getFormattedMessage())
                    .containsExactly(
                            "Error inesperado al procesar la peticion correlationId=" + primero,
                            "Error inesperado al procesar la peticion correlationId=" + segundo);
        }
    }

    private String comprobarErrorInternoCorrelacionado() throws Exception {
        var resultado = mockMvc.perform(get(RUTA))
                .andExpect(status().isInternalServerError())
                .andReturn();
        var respuesta = resultado.getResponse();
        String id = respuesta.getHeader(FiltroCorrelacionId.CABECERA);
        assertThat(id).isNotBlank();
        assertThat(UUID.fromString(id).toString()).isEqualTo(id);
        content().json("""
                {"mensaje":"Se ha producido un error inesperado. Si persiste, indica este codigo al soporte",
                 "correlationId":"%s"}
                """.formatted(id), JsonCompareMode.STRICT).match(resultado);
        return id;
    }

    @ParameterizedTest
    @ValueSource(strings = {"VENDEDOR", "CLIENTE", "PREMIUM"})
    void rechazaRolesDistintosDeAdmin(String rol) throws Exception {
        mockMvc.perform(get(RUTA).with(user("usuario").roles(rol)))
                .andExpect(status().isForbidden());
        verifyNoInteractions(servicio);
    }

    @Test
    void exigeAutenticacion() throws Exception {
        mockMvc.perform(get(RUTA)).andExpect(status().isUnauthorized());
        verifyNoInteractions(servicio);
    }
}
