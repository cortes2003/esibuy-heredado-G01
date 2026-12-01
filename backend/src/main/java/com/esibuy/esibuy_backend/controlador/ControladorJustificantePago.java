package com.esibuy.esibuy_backend.controlador;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import com.esibuy.esibuy_backend.servicio.ServicioJustificantePago;
import com.esibuy.esibuy_backend.dto.JustificantePagoDTO;
/** HU-17: lectura segura del metodo elegido desde el historial. */
@RestController
@RequestMapping("/api/pedidos/{id}/pago")
public class ControladorJustificantePago {
    private final ServicioJustificantePago servicio;
    public ControladorJustificantePago(ServicioJustificantePago servicio) { this.servicio = servicio; }
    @GetMapping
    @PreAuthorize("hasAnyRole('CLIENTE', 'PREMIUM')")
    public JustificantePagoDTO consultar(@PathVariable String id, Authentication autenticacion) {
        return servicio.consultar(autenticacion.getName(), id);
    }
}
