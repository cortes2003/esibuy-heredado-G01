package com.esibuy.esibuy_backend.seguridad;

import java.time.Clock;
import java.time.Duration;
import java.util.Optional;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/*
 * Ciclo de vida del codigo del tercer factor del registro (HU-14), en la sesion HTTP, como GestorRegistroDosFactores. El codigo
 * se manda al correo que la persona escribe y se comprueba al crear la cuenta: asi el correo queda verificado antes de que
 * exista la cuenta. No concede nada y solo guarda el hash. Caduca a los `caducidad` exactos de emitirse (un reenvio lo
 * sustituye y reinicia el plazo) y se descarta al llegar al maximo de codigos incorrectos, que cuentan juntos aunque se reenvie.
 * Tests: GestorRegistroTercerFactorTest (CP-3FA-55 a CP-3FA-61).
 */
public class GestorRegistroTercerFactor {

    /** Atributo de sesion con el codigo pendiente (PendienteRegistroTercerFactor). */
    public static final String ATRIBUTO_PENDIENTE = "esibuy.registro.tercerfactor";

    private final Duration caducidad;
    private final int maxIntentos;
    private final Clock reloj;

    public GestorRegistroTercerFactor(Duration caducidad, int maxIntentos, Clock reloj) {
        if (caducidad == null || caducidad.isZero() || caducidad.isNegative()) {
            throw new IllegalArgumentException("La caducidad del codigo debe ser una duracion positiva");
        }
        if (maxIntentos < 1) {
            throw new IllegalArgumentException("El maximo de intentos debe ser al menos 1");
        }
        if (reloj == null) {
            throw new IllegalArgumentException("El reloj es obligatorio");
        }
        this.caducidad = caducidad;
        this.maxIntentos = maxIntentos;
        this.reloj = reloj;
    }

    public Duration caducidad() {
        return caducidad;
    }

    /** Guarda un codigo nuevo para ese correo, sustituyendo el anterior si lo habia. */
    public void iniciar(HttpServletRequest peticion, String email, String hashCodigo) {
        HttpSession sesion = peticion.getSession(true);
        sesion.setAttribute(ATRIBUTO_PENDIENTE, new PendienteRegistroTercerFactor(email, hashCodigo, reloj.instant(), 0, 0));
    }

    /** El pendiente de la sesion si lo hay y no ha caducado. Si ha caducado, lo elimina. No crea ninguna sesion. */
    public Optional<PendienteRegistroTercerFactor> vigente(HttpServletRequest peticion) {
        HttpSession sesion = peticion.getSession(false);
        if (sesion == null || !(sesion.getAttribute(ATRIBUTO_PENDIENTE) instanceof PendienteRegistroTercerFactor pendiente)) {
            return Optional.empty();
        }
        if (!reloj.instant().isBefore(pendiente.emitidoEn().plus(caducidad))) {
            sesion.removeAttribute(ATRIBUTO_PENDIENTE);
            return Optional.empty();
        }
        return Optional.of(pendiente);
    }

    /** Suma un codigo incorrecto. @return true si con este se agota (y se descarta); false en cualquier otro caso. */
    public boolean registrarFallo(HttpServletRequest peticion) {
        Optional<PendienteRegistroTercerFactor> vigente = vigente(peticion);
        if (vigente.isEmpty()) {
            return false;
        }
        PendienteRegistroTercerFactor conFallo = vigente.get().conUnFallo();
        HttpSession sesion = peticion.getSession(false);
        if (conFallo.intentosFallidos() >= maxIntentos) {
            sesion.removeAttribute(ATRIBUTO_PENDIENTE);
            return true;
        }
        sesion.setAttribute(ATRIBUTO_PENDIENTE, conFallo);
        return false;
    }

    /** Sustituye el codigo del pendiente (reenvio): reinicia la caducidad y cuenta un reenvio. */
    public void sustituirCodigo(HttpServletRequest peticion, String nuevoHash) {
        vigente(peticion).ifPresent(pendiente -> peticion.getSession(false)
                .setAttribute(ATRIBUTO_PENDIENTE, pendiente.conCodigoNuevo(nuevoHash, reloj.instant())));
    }

    /** Elimina el pendiente. Es idempotente y no crea ninguna sesion. */
    public void descartar(HttpServletRequest peticion) {
        HttpSession sesion = peticion.getSession(false);
        if (sesion != null) {
            sesion.removeAttribute(ATRIBUTO_PENDIENTE);
        }
    }
}
