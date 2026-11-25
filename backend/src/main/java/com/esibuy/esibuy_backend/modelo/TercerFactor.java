package com.esibuy.esibuy_backend.modelo;

import java.time.Instant;
import java.util.Objects;

/**
 * Tercer factor de autenticacion de una cuenta (HU-14): el codigo de un solo uso que se envia por correo. Solo guarda si
 * esta activo y desde cuando: no hay ningun secreto permanente, porque cada codigo es efimero y viaja solo como hash en la
 * sesion del login (GestorDesafioTercerFactor). Es null en las cuentas que no lo han activado, que son todas las
 * anteriores a la HU-14. Tests: TercerFactorTest (CP-3FA-37 a CP-3FA-39).
 */
public class TercerFactor {

    private boolean activo;
    private Instant activadoEn;

    /** Usado por Spring Data al leer de MongoDB. */
    protected TercerFactor() {
    }

    public static TercerFactor activo(Instant activadoEn) {
        TercerFactor tercerFactor = new TercerFactor();
        tercerFactor.activo = true;
        tercerFactor.activadoEn = Objects.requireNonNull(activadoEn, "activadoEn");
        return tercerFactor;
    }

    public boolean isActivo() {
        return activo;
    }

    public Instant getActivadoEn() {
        return activadoEn;
    }
}
