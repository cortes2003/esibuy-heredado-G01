package com.esibuy.esibuy_backend.excepcion;

import java.util.Map;
import java.util.Set;

/**
 * Campos de una direccion que no son validos (HU-15), con los errores por campo y sus codigos. Es un 400. Sin causa y
 * sin repetir en el mensaje lo que envio el cliente.
 */
public class DatosDireccionInvalidosException extends DatosInvalidosException {

    public DatosDireccionInvalidosException(Map<String, Set<CodigoError>> errores) {
        super("Los datos de la direccion no son validos", errores);
    }
}
