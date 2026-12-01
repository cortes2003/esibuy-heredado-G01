package com.esibuy.esibuy_backend.servicio;

import com.esibuy.esibuy_backend.modelo.Rol;

/**
 * Que factores de autenticacion exige cada rol (HU-14). ADMIN y VENDEDOR tienen obligatorios el segundo factor (TOTP) y el
 * tercero (codigo de un solo uso por correo) y no pueden desactivarlos; CLIENTE y PREMIUM los tienen opcionales
 * (decision del PO; requisito SSS22: «Admin y Creador: 3FA obligatoria; Usuario: opcional»).
 *
 * <p>Falla cerrado: un rol ausente se trata como privilegiado. Es una clase de utilidad sin estado, para que la usen
 * el login, el registro y el perfil con la misma regla y la puedan probar sin Spring. Tests: PoliticaFactoresTest
 * (CP-SEG-19 a CP-SEG-22).
 */
public final class PoliticaFactores {

    private PoliticaFactores() {
    }

    /** El 2FA (TOTP) es obligatorio para este rol. */
    public static boolean exigeSegundoFactor(Rol rol) {
        return esRolConPrivilegios(rol);
    }

    /** El 3FA (codigo por correo) es obligatorio para este rol. */
    public static boolean exigeTercerFactor(Rol rol) {
        return esRolConPrivilegios(rol);
    }

    /** El usuario de este rol puede desactivar sus factores: solo si ninguno es obligatorio. */
    public static boolean puedeDesactivarFactores(Rol rol) {
        return !exigeSegundoFactor(rol) && !exigeTercerFactor(rol);
    }

    private static boolean esRolConPrivilegios(Rol rol) {
        return rol != Rol.CLIENTE && rol != Rol.PREMIUM;
    }
}
