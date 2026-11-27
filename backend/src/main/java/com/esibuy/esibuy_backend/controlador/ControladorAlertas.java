package com.esibuy.esibuy_backend.controlador;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.esibuy.esibuy_backend.dto.AlertasDTO;
import com.esibuy.esibuy_backend.dto.AlertaDTO;
import com.esibuy.esibuy_backend.servicio.ServicioAlertas;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ResponseStatus;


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

    @GetMapping("/{idAlerta}")
    public AlertaDTO consultarPropia(@PathVariable String idAlerta, Authentication autenticacion) {
        return servicio.consultarPropia(autenticacion.getName(), idAlerta);
    }

    @PatchMapping("/{idAlerta}/leida")
    public AlertasDTO marcarComoLeida(@PathVariable String idAlerta, Authentication autenticacion) {
        return servicio.marcarPropiaComoLeida(autenticacion.getName(), idAlerta);
    }

    @PatchMapping("/leidas")
    public AlertasDTO marcarTodasComoLeidas(Authentication autenticacion) {
        return servicio.marcarTodasComoLeidas(autenticacion.getName());
    }
    
    @DeleteMapping("/{idAlerta}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(
            @PathVariable String idAlerta,
            Authentication autenticacion) {

        servicio.eliminarPropia(
                autenticacion.getName(),
                idAlerta
        );
    }

    @DeleteMapping("/leidas")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminarLeidas(Authentication autenticacion) {
        servicio.eliminarLeidas(autenticacion.getName());
    }
}
