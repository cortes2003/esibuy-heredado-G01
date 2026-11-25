package com.esibuy.esibuy_backend.servicio;

import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.bson.types.ObjectId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.esibuy.esibuy_backend.modelo.Alerta;
import com.esibuy.esibuy_backend.modelo.Categoria;
import com.esibuy.esibuy_backend.modelo.Producto;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.modelo.TipoAlerta;
import com.esibuy.esibuy_backend.modelo.Usuario;
import com.esibuy.esibuy_backend.repositorio.RepositorioAlerta;
import com.esibuy.esibuy_backend.repositorio.RepositorioCategoria;
import com.esibuy.esibuy_backend.repositorio.RepositorioUsuario;

@Service
public class ServicioAlertasNuevosProductos {

    private static final Logger LOGGER = LoggerFactory.getLogger(ServicioAlertasNuevosProductos.class);

    private final RepositorioAlerta alertas;
    private final RepositorioUsuario usuarios;
    private final RepositorioCategoria categorias;
    private final Clock reloj;

    public ServicioAlertasNuevosProductos(RepositorioAlerta alertas, RepositorioUsuario usuarios,
                                          RepositorioCategoria categorias, Clock reloj) {
        this.alertas = alertas;
        this.usuarios = usuarios;
        this.categorias = categorias;
        this.reloj = reloj;
    }

    public void generar(Producto producto) {
        if (producto == null || !Boolean.TRUE.equals(producto.getVisible())
                || producto.getIdCategorias() == null || producto.getIdCategorias().isEmpty()) {
            return;
        }

        List<ObjectId> idsCategorias = producto.getIdCategorias().stream()
                .filter(ObjectId::isValid)
                .map(ObjectId::new)
                .toList();
        if (idsCategorias.isEmpty()) {
            return;
        }

        Map<String, String> nombresCategorias;
        try {
            nombresCategorias = categorias.findAllById(producto.getIdCategorias()).stream()
                    .collect(Collectors.toMap(Categoria::getId, Categoria::getNombre));
        } catch (RuntimeException excepcion) {
            LOGGER.warn("No se pudieron consultar las categorias para una alerta de nuevo producto");
            return;
        }

        List<Usuario> destinatarios;
        try {
            destinatarios = usuarios.buscarClientesPorCategoriasFavoritas(idsCategorias);
        } catch (RuntimeException excepcion) {
            LOGGER.warn("No se pudieron consultar los destinatarios de una alerta de nuevo producto");
            return;
        }

        Set<String> idsCategoriaProducto = new HashSet<>(producto.getIdCategorias());
        boolean soloPremium = Boolean.TRUE.equals(producto.getSoloPremium());
        List<Alerta> nuevas = destinatarios.stream()
                .filter(Objects::nonNull)
                .filter(usuario -> usuario.getRoles() != null)
                .filter(usuario -> usuario.getRoles().contains(Rol.CLIENTE)
                        || usuario.getRoles().contains(Rol.PREMIUM))
                .filter(usuario -> !soloPremium || usuario.getRoles().contains(Rol.PREMIUM))
                .filter(usuario -> usuario.getCategoriasFavoritas().stream()
                        .anyMatch(idsCategoriaProducto::contains))
                .distinct()
                .map(usuario -> {
                    List<String> coincidentes = producto.getIdCategorias().stream()
                            .filter(id -> usuario.getCategoriasFavoritas().contains(id))
                            .map(nombresCategorias::get)
                            .filter(Objects::nonNull)
                            .distinct()
                            .toList();
                    String mensaje = coincidentes.isEmpty()
                            ? "Nuevo producto " + producto.getNombre()
                            : "Nuevo producto " + producto.getNombre()
                                    + " en categorias favoritas: " + String.join(", ", coincidentes);
                    return new Alerta(usuario.getId(), producto.getId(), TipoAlerta.NUEVO_PRODUCTO,
                            mensaje, reloj.instant());
                })
                .toList();

        if (!nuevas.isEmpty()) {
            try {
                alertas.saveAll(nuevas);
            } catch (RuntimeException excepcion) {
                LOGGER.warn("No se pudieron guardar las alertas de un nuevo producto");
            }
        }
    }
}
