package com.esibuy.esibuy_backend.controlador;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.esibuy.esibuy_backend.dto.EstadisticasProductosVendidosDTO;
import com.esibuy.esibuy_backend.servicio.ServicioEstadisticasVendedor;

@RestController
@RequestMapping("/api/vendedor/estadisticas")
public class ControladorEstadisticasVendedor {

    private final ServicioEstadisticasVendedor servicioEstadisticas;

    public ControladorEstadisticasVendedor(ServicioEstadisticasVendedor servicioEstadisticas) {
        this.servicioEstadisticas = servicioEstadisticas;
    }

    @GetMapping("/productos-vendidos")
    @PreAuthorize("hasRole('VENDEDOR')")
    public EstadisticasProductosVendidosDTO consultar(Authentication autenticacion) {
        return servicioEstadisticas.consultar(autenticacion.getName());
    }
}
