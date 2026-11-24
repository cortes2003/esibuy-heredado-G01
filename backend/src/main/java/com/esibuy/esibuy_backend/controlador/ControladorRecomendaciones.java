package com.esibuy.esibuy_backend.controlador;

import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import com.esibuy.esibuy_backend.dto.ProductoClienteDTO;
import com.esibuy.esibuy_backend.servicio.ServicioRecomendaciones;

/** CP-RCM: la ruta publica nunca lee preferencias ni habilita Premium. */
@RestController
public class ControladorRecomendaciones {
    private final ServicioRecomendaciones servicio;

    public ControladorRecomendaciones(ServicioRecomendaciones servicio) {
        this.servicio = servicio;
    }
    @GetMapping("/api/public/recomendaciones")

    public ResponseEntity<List<ProductoClienteDTO>> generales() {
        return respuesta(null, false);
    }
    @GetMapping("/api/cliente/recomendaciones")
    @PreAuthorize("hasAnyRole('CLIENTE', 'PREMIUM')")

    public ResponseEntity<List<ProductoClienteDTO>> personales(Authentication autenticacion) {
        boolean premium = autenticacion.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_PREMIUM"));
        return respuesta(autenticacion.getName(), premium);
    }

    private ResponseEntity<List<ProductoClienteDTO>> respuesta(String cliente, boolean premium) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(servicio.obtener(cliente, premium));
    }
}
