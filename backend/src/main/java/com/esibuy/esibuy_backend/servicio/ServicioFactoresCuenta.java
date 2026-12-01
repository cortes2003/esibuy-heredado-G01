package com.esibuy.esibuy_backend.servicio;

import java.time.Clock;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.esibuy.esibuy_backend.dto.EstadoFactoresDTO;
import com.esibuy.esibuy_backend.excepcion.CodigoError;
import com.esibuy.esibuy_backend.excepcion.DatosDosFactoresInvalidosException;
import com.esibuy.esibuy_backend.excepcion.DemasiadosIntentosDosFactoresException;
import com.esibuy.esibuy_backend.excepcion.OperacionNoPermitidaException;
import com.esibuy.esibuy_backend.excepcion.SegundoFactorNoVigenteException;
import com.esibuy.esibuy_backend.excepcion.ServicioNoDisponibleException;
import com.esibuy.esibuy_backend.excepcion.UsuarioNoEncontradoException;
import com.esibuy.esibuy_backend.modelo.EstadoUsuario;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.modelo.Usuario;
import com.esibuy.esibuy_backend.repositorio.RepositorioDosFactores;
import com.esibuy.esibuy_backend.repositorio.RepositorioTercerFactor;
import com.esibuy.esibuy_backend.repositorio.RepositorioUsuario;

import jakarta.servlet.http.HttpServletRequest;

/*
 * Factores de autenticacion de la cuenta de la sesion, desde el perfil (HU-14): consultar el estado y activar o desactivar el
 * tercer factor (codigo por correo). La cuenta es siempre la de la sesion (el controlador pasa su id).
 *
 * El 3FA se activa o se desactiva en dos pasos: (1) con la contrasena se pide un codigo, que llega al correo de la cuenta,
 * (2) con ese codigo se confirma la operacion. Asi quien tenga una sesion robada pero no la contrasena ni el correo no puede
 * quitar el 3FA. El codigo vive en el desafio de cuenta (ServicioActivacionTercerFactor), distinto del del login.
 *
 * Regla de rol, validada AQUI y no solo en la interfaz: un ADMIN o un VENDEDOR tienen el 3FA obligatorio y NO pueden
 * desactivarlo (409, y queda auditado). Desactivar marca las credenciales como cambiadas (las demas sesiones dejan de valer),
 * como hace el 2FA; el controlador renueva la sesion actual. Cada cambio avisa por correo en segundo plano.
 * Los fallos de la contrasena cuentan en el limitador del segundo factor (LimitadorDosFactores). Un fallo interno falla cerrado
 * (503) sin detalles. Tests: ServicioFactoresCuentaTest (CP-3FA-109 a CP-3FA-128).
 */
@Service
public class ServicioFactoresCuenta {

    private static final Logger log = LoggerFactory.getLogger(ServicioFactoresCuenta.class);

    private static final String CAMPO_CONTRASENA = "contrasena";

    private final RepositorioUsuario repositorioUsuario;
    private final RepositorioTercerFactor repositorioTercerFactor;
    private final RepositorioDosFactores repositorioDosFactores;
    private final PasswordEncoder codificador;
    private final LimitadorDosFactores limitador;
    private final ServicioActivacionTercerFactor codigos;
    private final NotificadorCorreo notificador;
    private final PlantillasCorreo plantillas;
    private final AuditoriaSeguridad auditoria;
    private final Clock reloj;

    @SuppressWarnings("java:S107") // Un colaborador por responsabilidad: es un servicio de orquestacion
    public ServicioFactoresCuenta(RepositorioUsuario repositorioUsuario, RepositorioTercerFactor repositorioTercerFactor,
            RepositorioDosFactores repositorioDosFactores, PasswordEncoder codificador, LimitadorDosFactores limitador,
            ServicioActivacionTercerFactor codigos, NotificadorCorreo notificador, PlantillasCorreo plantillas,
            AuditoriaSeguridad auditoria, Clock reloj) {
        this.repositorioUsuario = repositorioUsuario;
        this.repositorioTercerFactor = repositorioTercerFactor;
        this.repositorioDosFactores = repositorioDosFactores;
        this.codificador = codificador;
        this.limitador = limitador;
        this.codigos = codigos;
        this.notificador = notificador;
        this.plantillas = plantillas;
        this.auditoria = auditoria;
        this.reloj = reloj;
    }

    public EstadoFactoresDTO estado(String idUsuario) {
        Usuario usuario = cargar(idUsuario);
        Rol rol = rolDe(usuario);
        return new EstadoFactoresDTO(usuario.tieneDosFactoresActivo(), usuario.tieneTercerFactorActivo(),
                PoliticaFactores.exigeSegundoFactor(rol), PoliticaFactores.exigeTercerFactor(rol),
                PoliticaFactores.puedeDesactivarFactores(rol));
    }

    /**
     * Paso 1: con la contrasena, manda un codigo al correo de la cuenta para confirmar un cambio del 3FA. Solo tiene sentido si
     * el cambio es posible: activarlo si esta inactivo, o desactivarlo si esta activo y el rol lo permite.
     */
    public void solicitarCodigo(HttpServletRequest peticion, String idUsuario, String contrasena, ContextoPeticion contexto) {
        String clave = Normalizador.contrasena(contrasena);
        if (clave == null || clave.isBlank()) {
            throw errores(CAMPO_CONTRASENA, CodigoError.OBLIGATORIO);
        }
        comprobarLimite(idUsuario, contexto);
        Usuario usuario = cargar(idUsuario);
        if (usuario.tieneTercerFactorActivo()) {
            exigirQuePuedeDesactivar(usuario, contexto);
        }
        comprobarContrasena(usuario, clave, contexto);
        codigos.iniciar(peticion, resultadoDe(usuario), contexto);
    }

    /** Paso 2 para activar: el codigo del correo confirma la operacion y el 3FA queda activo. */
    public void activar(HttpServletRequest peticion, String idUsuario, String codigo, ContextoPeticion contexto) {
        Usuario usuario = cargar(idUsuario);
        if (usuario.tieneTercerFactorActivo()) {
            throw new OperacionNoPermitidaException();
        }
        verificarCodigo(peticion, usuario, codigo, contexto);
        boolean activado = protegido(() -> repositorioTercerFactor.activar(idUsuario, reloj.instant()));
        if (!activado) {
            throw new OperacionNoPermitidaException();
        }
        auditoria.registrarTercerFactorActivado(contexto, usuario.getEmail(), idUsuario);
        avisar(() -> plantillas.tercerFactorActivado(usuario.getEmail()));
    }

    /** Paso 2 para desactivar: solo si el rol no lo exige. El codigo del correo confirma; las demas sesiones dejan de valer. */
    public void desactivar(HttpServletRequest peticion, String idUsuario, String codigo, ContextoPeticion contexto) {
        Usuario usuario = cargar(idUsuario);
        if (!usuario.tieneTercerFactorActivo()) {
            throw new OperacionNoPermitidaException();
        }
        exigirQuePuedeDesactivar(usuario, contexto);
        verificarCodigo(peticion, usuario, codigo, contexto);
        boolean desactivado = protegido(() -> repositorioTercerFactor.desactivar(idUsuario));
        if (!desactivado) {
            throw new OperacionNoPermitidaException();
        }
        protegido(() -> repositorioDosFactores.marcarCredencialesCambiadas(idUsuario, reloj.instant().minusMillis(1)));
        limitador.registrarExito(idUsuario);
        auditoria.registrarTercerFactorDesactivado(contexto, usuario.getEmail(), idUsuario);
        avisar(() -> plantillas.tercerFactorDesactivado(usuario.getEmail()));
    }

    /** Un codigo nuevo para el cambio en curso (mismas reglas de espera y tope que en el login). */
    public void reenviarCodigo(HttpServletRequest peticion, ContextoPeticion contexto) {
        codigos.reenviar(peticion, contexto);
    }

    // ------------------------------------------------------------------ auxiliares

    private void exigirQuePuedeDesactivar(Usuario usuario, ContextoPeticion contexto) {
        if (!PoliticaFactores.puedeDesactivarFactores(rolDe(usuario))) {
            auditoria.registrarTercerFactorOperacionRechazada(contexto, usuario.getId(), "ROL_OBLIGATORIO");
            throw new OperacionNoPermitidaException();
        }
    }

    // El codigo debe ser del desafio de esta misma cuenta; si vale, se consume (un solo uso).
    private void verificarCodigo(HttpServletRequest peticion, Usuario usuario, String codigo, ContextoPeticion contexto) {
        ResultadoAutenticacion confirmado = codigos.verificar(peticion, codigo, contexto);
        if (!usuario.getId().equals(confirmado.id())) {
            throw new SegundoFactorNoVigenteException();
        }
    }

    private void comprobarLimite(String idUsuario, ContextoPeticion contexto) {
        if (!limitador.permitido(idUsuario, contexto.ip())) {
            auditoria.registrarDosFactoresLimitado(contexto, idUsuario);
            throw new DemasiadosIntentosDosFactoresException();
        }
    }

    private void comprobarContrasena(Usuario usuario, String clave, ContextoPeticion contexto) {
        if (!protegido(() -> codificador.matches(clave, usuario.getPasswordHash()))) {
            limitador.registrarFallo(usuario.getId(), contexto.ip());
            auditoria.registrarDosFactoresFallido(contexto, usuario.getEmail(), usuario.getId(),
                    MotivoFalloDosFactores.CONTRASENA_INCORRECTA);
            throw errores(CAMPO_CONTRASENA, CodigoError.CONTRASENA_INCORRECTA);
        }
    }

    private Usuario cargar(String idUsuario) {
        Usuario usuario = protegido(() -> repositorioUsuario.findById(idUsuario)).orElseThrow(UsuarioNoEncontradoException::new);
        if (usuario.getEstado() != EstadoUsuario.ACTIVO) {
            throw new UsuarioNoEncontradoException();
        }
        return usuario;
    }

    private static Rol rolDe(Usuario usuario) {
        return usuario.getRoles() == null || usuario.getRoles().size() != 1 ? null : usuario.getRoles().get(0);
    }

    private static ResultadoAutenticacion resultadoDe(Usuario usuario) {
        return new ResultadoAutenticacion(usuario.getId(), usuario.getEmail(), usuario.getPerfil().getNombre(),
                usuario.getRoles().get(0), usuario.getPerfil().getAvatarUrl());
    }

    // El aviso no puede hacer fallar una operacion que ya se ha aplicado.
    private void avisar(java.util.function.Supplier<MensajeCorreo> mensaje) {
        try {
            notificador.notificar(mensaje.get());
        } catch (RuntimeException e) {
            log.warn("No se pudo preparar el aviso por correo del tercer factor: {}", e.getClass().getSimpleName());
        }
    }

    private static DatosDosFactoresInvalidosException errores(String campo, CodigoError codigo) {
        return new DatosDosFactoresInvalidosException(Map.of(campo, Set.of(codigo)));
    }

    // Ejecuta una operacion de la que depende el servicio; si falla, falla cerrado sin detalles.
    private <T> T protegido(java.util.function.Supplier<T> operacion) {
        try {
            return operacion.get();
        } catch (RuntimeException e) {
            log.error("Fallo interno en una operacion del tercer factor: {}", e.getClass().getSimpleName());
            throw new ServicioNoDisponibleException(null);
        }
    }
}
