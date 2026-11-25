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
 * Ciclo de vida del desafio pendiente del tercer factor (codigo por correo, HU-14). Como el del segundo factor
 * (GestorDesafioSegundoFactor), vive en la sesion HTTP anonima y NO concede nada: sin contexto de seguridad, para el resto de
 * la aplicacion la sesion sigue siendo anonima. Solo guarda el hash del codigo.
 *
 * Cada codigo caduca a los `caducidad` exactos de emitirse (un reenvio lo sustituye y reinicia el plazo; los fallos no lo
 * alargan). Se descarta al llegar al maximo de codigos incorrectos, que cuentan juntos aunque se reenvie el codigo, para que
 * pedir otro no devuelva los intentos. Iniciar el desafio elimina el del segundo factor: el paso anterior ya esta superado.
 * Tests: GestorDesafioTercerFactorTest (CP-3FA-09 a CP-3FA-18).
 */
public class GestorDesafioTercerFactor {

    /** Atributo de sesion con el desafio pendiente (DesafioTercerFactor). */
    public static final String ATRIBUTO_DESAFIO = "esibuy.sesion.desafio3fa";

    private final Duration caducidad;
    private final int maxIntentos;
    private final Clock reloj;

    public GestorDesafioTercerFactor(Duration caducidad, int maxIntentos, Clock reloj) {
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

    /** El instante actual segun el reloj del gestor (lo usa la variante de cuenta). */
    protected java.time.Instant instante() {
        return reloj.instant();
    }

    /** La sesion del login (anonima) caduca con el codigo; la variante de cuenta no toca la caducidad de una sesion autenticada. */
    protected void ajustarInactividad(jakarta.servlet.http.HttpSession sesion) {
        sesion.setMaxInactiveInterval((int) caducidad.toSeconds());
    }

    /** Atributo de sesion donde vive el desafio; la variante de cuenta (GestorActivacionTercerFactor) usa otro. */
    protected String atributo() {
        return ATRIBUTO_DESAFIO;
    }

    /** Guarda un desafio nuevo para ese usuario (sustituyendo el anterior) sin conceder sesion. */
    public void iniciar(HttpServletRequest peticion, ResultadoAutenticacion usuario, String hashCodigo) {
        HttpSession sesion = peticion.getSession(false);
        if (sesion != null && estaAutenticada(sesion)) {
            sesion.invalidate();
            sesion = null;
        }
        if (sesion == null) {
            sesion = peticion.getSession(true);
        }
        sesion.removeAttribute(GestorDesafioSegundoFactor.ATRIBUTO_DESAFIO);
        sesion.setAttribute(atributo(), new DesafioTercerFactor(usuario, hashCodigo, reloj.instant(), 0, 0));
        ajustarInactividad(sesion);
    }

    /** El desafio de la sesion si lo hay y su codigo no ha caducado. Si ha caducado, lo elimina. No crea sesion. */
    public Optional<DesafioTercerFactor> vigente(HttpServletRequest peticion) {
        HttpSession sesion = peticion.getSession(false);
        if (sesion == null || !(sesion.getAttribute(atributo()) instanceof DesafioTercerFactor desafio)) {
            return Optional.empty();
        }
        Instant limite = desafio.emitidoEn().plus(caducidad);
        if (!reloj.instant().isBefore(limite)) {
            sesion.removeAttribute(atributo());
            return Optional.empty();
        }
        return Optional.of(desafio);
    }

    /** Suma un codigo incorrecto. @return true si con este se agota el desafio (y se descarta). */
    public boolean registrarFallo(HttpServletRequest peticion) {
        Optional<DesafioTercerFactor> vigente = vigente(peticion);
        if (vigente.isEmpty()) {
            return false;
        }
        DesafioTercerFactor conFallo = vigente.get().conUnFallo();
        HttpSession sesion = peticion.getSession(false);
        if (conFallo.intentosFallidos() >= maxIntentos) {
            sesion.removeAttribute(atributo());
            return true;
        }
        sesion.setAttribute(atributo(), conFallo);
        return false;
    }

    /** Sustituye el codigo (reenvio): reinicia la caducidad y cuenta un reenvio. Sin desafio vigente no hace nada. */
    public void sustituirCodigo(HttpServletRequest peticion, String nuevoHash) {
        vigente(peticion).ifPresent(desafio -> {
            HttpSession sesion = peticion.getSession(false);
            sesion.setAttribute(atributo(), desafio.conCodigoNuevo(nuevoHash, reloj.instant()));
            ajustarInactividad(sesion);
        });
    }

    /** Elimina el desafio. Es idempotente y no crea ninguna sesion. */
    public void descartar(HttpServletRequest peticion) {
        HttpSession sesion = peticion.getSession(false);
        if (sesion != null) {
            sesion.removeAttribute(atributo());
        }
    }

    private static boolean estaAutenticada(HttpSession sesion) {
        return sesion.getAttribute(EstablecedorSesion.ATRIBUTO_USUARIO) != null
                || sesion.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY) != null;
    }
}
