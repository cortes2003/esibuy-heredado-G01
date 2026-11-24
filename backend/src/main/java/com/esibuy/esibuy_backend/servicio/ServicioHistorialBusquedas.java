package com.esibuy.esibuy_backend.servicio;

import java.time.Clock;
import org.springframework.stereotype.Service;
import com.esibuy.esibuy_backend.repositorio.RepositorioBusquedaCliente;

/** Registra exclusivamente terminos utiles; no compromete la consulta del catalogo. */
@Service
public class ServicioHistorialBusquedas {
    private final RepositorioBusquedaCliente repositorio;
    private final Clock reloj;

    public ServicioHistorialBusquedas(RepositorioBusquedaCliente repositorio, Clock reloj) {
        this.repositorio = repositorio;
        this.reloj = reloj;
    }

    public void registrar(String cliente, String texto) {
        String normalizado = NormalizadorBusqueda.normalizar(texto);
        if (!normalizado.isEmpty()) {
            try {
                repositorio.registrar(cliente, normalizado, reloj.instant());
            } catch (RuntimeException e) {
                // No propagar causas del driver que pueden contener el documento de busqueda.
                throw new com.esibuy.esibuy_backend.excepcion.ServicioNoDisponibleException(null);
            }
        }
    }
}
