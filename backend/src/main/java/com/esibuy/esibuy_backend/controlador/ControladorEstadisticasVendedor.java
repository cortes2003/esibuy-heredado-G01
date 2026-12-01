package com.esibuy.esibuy_backend.controlador;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.esibuy.esibuy_backend.dto.EstadisticasProductosVendidosDTO;
import com.esibuy.esibuy_backend.dto.RespuestaRankingValoracionesDTO;
import com.esibuy.esibuy_backend.servicio.ServicioEstadisticasValoraciones;
import com.esibuy.esibuy_backend.servicio.ServicioEstadisticasVendedor;

@RestController
@RequestMapping("/api/vendedor/estadisticas")
public class ControladorEstadisticasVendedor {

    private final ServicioEstadisticasVendedor servicioEstadisticas;
    private final ServicioEstadisticasValoraciones servicioValoraciones;

    public ControladorEstadisticasVendedor(ServicioEstadisticasVendedor servicioEstadisticas,
                                           ServicioEstadisticasValoraciones servicioValoraciones) {
        this.servicioEstadisticas = servicioEstadisticas;
        this.servicioValoraciones = servicioValoraciones;
    }

    @GetMapping("/productos-vendidos")
    @PreAuthorize("hasRole('VENDEDOR')")
    public EstadisticasProductosVendidosDTO consultar(Authentication autenticacion) {
        return servicioEstadisticas.consultar(autenticacion.getName());
    }

    @GetMapping("/valoraciones")
    @PreAuthorize("hasRole('VENDEDOR')")
    public RespuestaRankingValoracionesDTO consultarValoraciones(Authentication autenticacion) {
        return servicioValoraciones.consultar(autenticacion.getName());
    }
}
