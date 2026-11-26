package com.esibuy.esibuy_backend.servicio;

import org.bson.types.ObjectId;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import com.esibuy.esibuy_backend.dto.AlertaDTO;
import com.esibuy.esibuy_backend.dto.AlertasDTO;
import com.esibuy.esibuy_backend.excepcion.RecursoNoEncontradoException;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.repositorio.RepositorioAlerta;
import com.esibuy.esibuy_backend.repositorio.RepositorioUsuario;

@Service
public class ServicioAlertas {
    private final RepositorioAlerta alertas;
    private final RepositorioUsuario usuarios;

    public ServicioAlertas(RepositorioAlerta alertas, RepositorioUsuario usuarios) {
        this.alertas = alertas;
        this.usuarios = usuarios;
    }

    public AlertasDTO consultar(String idCliente) {
        validarCliente(idCliente);
        var lista = alertas.buscarPorCliente(new ObjectId(idCliente)).stream().map(AlertaDTO::desde).toList();
        return new AlertasDTO(lista, lista.stream().filter(alerta -> !alerta.leida()).count());
    }

    public AlertaDTO consultarPropia(String idCliente, String idAlerta) {
        validarCliente(idCliente);
        if (idAlerta == null || !ObjectId.isValid(idAlerta)) {
            throw new RecursoNoEncontradoException("La alerta no existe");
        }
        return alertas.buscarPropia(new ObjectId(idAlerta), new ObjectId(idCliente))
                .map(AlertaDTO::desde)
                .orElseThrow(() -> new RecursoNoEncontradoException("La alerta no existe"));
    }
    

    public void eliminarPropia(String idCliente, String idAlerta) {
        validarCliente(idCliente);

        if (idAlerta == null || !ObjectId.isValid(idAlerta)) {
            throw new RecursoNoEncontradoException("La alerta no existe");
        }

        long eliminadas = alertas.eliminarPropia(
                new ObjectId(idAlerta),
                new ObjectId(idCliente)
        );

        if (eliminadas == 0) {
            throw new RecursoNoEncontradoException("La alerta no existe");
        }
    }

    public void eliminarLeidas(String idCliente) {
        validarCliente(idCliente);
        alertas.eliminarLeidas(new ObjectId(idCliente));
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
