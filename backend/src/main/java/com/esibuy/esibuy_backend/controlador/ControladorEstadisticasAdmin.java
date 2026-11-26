package com.esibuy.esibuy_backend.controlador;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.esibuy.esibuy_backend.dto.EstadisticasAdminDTO;
import com.esibuy.esibuy_backend.servicio.ServicioEstadisticasAdmin;

@RestController
@RequestMapping("/api/admin/estadisticas")
public class ControladorEstadisticasAdmin {

    private final ServicioEstadisticasAdmin servicio;

    public ControladorEstadisticasAdmin(ServicioEstadisticasAdmin servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public EstadisticasAdminDTO consultar() {
        return EstadisticasAdminDTO.desde(servicio.consultar());
    }
}
