package com.esibuy.esibuy_backend.servicio;

import org.bson.types.ObjectId;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import com.esibuy.esibuy_backend.dto.AlertaDTO;
import com.esibuy.esibuy_backend.dto.AlertasDTO;
import com.esibuy.esibuy_backend.excepcion.RecursoNoEncontradoException;
import com.esibuy.esibuy_backend.modelo.Alerta;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.repositorio.RepositorioAlerta;
import com.esibuy.esibuy_backend.repositorio.RepositorioUsuario;

@Service
public class ServicioAlertas {

    private static final String ALERTA_INEXISTENTE = "La alerta no existe";
    private final RepositorioAlerta alertas;
    private final RepositorioUsuario usuarios;
    private final MongoTemplate mongo;

    public ServicioAlertas(RepositorioAlerta alertas, RepositorioUsuario usuarios) {
        this(alertas, usuarios, null);
    }

    @Autowired
    public ServicioAlertas(RepositorioAlerta alertas, RepositorioUsuario usuarios, MongoTemplate mongo) {
        this.alertas = alertas;
        this.usuarios = usuarios;
        this.mongo = mongo;
    }

    public AlertasDTO consultar(String idCliente) {
        validarCliente(idCliente);
        var lista = alertas.buscarPorCliente(new ObjectId(idCliente)).stream().map(AlertaDTO::desde).toList();
        return new AlertasDTO(lista, lista.stream().filter(alerta -> !alerta.leida()).count());
    }

    public AlertaDTO consultarPropia(String idCliente, String idAlerta) {
        validarCliente(idCliente);
        if (idAlerta == null || !ObjectId.isValid(idAlerta)) {
            throw new RecursoNoEncontradoException(ALERTA_INEXISTENTE);
        }
        return alertas.buscarPropia(new ObjectId(idAlerta), new ObjectId(idCliente))
                .map(AlertaDTO::desde)
                .orElseThrow(() -> new RecursoNoEncontradoException(ALERTA_INEXISTENTE));
    }
    

    public void eliminarPropia(String idCliente, String idAlerta) {
        validarCliente(idCliente);

        if (idAlerta == null || !ObjectId.isValid(idAlerta)) {
            throw new RecursoNoEncontradoException(ALERTA_INEXISTENTE);
        }

        long eliminadas = alertas.eliminarPropia(
                new ObjectId(idAlerta),
                new ObjectId(idCliente)
        );

        if (eliminadas == 0) {
            throw new RecursoNoEncontradoException(ALERTA_INEXISTENTE);
        }
    }

    public void eliminarLeidas(String idCliente) {
        validarCliente(idCliente);
        alertas.eliminarLeidas(new ObjectId(idCliente));
    }

    public AlertasDTO marcarPropiaComoLeida(String idCliente, String idAlerta) {
        validarCliente(idCliente);
        if (idAlerta == null || !ObjectId.isValid(idAlerta)) {
            throw new RecursoNoEncontradoException(ALERTA_INEXISTENTE);
        }
        Query consulta = Query.query(Criteria.where("_id").is(new ObjectId(idAlerta))
                .and("idCliente").is(new ObjectId(idCliente)));
        long coincidentes = mongo.updateFirst(consulta, Update.update("leida", true), Alerta.class)
                .getMatchedCount();
        if (coincidentes == 0) {
            throw new RecursoNoEncontradoException(ALERTA_INEXISTENTE);
        }
        return consultar(idCliente);
    }

    public AlertasDTO marcarTodasComoLeidas(String idCliente) {
        validarCliente(idCliente);
        Query consulta = Query.query(Criteria.where("idCliente").is(new ObjectId(idCliente)));
        mongo.updateMulti(consulta, Update.update("leida", true), Alerta.class);
        return consultar(idCliente);
    }

    private void validarCliente(String idCliente) {
        if (idCliente == null || !ObjectId.isValid(idCliente)) {
            throw new RecursoNoEncontradoException("El usuario no existe");
        }
        var usuario = usuarios.findById(idCliente)
                .orElseThrow(() -> new RecursoNoEncontradoException("El usuario no existe"));
        if (usuario.getRoles().stream().noneMatch(rol -> rol == Rol.CLIENTE || rol == Rol.PREMIUM)) {
            throw new AccessDeniedException("Solo los clientes pueden consultar alertas");
        }
    }
}
