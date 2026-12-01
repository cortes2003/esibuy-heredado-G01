package com.esibuy.esibuy_backend.servicio;

import java.time.Clock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.esibuy.esibuy_backend.dto.EstadoConfiguracionFactoresDTO;
import com.esibuy.esibuy_backend.dto.RespuestaActivacionDosFactoresDTO;
import com.esibuy.esibuy_backend.dto.RespuestaCodigosRecuperacionDTO;
import com.esibuy.esibuy_backend.excepcion.OperacionNoPermitidaException;
import com.esibuy.esibuy_backend.excepcion.SegundoFactorNoVigenteException;
import com.esibuy.esibuy_backend.excepcion.ServicioNoDisponibleException;
import com.esibuy.esibuy_backend.modelo.EstadoUsuario;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.modelo.Usuario;
import com.esibuy.esibuy_backend.repositorio.RepositorioTercerFactor;
import com.esibuy.esibuy_backend.repositorio.RepositorioUsuario;
import com.esibuy.esibuy_backend.seguridad.DesafioConfiguracionFactores;
import com.esibuy.esibuy_backend.seguridad.GestorConfiguracionFactores;

import jakarta.servlet.http.HttpServletRequest;

/*
 * Configuracion forzada de factores antes de dar sesion (HU-14). Un ADMIN o un VENDEDOR que acierta la contrasena (y el codigo
 * de su aplicacion, si ya tiene el 2FA) pero no tiene todos los factores que su rol exige NO obtiene sesion: el login abre una
 * configuracion pendiente en su sesion anonima (GestorConfiguracionFactores) y SOLO con ella pueden usarse estas operaciones.
 * Hasta completarla, el resto de la API le responde como a un anonimo (401).
 *
 * La cuenta es siempre la de la configuracion de la sesion, nunca un parametro. Cada operacion vuelve a cargar la cuenta (debe
 * seguir ACTIVA; si no, se descarta lo pendiente y es un 401) y solo deja configurar lo que de verdad falta (409 si no). Pasos:
 *  - 2FA: pide el QR y confirma con el primer codigo (ServicioDosFactores, con sus limites y auditoria). Devuelve los codigos de
 *    recuperacion una sola vez.
 *  - 3FA: manda un codigo al correo de la cuenta y lo confirma (ServicioActivacionTercerFactor): eso prueba que el correo es
 *    suyo y activa el factor.
 *  - completar: comprueba en la base de datos que ya tiene TODOS los factores obligatorios. Si la cuenta tiene el 3FA activo y
 *    no lo ha superado en esta configuracion (porque ya lo tenia), manda el codigo del login y la sesion se dara con el,
 *    si no, se da la sesion. Asi nadie entra con menos factores de los que su cuenta tiene: ni el TOTP ni el correo se saltan.
 * Tests: ServicioConfiguracionFactoresTest (CP-3FA-129 a CP-3FA-150).
 */
@Service
public class ServicioConfiguracionFactores {

    private static final Logger log = LoggerFactory.getLogger(ServicioConfiguracionFactores.class);

    /** Resultado de completar: o se concede la sesion, o falta el codigo del correo del login. */
    public record Completado(boolean concederSesion, ResultadoAutenticacion usuario) {
    }

    private final GestorConfiguracionFactores gestor;
    private final RepositorioUsuario repositorioUsuario;
    private final RepositorioTercerFactor repositorioTercerFactor;
    private final ServicioDosFactores dosFactores;
    private final ServicioActivacionTercerFactor codigosDeActivacion;
    private final ServicioTercerFactor codigosDeLogin;
    private final NotificadorCorreo notificador;
    private final PlantillasCorreo plantillas;
    private final AuditoriaSeguridad auditoria;
    private final Clock reloj;

    @SuppressWarnings("java:S107") // Un colaborador por responsabilidad: es un servicio de orquestacion
    public ServicioConfiguracionFactores(GestorConfiguracionFactores gestor, RepositorioUsuario repositorioUsuario,
            RepositorioTercerFactor repositorioTercerFactor, ServicioDosFactores dosFactores,
            ServicioActivacionTercerFactor codigosDeActivacion, ServicioTercerFactor codigosDeLogin,
            NotificadorCorreo notificador, PlantillasCorreo plantillas, AuditoriaSeguridad auditoria, Clock reloj) {
        this.gestor = gestor;
        this.repositorioUsuario = repositorioUsuario;
        this.repositorioTercerFactor = repositorioTercerFactor;
        this.dosFactores = dosFactores;
        this.codigosDeActivacion = codigosDeActivacion;
        this.codigosDeLogin = codigosDeLogin;
        this.notificador = notificador;
        this.plantillas = plantillas;
        this.auditoria = auditoria;
        this.reloj = reloj;
    }

    public EstadoConfiguracionFactoresDTO estado(HttpServletRequest peticion) {
        Usuario usuario = cuentaDe(peticion, vigente(peticion));
        return new EstadoConfiguracionFactoresDTO(faltaDosFactores(usuario), faltaTercerFactor(usuario));
    }

    /** Pide el QR del 2FA. Solo si la cuenta lo necesita. */
    public RespuestaActivacionDosFactoresDTO iniciarDosFactores(HttpServletRequest peticion, ContextoPeticion contexto) {
        Usuario usuario = cuentaDe(peticion, vigente(peticion));
        if (!faltaDosFactores(usuario)) {
            throw new OperacionNoPermitidaException();
        }
        return dosFactores.iniciarActivacionVerificada(usuario.getId(), contexto);
    }

    /** Confirma el 2FA con el primer codigo. Devuelve los codigos de recuperacion, una sola vez. */
    public RespuestaCodigosRecuperacionDTO confirmarDosFactores(HttpServletRequest peticion, String codigo,
            ContextoPeticion contexto) {
        Usuario usuario = cuentaDe(peticion, vigente(peticion));
        if (!faltaDosFactores(usuario)) {
            throw new OperacionNoPermitidaException();
        }
        RespuestaCodigosRecuperacionDTO codigos = dosFactores.confirmarActivacion(usuario.getId(), codigo, contexto);
        gestor.marcarSegundoFactorSuperado(peticion);
        return codigos;
    }

    /** Manda al correo de la cuenta el codigo que activa el 3FA. */
    public void enviarCodigoCorreo(HttpServletRequest peticion, ContextoPeticion contexto) {
        Usuario usuario = cuentaDe(peticion, vigente(peticion));
        if (!faltaTercerFactor(usuario)) {
            throw new OperacionNoPermitidaException();
        }
        codigosDeActivacion.iniciar(peticion, resultadoDe(usuario), contexto);
    }

    public void reenviarCodigoCorreo(HttpServletRequest peticion, ContextoPeticion contexto) {
        Usuario usuario = cuentaDe(peticion, vigente(peticion));
        if (!faltaTercerFactor(usuario)) {
            throw new OperacionNoPermitidaException();
        }
        codigosDeActivacion.reenviar(peticion, contexto);
    }

    /** Confirma el codigo del correo: prueba que el correo es de la cuenta y deja el 3FA activo. */
    public void confirmarTercerFactor(HttpServletRequest peticion, String codigo, ContextoPeticion contexto) {
        Usuario usuario = cuentaDe(peticion, vigente(peticion));
        if (!faltaTercerFactor(usuario)) {
            throw new OperacionNoPermitidaException();
        }
        ResultadoAutenticacion confirmado = codigosDeActivacion.verificar(peticion, codigo, contexto);
        if (!usuario.getId().equals(confirmado.id())) {
            throw new SegundoFactorNoVigenteException();
        }
        if (!Boolean.TRUE.equals(protegido(() -> repositorioTercerFactor.activar(usuario.getId(), reloj.instant())))) {
            throw new OperacionNoPermitidaException();
        }
        gestor.marcarTercerFactorSuperado(peticion);
        auditoria.registrarTercerFactorActivado(contexto, usuario.getEmail(), usuario.getId());
        avisar(() -> plantillas.tercerFactorActivado(usuario.getEmail()));
    }

    /** Termina la configuracion: con todos los factores obligatorios en la base de datos, da la sesion o pide el codigo del login. */
    public Completado completar(HttpServletRequest peticion, ContextoPeticion contexto) {
        DesafioConfiguracionFactores configuracion = vigente(peticion);
        Usuario usuario = cuentaDe(peticion, configuracion);
        if (faltaDosFactores(usuario) || faltaTercerFactor(usuario)) {
            throw new OperacionNoPermitidaException();
        }
        // Un 2FA que ya existia debio superarse en el login; si no, no se da sesion
        if (usuario.tieneDosFactoresActivo() && !configuracion.segundoFactorSuperado()) {
            gestor.descartar(peticion);
            throw new SegundoFactorNoVigenteException();
        }
        gestor.descartar(peticion);
        ResultadoAutenticacion resultado = resultadoDe(usuario);
        if (usuario.tieneTercerFactorActivo() && !configuracion.tercerFactorSuperado()) {
            // Ya tenia el 3FA: se le pide el codigo del login, como a cualquiera
            codigosDeLogin.iniciar(peticion, resultado, contexto);
            return new Completado(false, resultado);
        }
        auditoria.registrarConfiguracionFactoresCompletada(contexto, usuario.getEmail(), usuario.getId());
        return new Completado(true, resultado);
    }

    // ------------------------------------------------------------------ auxiliares

    private DesafioConfiguracionFactores vigente(HttpServletRequest peticion) {
        return gestor.vigente(peticion).orElseThrow(SegundoFactorNoVigenteException::new);
    }

    // La cuenta debe existir, estar ACTIVA y ser de un rol que exige factores; si no, se descarta lo pendiente (401)
    private Usuario cuentaDe(HttpServletRequest peticion, DesafioConfiguracionFactores configuracion) {
        Usuario usuario = protegido(() -> repositorioUsuario.findById(configuracion.usuario().id())).orElse(null);
        if (usuario == null || usuario.getEstado() != EstadoUsuario.ACTIVO || rolDe(usuario) == null) {
            gestor.descartar(peticion);
            throw new SegundoFactorNoVigenteException();
        }
        return usuario;
    }

    private static boolean faltaDosFactores(Usuario usuario) {
        return PoliticaFactores.exigeSegundoFactor(rolDe(usuario)) && !usuario.tieneDosFactoresActivo();
    }

    private static boolean faltaTercerFactor(Usuario usuario) {
        return PoliticaFactores.exigeTercerFactor(rolDe(usuario)) && !usuario.tieneTercerFactorActivo();
    }

    private static Rol rolDe(Usuario usuario) {
        return usuario.getRoles() == null || usuario.getRoles().size() != 1 ? null : usuario.getRoles().get(0);
    }

    private static ResultadoAutenticacion resultadoDe(Usuario usuario) {
        return new ResultadoAutenticacion(usuario.getId(), usuario.getEmail(), usuario.getPerfil().getNombre(),
                usuario.getRoles().get(0), usuario.getPerfil().getAvatarUrl());
    }

    private void avisar(java.util.function.Supplier<MensajeCorreo> mensaje) {
        try {
            notificador.notificar(mensaje.get());
        } catch (RuntimeException e) {
            log.warn("No se pudo preparar el aviso por correo del tercer factor: {}", e.getClass().getSimpleName());
        }
    }

    private <T> T protegido(java.util.function.Supplier<T> operacion) {
        try {
            return operacion.get();
        } catch (RuntimeException e) {
            log.error("Fallo interno en la configuracion de factores: {}", e.getClass().getSimpleName());
            throw new ServicioNoDisponibleException(null);
        }
    }
}
