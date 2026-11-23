package com.esibuy.esibuy_backend.controlador;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.esibuy.esibuy_backend.dto.AlertasDTO;
import com.esibuy.esibuy_backend.servicio.ServicioAlertas;

@RestController
@RequestMapping("/api/cliente/alertas")
@PreAuthorize("hasAnyRole('CLIENTE', 'PREMIUM')")
public class ControladorAlertas {
    private final ServicioAlertas servicio;

    public ControladorAlertas(ServicioAlertas servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public AlertasDTO consultar(Authentication autenticacion) {
        return servicio.consultar(autenticacion.getName());
    }
}
