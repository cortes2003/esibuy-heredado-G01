package com.esibuy.esibuy_backend.controlador;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import com.esibuy.esibuy_backend.dto.SolicitudBusquedaDTO;
import com.esibuy.esibuy_backend.servicio.ServicioHistorialBusquedas;

/** La identidad viene de sesion; CSRF lo exige la configuracion existente. */
@RestController
public class ControladorBusquedas {
    private final ServicioHistorialBusquedas servicio;

    public ControladorBusquedas(ServicioHistorialBusquedas servicio) {
        this.servicio = servicio;
    }
    @PostMapping("/api/cliente/busquedas")
    @PreAuthorize("hasAnyRole('CLIENTE', 'PREMIUM')")

    public ResponseEntity<Void> registrar(@RequestBody SolicitudBusquedaDTO datos, Authentication autenticacion) {
        servicio.registrar(autenticacion.getName(), datos.terminos());
        return ResponseEntity.noContent().build();
    }
}
