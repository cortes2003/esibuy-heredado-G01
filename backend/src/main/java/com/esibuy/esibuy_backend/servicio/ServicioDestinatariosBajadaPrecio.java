package com.esibuy.esibuy_backend.servicio;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.bson.types.ObjectId;
import org.springframework.stereotype.Service;

import com.esibuy.esibuy_backend.modelo.EstadoUsuario;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.repositorio.RepositorioFavorito;
import com.esibuy.esibuy_backend.repositorio.RepositorioListaProductos;
import com.esibuy.esibuy_backend.repositorio.RepositorioUsuario;

@Service
public class ServicioDestinatariosBajadaPrecio {
    private final RepositorioListaProductos listas;
    private final RepositorioFavorito favoritosAntiguos;
    private final RepositorioUsuario usuarios;

    public ServicioDestinatariosBajadaPrecio(RepositorioListaProductos listas, RepositorioFavorito favoritosAntiguos,
                                            RepositorioUsuario usuarios) {
        this.listas = listas;
        this.favoritosAntiguos = favoritosAntiguos;
        this.usuarios = usuarios;
    }

    public record Destinatario(String idCliente, double precioAnterior, double precioNuevo) { }

    public List<Destinatario> obtener(BajadaPrecioProducto cambio) {
        if (cambio == null || cambio.idProducto() == null || !ObjectId.isValid(cambio.idProducto())
                || !cambio.visible() || (!cambio.hayBajadaPara(false) && !cambio.hayBajadaPara(true))) {
            return List.of();
        }

        ObjectId producto = new ObjectId(cambio.idProducto());
        Set<ObjectId> candidatos = new LinkedHashSet<>();
        listas.buscarFavoritosPorProducto(producto).stream()
                .filter(lista -> lista.isPorDefecto() && lista.contiene(producto.toHexString()))
                .forEach(lista -> anadirId(candidatos, lista.getIdUsuario()));
        favoritosAntiguos.buscarPorProducto(producto).stream()
                .filter(favorito -> producto.toHexString().equals(favorito.getIdProducto()))
                .forEach(favorito -> anadirId(candidatos, favorito.getIdCliente()));
        if (candidatos.isEmpty()) {
            return List.of();
        }

        var destinatarios = new LinkedHashMap<String, Destinatario>();
        for (var usuario : usuarios.buscarClientesActivosPorIds(List.copyOf(candidatos))) {
            if (usuario.getEstado() != EstadoUsuario.ACTIVO || usuario.getRoles() == null
                    || usuario.getId() == null || !ObjectId.isValid(usuario.getId())
                    || !candidatos.contains(new ObjectId(usuario.getId()))) {
                continue;
            }
            boolean premium = usuario.getRoles().contains(Rol.PREMIUM);
            if ((!premium && !usuario.getRoles().contains(Rol.CLIENTE))
                    || (cambio.soloPremium() && !premium) || !cambio.hayBajadaPara(premium)) {
                continue;
            }
            String id = new ObjectId(usuario.getId()).toHexString();
            destinatarios.putIfAbsent(id, new Destinatario(id,
                    premium ? cambio.precioAnteriorPremium() : cambio.precioAnterior(),
                    premium ? cambio.precioNuevoPremium() : cambio.precioNuevo()));
        }
        return List.copyOf(destinatarios.values());
    }

    private static void anadirId(Set<ObjectId> ids, String id) {
        if (id != null && ObjectId.isValid(id)) ids.add(new ObjectId(id));
    }
}
