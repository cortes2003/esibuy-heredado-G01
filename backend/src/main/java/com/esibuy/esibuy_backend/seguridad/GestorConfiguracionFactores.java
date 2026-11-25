package com.esibuy.esibuy_backend.seguridad;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

import com.esibuy.esibuy_backend.servicio.ResultadoAutenticacion;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/*
 * Ciclo de vida de la configuracion forzada de factores (HU-14) en la sesion HTTP anonima, como los desafios del login: NO concede
 * nada (sin contexto de seguridad, para el resto de la aplicacion la sesion sigue siendo anonima). Caduca a los `caducidad`
 * exactos de empezar. Iniciarla descarta cualquier desafio del login de un intento anterior (2FA o 3FA), y una sesion ya
 * autenticada, de otro usuario, se invalida y no se hereda. Tests: GestorConfiguracionFactoresTest (CP-3FA-103 a CP-3FA-108).
 */
public class GestorConfiguracionFactores {

    /** Atributo de sesion con la configuracion pendiente (DesafioConfiguracionFactores). */
    public static final String ATRIBUTO_CONFIGURACION = "esibuy.sesion.configuracion-factores";

    private final Duration caducidad;
    private final Clock reloj;

    public GestorConfiguracionFactores(Duration caducidad, Clock reloj) {
        if (caducidad == null || caducidad.isZero() || caducidad.isNegative()) {
            throw new IllegalArgumentException("La caducidad debe ser una duracion positiva");
        }
        if (reloj == null) {
            throw new IllegalArgumentException("El reloj es obligatorio");
        }
        this.caducidad = caducidad;
        this.reloj = reloj;
    }

    /** Empieza la configuracion de ese usuario (sustituyendo la anterior). segundoFactorSuperado: ya paso el TOTP en el login. */
    public void iniciar(HttpServletRequest peticion, ResultadoAutenticacion usuario, boolean segundoFactorSuperado) {
        HttpSession sesion = peticion.getSession(false);
        if (sesion != null && estaAutenticada(sesion)) {
            sesion.invalidate();
            sesion = null;
        }
        if (sesion == null) {
            sesion = peticion.getSession(true);
        }
        sesion.removeAttribute(GestorDesafioSegundoFactor.ATRIBUTO_DESAFIO);
        sesion.removeAttribute(GestorDesafioTercerFactor.ATRIBUTO_DESAFIO);
        sesion.removeAttribute(GestorActivacionTercerFactor.ATRIBUTO_ACTIVACION);
        sesion.setAttribute(ATRIBUTO_CONFIGURACION,
                new DesafioConfiguracionFactores(usuario, segundoFactorSuperado, false, reloj.instant()));
        sesion.setMaxInactiveInterval((int) caducidad.toSeconds());
    }

    /** La configuracion de la sesion si la hay y no ha caducado. Si ha caducado, la elimina. No crea ninguna sesion. */
    public Optional<DesafioConfiguracionFactores> vigente(HttpServletRequest peticion) {
        HttpSession sesion = peticion.getSession(false);
        if (sesion == null || !(sesion.getAttribute(ATRIBUTO_CONFIGURACION) instanceof DesafioConfiguracionFactores desafio)) {
            return Optional.empty();
        }
        Instant limite = desafio.creadoEn().plus(caducidad);
        if (!reloj.instant().isBefore(limite)) {
            sesion.removeAttribute(ATRIBUTO_CONFIGURACION);
            return Optional.empty();
        }
        return Optional.of(desafio);
    }

    public void marcarSegundoFactorSuperado(HttpServletRequest peticion) {
        vigente(peticion).ifPresent(d -> peticion.getSession(false)
                .setAttribute(ATRIBUTO_CONFIGURACION, d.conSegundoFactorSuperado()));
    }

    public void marcarTercerFactorSuperado(HttpServletRequest peticion) {
        vigente(peticion).ifPresent(d -> peticion.getSession(false)
                .setAttribute(ATRIBUTO_CONFIGURACION, d.conTercerFactorSuperado()));
    }

    /** Elimina la configuracion. Es idempotente y no crea ninguna sesion. */
    public void descartar(HttpServletRequest peticion) {
        HttpSession sesion = peticion.getSession(false);
        if (sesion != null) {
            sesion.removeAttribute(ATRIBUTO_CONFIGURACION);
        }
    }

    private static boolean estaAutenticada(HttpSession sesion) {
        return sesion.getAttribute(EstablecedorSesion.ATRIBUTO_USUARIO) != null
                || sesion.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY) != null;
    }
}
