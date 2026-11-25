package com.esibuy.esibuy_backend.servicio;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.esibuy.esibuy_backend.excepcion.CodigoError;
import com.esibuy.esibuy_backend.excepcion.DatosRegistroInvalidosException;
import com.esibuy.esibuy_backend.excepcion.DemasiadosIntentosDosFactoresException;
import com.esibuy.esibuy_backend.seguridad.GestorRegistroTercerFactor;
import com.esibuy.esibuy_backend.seguridad.PendienteRegistroTercerFactor;

import jakarta.servlet.http.HttpServletRequest;

/*
 * Tercer factor (codigo por correo) en el registro (HU-14). Antes de crear la cuenta se manda un codigo de seis cifras al
 * correo que la persona ha escrito, y al registrarse lo escribe: asi el correo queda verificado y la cuenta nace con el 3FA
 * activo. Es obligatorio para vendedores y opcional para clientes (que lo piden desde el formulario).
 *
 * enviar no mira si el correo ya tiene cuenta: la respuesta es la misma exista o no (sin enumeracion de correos). Reutiliza el
 * mismo mecanismo de correo que la recuperacion de contrasena (NotificadorCorreo, en segundo plano). El codigo caduca a los
 * 10 minutos, vale una sola vez, admite 5 codigos incorrectos, se puede reenviar 3 veces y no antes de un minuto (429).
 * Ademas el filtro del registro limita las peticiones por IP en /api/auth/registro/**. El codigo solo se guarda como hash en la
 * sesion y nunca va a un log. verificar NO lo consume: lo descarta el controlador cuando la cuenta ya se ha creado, para que
 * un error corregible (formato, correo repetido...) no obligue a pedir otro codigo.
 * Tests: ServicioRegistroTercerFactorTest (CP-3FA-62 a CP-3FA-76).
 */
@Service
public class ServicioRegistroTercerFactor {

    static final String CAMPO_EMAIL = "email";
    static final String CAMPO_CODIGO = "codigoTercerFactor";

    private final GestorRegistroTercerFactor gestor;
    private final GeneradorCodigoTercerFactor generador;
    private final NotificadorCorreo notificador;
    private final PlantillasCorreo plantillas;
    private final AuditoriaSeguridad auditoria;
    private final Clock reloj;
    private final Duration esperaReenvio;
    private final int maxReenvios;

    public ServicioRegistroTercerFactor(GestorRegistroTercerFactor gestor, GeneradorCodigoTercerFactor generador,
            NotificadorCorreo notificador, PlantillasCorreo plantillas, AuditoriaSeguridad auditoria, Clock reloj,
            @Value("${esibuy.tercerfactor.espera-reenvio}") Duration esperaReenvio,
            @Value("${esibuy.tercerfactor.max-reenvios}") int maxReenvios) {
        this.gestor = gestor;
        this.generador = generador;
        this.notificador = notificador;
        this.plantillas = plantillas;
        this.auditoria = auditoria;
        this.reloj = reloj;
        this.esperaReenvio = esperaReenvio;
        this.maxReenvios = maxReenvios;
    }

    /** Manda un codigo al correo (o uno nuevo si ya habia uno para ese mismo correo). 400 si el correo no tiene formato. */
    public void enviar(HttpServletRequest peticion, String emailEscrito, ContextoPeticion contexto) {
        String email = Normalizador.email(emailEscrito);
        ErroresValidacion errores = new ErroresValidacion();
        ReglasCampos.validarEmail(CAMPO_EMAIL, email, errores);
        errores.lanzarSiHay();

        PendienteRegistroTercerFactor previo = gestor.vigente(peticion).filter(p -> p.esDe(email)).orElse(null);
        String codigo = generador.nuevoCodigo();
        if (previo == null) {
            gestor.iniciar(peticion, email, generador.hash(codigo));
        } else {
            boolean pronto = reloj.instant().isBefore(previo.emitidoEn().plus(esperaReenvio));
            if (pronto || previo.reenvios() >= maxReenvios) {
                auditoria.registrarRegistroTercerFactorLimitado(contexto, email);
                throw new DemasiadosIntentosDosFactoresException();
            }
            gestor.sustituirCodigo(peticion, generador.hash(codigo));
        }
        Duration validez = gestor.caducidad();
        notificador.notificarDiferido(email, () -> plantillas.codigoTercerFactorRegistro(email, codigo, validez));
        auditoria.registrarRegistroTercerFactorEnviado(contexto, email);
    }

    /**
     * Comprueba el codigo del registro contra el que se mando a ese correo.
     *
     * @return true si el codigo era correcto (la cuenta debe nacer con el 3FA activo); false si no se envio ninguno y no es
     *         obligatorio.
     * @throws DatosRegistroInvalidosException con codigoTercerFactor = OBLIGATORIO (falta y es obligatorio),
     *         ACTIVACION_NO_VIGENTE (no hay codigo vigente para ese correo, o se agotaron los intentos) o CODIGO_INCORRECTO.
     */
    public boolean verificar(HttpServletRequest peticion, String emailEscrito, String codigo, boolean obligatorio,
            ContextoPeticion contexto) {
        String email = Normalizador.email(emailEscrito);
        String escrito = Normalizador.texto(codigo);
        if (escrito == null) {
            if (obligatorio) {
                throw error(CodigoError.OBLIGATORIO);
            }
            return false;
        }
        PendienteRegistroTercerFactor pendiente = gestor.vigente(peticion).filter(p -> p.esDe(email)).orElse(null);
        if (pendiente == null) {
            auditoria.registrarRegistroTercerFactorFallido(contexto, email);
            throw error(CodigoError.ACTIVACION_NO_VIGENTE);
        }
        if (generador.coincide(pendiente.hashCodigo(), escrito)) {
            return true;
        }
        auditoria.registrarRegistroTercerFactorFallido(contexto, email);
        if (gestor.registrarFallo(peticion)) {
            throw error(CodigoError.ACTIVACION_NO_VIGENTE);
        }
        throw error(CodigoError.CODIGO_INCORRECTO);
    }

    /** Descarta el codigo (cuenta creada). */
    public void descartar(HttpServletRequest peticion) {
        gestor.descartar(peticion);
    }

    private static DatosRegistroInvalidosException error(CodigoError codigo) {
        return new DatosRegistroInvalidosException(Map.of(CAMPO_CODIGO, Set.of(codigo)));
    }
}
