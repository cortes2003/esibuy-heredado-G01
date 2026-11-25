package com.esibuy.esibuy_backend.seguridad;

import java.io.Serializable;
import java.time.Instant;

import com.esibuy.esibuy_backend.servicio.ResultadoAutenticacion;

/*
 * Desafio pendiente del tercer factor (codigo por correo): quien es el usuario, el HASH del codigo enviado (nunca el codigo),
 * cuando se emitio, cuantos codigos incorrectos lleva y cuantas veces se ha reenviado. Inmutable y Serializable, porque vive
 * en la sesion HTTP. No concede nada: ver GestorDesafioTercerFactor. El toString no incluye el hash.
 */
public record DesafioTercerFactor(ResultadoAutenticacion usuario, String hashCodigo, Instant emitidoEn,
        int intentosFallidos, int reenvios) implements Serializable {

    public DesafioTercerFactor conUnFallo() {
        return new DesafioTercerFactor(usuario, hashCodigo, emitidoEn, intentosFallidos + 1, reenvios);
    }

    /** Un codigo nuevo sustituye al anterior: cuenta un reenvio y reinicia la caducidad, pero no los fallos. */
    public DesafioTercerFactor conCodigoNuevo(String nuevoHash, Instant ahora) {
        return new DesafioTercerFactor(usuario, nuevoHash, ahora, intentosFallidos, reenvios + 1);
    }

    @Override
    public String toString() {
        return "DesafioTercerFactor[intentosFallidos=" + intentosFallidos + ", reenvios=" + reenvios + "]";
    }
}
