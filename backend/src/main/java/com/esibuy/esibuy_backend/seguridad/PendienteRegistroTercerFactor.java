package com.esibuy.esibuy_backend.seguridad;

import java.io.Serializable;
import java.time.Instant;

/*
 * Codigo del tercer factor enviado durante el registro (HU-14) y todavia no usado para crear la cuenta: el correo al que se
 * mando (ya normalizado), el HASH del codigo (nunca el codigo), cuando se emitio, cuantos codigos incorrectos lleva y cuantas
 * veces se ha reenviado. Inmutable y Serializable, porque vive en la sesion HTTP. No concede nada: ver
 * GestorRegistroTercerFactor. El toString no incluye el hash ni el correo.
 */
public record PendienteRegistroTercerFactor(String email, String hashCodigo, Instant emitidoEn, int intentosFallidos,
        int reenvios) implements Serializable {

    public PendienteRegistroTercerFactor conUnFallo() {
        return new PendienteRegistroTercerFactor(email, hashCodigo, emitidoEn, intentosFallidos + 1, reenvios);
    }

    /** Un codigo nuevo para el mismo correo: reinicia la caducidad, cuenta un reenvio y conserva los fallos. */
    public PendienteRegistroTercerFactor conCodigoNuevo(String nuevoHash, Instant ahora) {
        return new PendienteRegistroTercerFactor(email, nuevoHash, ahora, intentosFallidos, reenvios + 1);
    }

    /** True si se mando a ese correo (ya normalizado): si la persona lo cambia entre los pasos, no vale. */
    public boolean esDe(String correoNormalizado) {
        return correoNormalizado != null && !correoNormalizado.isEmpty() && email.equals(correoNormalizado);
    }

    @Override
    public String toString() {
        return "PendienteRegistroTercerFactor[emitidoEn=" + emitidoEn + ", intentosFallidos=" + intentosFallidos
                + ", reenvios=" + reenvios + "]";
    }
}
