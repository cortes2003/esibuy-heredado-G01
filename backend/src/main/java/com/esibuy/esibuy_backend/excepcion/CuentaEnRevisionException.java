package com.esibuy.esibuy_backend.excepcion;

/**
 * La contrasena es correcta pero la cuenta esta EN_REVISION (HU-13): todavia no puede entrar. Es la unica excepcion del
 * login que da un aviso descriptivo, y solo se lanza despues de comprobar la contrasena, para que quien no la sepa no
 * pueda averiguar el estado de una cuenta. El mensaje explica el estado y los siguientes pasos y no lleva datos del usuario.
 * ManejadorExcepciones la traduce en un 403 con el codigo CUENTA_EN_REVISION.
 */
public class CuentaEnRevisionException extends RuntimeException {

    public static final String CODIGO = "CUENTA_EN_REVISION";

    public CuentaEnRevisionException() {
        super("Tu cuenta esta en proceso de revision y todavia no puedes iniciar sesion. "
                + "Cuando termine la revision podras acceder con normalidad. "
                + "Si tienes dudas, contacta con el soporte de ESIBuy.");
    }
}
