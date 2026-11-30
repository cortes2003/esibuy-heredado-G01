package com.esibuy.esibuy_backend.servicio;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

import com.esibuy.esibuy_backend.excepcion.CodigoError;
import com.esibuy.esibuy_backend.excepcion.DatosDosFactoresInvalidosException;
import com.esibuy.esibuy_backend.excepcion.DemasiadosIntentosDosFactoresException;
import com.esibuy.esibuy_backend.excepcion.SegundoFactorNoVigenteException;
import com.esibuy.esibuy_backend.seguridad.DesafioTercerFactor;
import com.esibuy.esibuy_backend.seguridad.GestorDesafioTercerFactor;

import jakarta.servlet.http.HttpServletRequest;

/*
 * Tercer factor del login (HU-14): un codigo de seis cifras, de un solo uso, que se manda al correo de la cuenta. Solo se
 * llega aqui con la contrasena (y el codigo TOTP, si la cuenta lo tiene) ya comprobados.
 *
 * El codigo se genera con SecureRandom, se envia por el mismo mecanismo que la recuperacion de contrasena (NotificadorCorreo,
 * en segundo plano: un fallo del SMTP no llega al cliente) y en la sesion solo queda su hash (GestorDesafioTercerFactor).
 * Caduca a los 10 minutos (esibuy.tercerfactor.validez), vale una sola vez, admite 5 codigos incorrectos por desafio
 * (el quinto lo descarta y devuelve al inicio del login, como en el 2FA) y se puede reenviar como mucho 3 veces y no antes de
 * un minuto desde el ultimo envio (429). Nunca se escribe el codigo en un log, en la auditoria ni en una respuesta.
 * Tests: ServicioTercerFactorTest (CP-3FA-19 a CP-3FA-36).
 */
@Service
@Primary
public class ServicioTercerFactor {

    private static final String CAMPO_CODIGO = "codigo";

    private final GestorDesafioTercerFactor gestor;
    private final GeneradorCodigoTercerFactor generador;
    private final NotificadorCorreo notificador;
    private final PlantillaCodigo plantilla;
    private final AuditoriaSeguridad auditoria;
    private final Clock reloj;
    private final Duration esperaReenvio;
    private final int maxReenvios;

    /** El correo del codigo: que texto lleva depende del uso (iniciar sesion, o confirmar un cambio en la cuenta). */
    @FunctionalInterface
    protected interface PlantillaCodigo {
        MensajeCorreo de(String destinatario, String codigo, Duration validez);
    }

    /** Cuanto hay que esperar entre un envio y otro, y cuantos reenvios se admiten. */
    protected record PoliticaReenvio(Duration espera, int maximo) {
    }

    @Autowired
    public ServicioTercerFactor(@Qualifier("gestorDesafioTercerFactor") GestorDesafioTercerFactor gestor, GeneradorCodigoTercerFactor generador,
            NotificadorCorreo notificador, PlantillasCorreo plantillas, AuditoriaSeguridad auditoria, Clock reloj,
            @Value("${esibuy.tercerfactor.espera-reenvio}") Duration esperaReenvio,
            @Value("${esibuy.tercerfactor.max-reenvios}") int maxReenvios) {
        this(gestor, generador, notificador, plantillas::codigoTercerFactor, auditoria, reloj,
                new PoliticaReenvio(esperaReenvio, maxReenvios));
    }

    protected ServicioTercerFactor(GestorDesafioTercerFactor gestor, GeneradorCodigoTercerFactor generador,
            NotificadorCorreo notificador, PlantillaCodigo plantilla, AuditoriaSeguridad auditoria, Clock reloj,
            PoliticaReenvio reenvio) {
        this.gestor = gestor;
        this.generador = generador;
        this.notificador = notificador;
        this.plantilla = plantilla;
        this.auditoria = auditoria;
        this.reloj = reloj;
        this.esperaReenvio = reenvio.espera();
        this.maxReenvios = reenvio.maximo();
    }

    /** Abre el desafio y manda el primer codigo al correo de la cuenta. */
    public void iniciar(HttpServletRequest peticion, ResultadoAutenticacion usuario, ContextoPeticion contexto) {
        String codigo = generador.nuevoCodigo();
        gestor.iniciar(peticion, usuario, generador.hash(codigo));
        enviar(usuario.email(), codigo);
        auditoria.registrarLoginTercerFactorEnviado(contexto, usuario.email(), usuario.id());
    }

    /** Manda un codigo nuevo, que invalida el anterior. 401 sin desafio vigente; 429 si es pronto o se agotaron los reenvios. */
    public void reenviar(HttpServletRequest peticion, ContextoPeticion contexto) {
        DesafioTercerFactor desafio = gestor.vigente(peticion).orElseThrow(() -> {
            auditoria.registrarLoginTercerFactorNoVigente(contexto);
            return new SegundoFactorNoVigenteException();
        });
        boolean pronto = reloj.instant().isBefore(desafio.emitidoEn().plus(esperaReenvio));
        if (pronto || desafio.reenvios() >= maxReenvios) {
            auditoria.registrarLoginTercerFactorReenvioLimitado(contexto, desafio.usuario().id());
            throw new DemasiadosIntentosDosFactoresException();
        }
        String codigo = generador.nuevoCodigo();
        gestor.sustituirCodigo(peticion, generador.hash(codigo));
        enviar(desafio.usuario().email(), codigo);
        auditoria.registrarLoginTercerFactorEnviado(contexto, desafio.usuario().email(), desafio.usuario().id());
    }

    /**
     * Comprueba el codigo. Si vale, descarta el desafio (un solo uso) y devuelve al usuario para crear la sesion. Un codigo
     * vacio es un 400 que no cuenta; uno incorrecto es un 400 con CODIGO_INCORRECTO que mantiene el paso; el quinto
     * incorrecto, o un desafio ausente, caducado o ya usado, es un 401.
     */
    public ResultadoAutenticacion verificar(HttpServletRequest peticion, String codigo, ContextoPeticion contexto) {
        if (codigo == null || codigo.isBlank()) {
            throw errorCodigo(CodigoError.OBLIGATORIO);
        }
        DesafioTercerFactor desafio = gestor.vigente(peticion).orElseThrow(() -> {
            auditoria.registrarLoginTercerFactorNoVigente(contexto);
            return new SegundoFactorNoVigenteException();
        });
        ResultadoAutenticacion usuario = desafio.usuario();
        if (generador.coincide(desafio.hashCodigo(), codigo)) {
            gestor.descartar(peticion);
            auditoria.registrarLoginTercerFactorCorrecto(contexto, usuario.email(), usuario.id());
            return usuario;
        }
        auditoria.registrarLoginTercerFactorFallido(contexto, usuario.email(), usuario.id());
        if (gestor.registrarFallo(peticion)) {
            auditoria.registrarLoginTercerFactorAgotado(contexto, usuario.email(), usuario.id());
            throw new SegundoFactorNoVigenteException();
        }
        throw errorCodigo(CodigoError.CODIGO_INCORRECTO);
    }

    private void enviar(String destinatario, String codigo) {
        Duration validez = gestor.caducidad();
        notificador.notificarDiferido(destinatario, () -> plantilla.de(destinatario, codigo, validez));
    }

    private static DatosDosFactoresInvalidosException errorCodigo(CodigoError error) {
        return new DatosDosFactoresInvalidosException(Map.of(CAMPO_CODIGO, Set.of(error)));
    }
}
