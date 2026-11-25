package com.esibuy.esibuy_backend.servicio;

import java.io.Serializable;

import com.esibuy.esibuy_backend.modelo.Rol;

// Datos publicos de un usuario autenticado: id, email, nombre y un unico rol (CP-LOG-01). Nunca lleva el hash de la contrasena, la contrasena ni el estado interno de la cuenta (CP-LSG-06).
// Es Serializable porque se guarda en la sesion y el contenedor puede persistir las sesiones al reiniciarse.
// avatar: identificador del avatar del perfil (p. ej. "avatar-01") para pintarlo en la cabecera; puede ser null.
// requiereSegundoFactor: la contrasena era correcta pero la cuenta tiene el 2FA activo, asi que todavia no ha entrado: falta
// el codigo del segundo paso. Es falso en los resultados de las cuentas sin 2FA y en el de una sesion ya autenticada.
// requiereConfiguracion (HU-14): la contrasena era correcta pero el rol exige factores que la cuenta aun no tiene configurados
// (ADMIN y VENDEDOR sin 2FA): tampoco ha entrado y debe configurarlos antes de obtener sesion.
// requiereTercerFactor (HU-14): la cuenta tiene el 3FA activo: tras la contrasena (y el TOTP, si lo tiene) falta el codigo
// que se manda al correo.
public record ResultadoAutenticacion(String id, String email, String nombre, Rol rol, String avatar,
        boolean requiereSegundoFactor, boolean requiereConfiguracion, boolean requiereTercerFactor)
        implements Serializable {

    /** Sin tercer factor pendiente. */
    public ResultadoAutenticacion(String id, String email, String nombre, Rol rol, String avatar,
            boolean requiereSegundoFactor, boolean requiereConfiguracion) {
        this(id, email, nombre, rol, avatar, requiereSegundoFactor, requiereConfiguracion, false);
    }

    /** Con o sin segundo factor pendiente, pero sin configuracion pendiente. */
    public ResultadoAutenticacion(String id, String email, String nombre, Rol rol, String avatar,
            boolean requiereSegundoFactor) {
        this(id, email, nombre, rol, avatar, requiereSegundoFactor, false, false);
    }

    /** Sin segundo factor pendiente. */
    public ResultadoAutenticacion(String id, String email, String nombre, Rol rol, String avatar) {
        this(id, email, nombre, rol, avatar, false, false, false);
    }

    /** Sin avatar: el usuario no eligio ninguno. */
    public ResultadoAutenticacion(String id, String email, String nombre, Rol rol) {
        this(id, email, nombre, rol, null, false, false, false);
    }
}
