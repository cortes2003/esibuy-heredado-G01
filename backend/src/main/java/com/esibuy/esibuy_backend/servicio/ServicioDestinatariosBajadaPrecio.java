package com.esibuy.esibuy_backend.servicio;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.bson.types.ObjectId;
import org.springframework.stereotype.Service;

import com.esibuy.esibuy_backend.modelo.EstadoUsuario;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.modelo.Usuario;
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
        if (!esAvisable(cambio)) {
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
            if (esCandidatoActivo(usuario, candidatos) && leAfecta(usuario, cambio)) {
                String id = new ObjectId(usuario.getId()).toHexString();
                destinatarios.putIfAbsent(id, destinatario(id, usuario.getRoles().contains(Rol.PREMIUM), cambio));
            }
        }
        return List.copyOf(destinatarios.values());
    }

    private static boolean esAvisable(BajadaPrecioProducto cambio) {
        return cambio != null && cambio.idProducto() != null && ObjectId.isValid(cambio.idProducto())
                && cambio.visible() && (cambio.hayBajadaPara(false) || cambio.hayBajadaPara(true));
    }

    private static boolean esCandidatoActivo(Usuario usuario, Set<ObjectId> candidatos) {
        return usuario.getEstado() == EstadoUsuario.ACTIVO && usuario.getRoles() != null
                && usuario.getId() != null && ObjectId.isValid(usuario.getId())
                && candidatos.contains(new ObjectId(usuario.getId()));
    }

    // Solo clientes; un producto solo premium no avisa al resto, y cada tipo de cliente ve su propio precio
    private static boolean leAfecta(Usuario usuario, BajadaPrecioProducto cambio) {
        boolean premium = usuario.getRoles().contains(Rol.PREMIUM);
        boolean cliente = premium || usuario.getRoles().contains(Rol.CLIENTE);
        return cliente && (premium || !cambio.soloPremium()) && cambio.hayBajadaPara(premium);
    }

    private static Destinatario destinatario(String id, boolean premium, BajadaPrecioProducto cambio) {
        return premium
                ? new Destinatario(id, cambio.precioAnteriorPremium(), cambio.precioNuevoPremium())
                : new Destinatario(id, cambio.precioAnterior(), cambio.precioNuevo());
    }

    private static void anadirId(Set<ObjectId> ids, String id) {
        if (id != null && ObjectId.isValid(id)) ids.add(new ObjectId(id));
    }
}
