package com.esibuy.esibuy_backend.servicio;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.bson.types.ObjectId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.esibuy.esibuy_backend.modelo.Alerta;
import com.esibuy.esibuy_backend.modelo.ListaProductos;
import com.esibuy.esibuy_backend.modelo.Producto;
import com.esibuy.esibuy_backend.modelo.TipoAlerta;
import com.esibuy.esibuy_backend.repositorio.RepositorioAlerta;
import com.esibuy.esibuy_backend.repositorio.RepositorioListaProductos;

@Service
public class ServicioAlertasDisponibilidad {

    private static final Logger LOGGER = LoggerFactory.getLogger(ServicioAlertasDisponibilidad.class);

    private final RepositorioAlerta alertas;
    private final RepositorioListaProductos listas;
    private final Clock reloj;

    public ServicioAlertasDisponibilidad(RepositorioAlerta alertas, RepositorioListaProductos listas, Clock reloj) {
        this.alertas = alertas;
        this.listas = listas;
        this.reloj = reloj;
    }

    public void generar(Producto producto) {
        if (producto == null || producto.getId() == null
                || !ObjectId.isValid(producto.getId())
                || !Boolean.TRUE.equals(producto.getVisible())
                || producto.getStock() == null
                || producto.getStock() <= 0) {
            return;
        }

        List<ListaProductos> favoritas;
        try {
            favoritas = listas.buscarFavoritosPorProducto(new ObjectId(producto.getId()));
        } catch (RuntimeException excepcion) {
            LOGGER.warn("No se pudieron consultar los favoritos para una alerta de disponibilidad");
            return;
        }

        Map<String, ListaProductos> porCliente = favoritas.stream()
                .filter(Objects::nonNull)
                .filter(ListaProductos::isPorDefecto)
                .filter(lista -> lista.getIdUsuario() != null)
                .collect(Collectors.toMap(ListaProductos::getIdUsuario, lista -> lista,
                        (primera, segunda) -> primera));

        List<Alerta> nuevas = porCliente.keySet().stream()
                .map(idCliente -> new Alerta(idCliente, producto.getId(), TipoAlerta.DISPONIBILIDAD,
                        "El producto " + producto.getNombre() + " vuelve a estar disponible", reloj.instant()))
                .toList();

        if (!nuevas.isEmpty()) {
            try {
                alertas.saveAll(nuevas);
            } catch (RuntimeException excepcion) {
                LOGGER.warn("No se pudieron guardar las alertas de disponibilidad");
            }
        }
    }
}
