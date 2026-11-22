package com.esibuy.esibuy_backend.servicio;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import com.esibuy.esibuy_backend.dto.CategoriasFavoritasDTO;
import com.esibuy.esibuy_backend.excepcion.CodigoError;
import com.esibuy.esibuy_backend.excepcion.RecursoNoEncontradoException;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.modelo.Usuario;
import com.esibuy.esibuy_backend.repositorio.RepositorioCategoria;
import com.esibuy.esibuy_backend.repositorio.RepositorioUsuario;

@Service
public class ServicioCategoriasFavoritas {

    private static final String CAMPO = "categoriasFavoritas";
    private static final String USUARIO_NO_ENCONTRADO = "El usuario no existe";

    private final RepositorioUsuario usuarios;
    private final RepositorioCategoria categorias;
    private final MongoTemplate mongo;

    public ServicioCategoriasFavoritas(RepositorioUsuario usuarios, RepositorioCategoria categorias,
                                       MongoTemplate mongo) {
        this.usuarios = usuarios;
        this.categorias = categorias;
        this.mongo = mongo;
    }

    public CategoriasFavoritasDTO obtener(String idUsuario) {
        return new CategoriasFavoritasDTO(buscarCliente(idUsuario).getCategoriasFavoritas());
    }

    public CategoriasFavoritasDTO actualizar(String idUsuario, List<String> seleccion) {
        List<String> ids = validarIds(seleccion);
        buscarCliente(idUsuario);
        comprobarExistencia(ids);

        Query consulta = Query.query(Criteria.where("_id").is(new ObjectId(idUsuario))
                .and("rol").in(Rol.CLIENTE, Rol.PREMIUM));
        Update cambio = new Update().set(CAMPO, ids.stream().map(ObjectId::new).toList());
        if (mongo.updateFirst(consulta, cambio, Usuario.class).getMatchedCount() == 0) {
            throw new RecursoNoEncontradoException(USUARIO_NO_ENCONTRADO);
        }
        return new CategoriasFavoritasDTO(ids);
    }

    private Usuario buscarCliente(String idUsuario) {
        if (idUsuario == null || !ObjectId.isValid(idUsuario)) {
            throw new RecursoNoEncontradoException(USUARIO_NO_ENCONTRADO);
        }
        Usuario usuario = usuarios.findById(idUsuario)
                .orElseThrow(() -> new RecursoNoEncontradoException(USUARIO_NO_ENCONTRADO));
        if (usuario.getRoles().stream().noneMatch(rol -> rol == Rol.CLIENTE || rol == Rol.PREMIUM)) {
            throw new AccessDeniedException("Solo los clientes pueden gestionar categorias favoritas");
        }
        return usuario;
    }

    private static List<String> validarIds(List<String> seleccion) {
        ErroresValidacion errores = new ErroresValidacion();
        if (seleccion == null) {
            errores.anadir(CAMPO, CodigoError.OBLIGATORIO);
        } else {
            seleccion.forEach(id -> ReglasCampos.validarCategoriaPrincipal(CAMPO, id, errores));
        }
        errores.lanzarSiHay();
        return seleccion.stream().map(id -> new ObjectId(id).toHexString()).distinct().toList();
    }

    private void comprobarExistencia(List<String> ids) {
        if (ids.isEmpty()) {
            return;
        }
        Set<String> existentes = new HashSet<>();
        categorias.findAllById(ids).forEach(categoria -> existentes.add(categoria.getId()));
        ErroresValidacion errores = new ErroresValidacion();
        if (!existentes.containsAll(ids)) {
            errores.anadir(CAMPO, CodigoError.CATEGORIA_INEXISTENTE);
        }
        errores.lanzarSiHay();
    }
}
