package com.esibuy.esibuy_backend.servicio;

import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;
import com.esibuy.esibuy_backend.dto.ProductoClienteDTO;
import com.esibuy.esibuy_backend.repositorio.RepositorioRecomendaciones;

/** Orquesta seleccion en Mongo y proyeccion publica de los cinco productos. */
@Service
public class ServicioRecomendaciones {
    private final RepositorioRecomendaciones repositorio;
    private final ServicioCatalogo catalogo;
    private final Clock reloj;

    public ServicioRecomendaciones(RepositorioRecomendaciones repositorio, ServicioCatalogo catalogo, Clock reloj) {
        this.repositorio = repositorio;
        this.catalogo = catalogo;
        this.reloj = reloj;
    }

    public List<ProductoClienteDTO> obtener(String cliente, boolean premium) {
        return catalogo.productosParaRecomendaciones(repositorio.seleccionar(cliente, premium, reloj.instant()), premium);
    }
}
