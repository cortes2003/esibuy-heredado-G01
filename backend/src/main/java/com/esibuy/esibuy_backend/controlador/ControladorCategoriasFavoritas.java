package com.esibuy.esibuy_backend.controlador;

import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.esibuy.esibuy_backend.dto.CategoriasFavoritasDTO;
import com.esibuy.esibuy_backend.dto.SolicitudCategoriasFavoritasDTO;
import com.esibuy.esibuy_backend.servicio.ServicioCategoriasFavoritas;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/cliente/categorias-favoritas")
@PreAuthorize("hasAnyRole('CLIENTE', 'PREMIUM')")
public class ControladorCategoriasFavoritas {

    private final ServicioCategoriasFavoritas servicio;

    public ControladorCategoriasFavoritas(ServicioCategoriasFavoritas servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public CategoriasFavoritasDTO obtener(Authentication autenticacion) {
        return servicio.obtener(autenticacion.getName());
    }

    @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public CategoriasFavoritasDTO actualizar(@Valid @RequestBody SolicitudCategoriasFavoritasDTO solicitud,
                                              Authentication autenticacion) {
        return servicio.actualizar(autenticacion.getName(), solicitud.categoriasFavoritas());
    }
}
