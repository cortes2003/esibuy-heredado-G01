package com.esibuy.esibuy_backend.seguridad;

import java.io.Serializable;
import java.time.Instant;

import com.esibuy.esibuy_backend.servicio.ResultadoAutenticacion;

/*
 * Configuracion forzada de factores pendiente (HU-14): la persona ha acertado la contrasena (y el codigo de su aplicacion, si ya
 * tenia el 2FA) de una cuenta cuyo rol exige factores que todavia no tiene, y debe configurarlos antes de obtener sesion. Guarda
 * quien es, que ha superado ya en este intento (segundoFactorSuperado: el TOTP, bien en el login o bien al activarlo ahora;
 * tercerFactorSuperado: el codigo del correo al activar el 3FA ahora) y cuando empezo. Inmutable y Serializable, porque vive en la
 * sesion HTTP. No concede nada: ver GestorConfiguracionFactores.
 */
public record DesafioConfiguracionFactores(ResultadoAutenticacion usuario, boolean segundoFactorSuperado,
        boolean tercerFactorSuperado, Instant creadoEn) implements Serializable {

    public DesafioConfiguracionFactores conSegundoFactorSuperado() {
        return new DesafioConfiguracionFactores(usuario, true, tercerFactorSuperado, creadoEn);
    }

    public DesafioConfiguracionFactores conTercerFactorSuperado() {
        return new DesafioConfiguracionFactores(usuario, segundoFactorSuperado, true, creadoEn);
    }
}
