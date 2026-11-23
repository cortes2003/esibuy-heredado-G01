package com.esibuy.esibuy_backend.modelo;

/*
 * Estado de una cuenta. EN_REVISION (HU-13): la cuenta esta siendo revisada y todavia no puede entrar; el login se lo
 * explica, pero solo despues de comprobar la contrasena (ServicioAutenticacion). Tests: UsuarioEstadoEnRevisionTest.
 */
public enum EstadoUsuario {
    ACTIVO, DESACTIVADO, BLOQUEADO, EN_REVISION
}
