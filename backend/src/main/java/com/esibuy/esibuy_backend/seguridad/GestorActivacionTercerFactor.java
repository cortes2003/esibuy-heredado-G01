package com.esibuy.esibuy_backend.seguridad;

import java.time.Clock;
import java.time.Duration;

import com.esibuy.esibuy_backend.servicio.ResultadoAutenticacion;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/*
 * Desafio del tercer factor para CONFIRMAR UN CAMBIO EN LA CUENTA (activar o desactivar el 3FA, HU-14), distinto del del login
 * (GestorDesafioTercerFactor): vive en otro atributo de sesion, para que un codigo pedido para activar nunca valga como paso del
 * login, y no toca la sesion donde se guarda: ni invalida una sesion autenticada (la persona esta en su perfil) ni acorta su
 * caducidad por inactividad. Tambien lo usa la configuracion forzada de factores, que ocurre en una sesion anonima.
 * Mismas reglas de caducidad, intentos y reenvios que el del login. Tests: GestorActivacionTercerFactorTest (CP-3FA-96 a 99).
 */
public class GestorActivacionTercerFactor extends GestorDesafioTercerFactor {

    /** Atributo de sesion con el desafio pendiente (DesafioTercerFactor). */
    public static final String ATRIBUTO_ACTIVACION = "esibuy.sesion.activacion3fa";

    public GestorActivacionTercerFactor(Duration caducidad, int maxIntentos, Clock reloj) {
        super(caducidad, maxIntentos, reloj);
    }

    @Override
    protected String atributo() {
        return ATRIBUTO_ACTIVACION;
    }

    @Override
    protected void ajustarInactividad(HttpSession sesion) {
        // La sesion del perfil conserva su propia caducidad
    }

    /** Guarda un desafio nuevo en la sesion actual (se crea si no hay), sin invalidarla ni tocar otros atributos. */
    @Override
    public void iniciar(HttpServletRequest peticion, ResultadoAutenticacion usuario, String hashCodigo) {
        HttpSession sesion = peticion.getSession(true);
        sesion.setAttribute(atributo(), new DesafioTercerFactor(usuario, hashCodigo, instante(), 0, 0));
    }
}
