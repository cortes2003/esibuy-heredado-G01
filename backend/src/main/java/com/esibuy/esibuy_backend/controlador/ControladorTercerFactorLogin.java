package com.esibuy.esibuy_backend.controlador;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.esibuy.esibuy_backend.dto.RespuestaLoginDTO;
import com.esibuy.esibuy_backend.dto.SolicitudTercerFactorLoginDTO;
import com.esibuy.esibuy_backend.seguridad.EstablecedorSesion;
import com.esibuy.esibuy_backend.servicio.ContextoPeticion;
import com.esibuy.esibuy_backend.servicio.ResolutorIpCliente;
import com.esibuy.esibuy_backend.servicio.ResultadoAutenticacion;
import com.esibuy.esibuy_backend.servicio.ServicioTercerFactor;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Tercer factor del login (HU-14): el codigo de seis cifras que se manda al correo. Publico pero con token CSRF, como el
 * login y el segundo paso: solo vale con un desafio vigente en la sesion, que crean el primer paso (cuentas sin TOTP) o el
 * segundo (cuentas con TOTP). Con el codigo correcto crea la sesion definitiva (EstablecedorSesion invalida la anterior: sin
 * fijacion de sesion) y responde igual que un login normal. El codigo vale una sola vez.
 *
 * <p>POST /api/auth/3fa/verificar: un codigo incorrecto mantiene el paso (400, errores.codigo=[CODIGO_INCORRECTO]); el quinto,
 * o un desafio ausente, caducado o ya usado, responde 401 y el usuario vuelve al inicio del login. POST /api/auth/3fa/reenviar
 * manda un codigo nuevo (429 si es pronto o se agotaron los reenvios). Errores traducidos por {@link ManejadorExcepciones}.
 * Tests: ControladorTercerFactorLoginTest (CP-3FA-40 a CP-3FA-50).
 */
@RestController
@RequestMapping("/api/auth/3fa")
public class ControladorTercerFactorLogin {

    static final String MENSAJE_FALTA_TERCER_FACTOR = "Falta el codigo que se ha enviado a tu correo";

    private final ServicioTercerFactor servicio;
    private final EstablecedorSesion establecedorSesion;
    private final ResolutorIpCliente resolutorIp;

    public ControladorTercerFactorLogin(ServicioTercerFactor servicio, EstablecedorSesion establecedorSesion,
                                        ResolutorIpCliente resolutorIp) {
        this.servicio = servicio;
        this.establecedorSesion = establecedorSesion;
        this.resolutorIp = resolutorIp;
    }

    @PostMapping(path = "/verificar", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaLoginDTO> verificar(@RequestBody SolicitudTercerFactorLoginDTO solicitud,
                                                       HttpServletRequest peticion) {
        // Un codigo en la URL acabaria en logs y en el historial: se rechaza aunque el cuerpo sea valido
        if (peticion.getParameter("codigo") != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        ResultadoAutenticacion usuario = servicio.verificar(peticion, solicitud.codigo(), contexto(peticion));
        establecedorSesion.establecer(peticion, sinPasosPendientes(usuario));
        return ResponseEntity.ok(new RespuestaLoginDTO(usuario.id(), usuario.email(), usuario.nombre(), usuario.rol(),
                usuario.avatar(), ControladorLogin.MENSAJE_LOGIN_CORRECTO));
    }

    @PostMapping("/reenviar")
    public ResponseEntity<Void> reenviar(HttpServletRequest peticion) {
        servicio.reenviar(peticion, contexto(peticion));
        return ResponseEntity.noContent().build();
    }

    /** La sesion definitiva no lleva indicadores de factores pendientes. */
    static ResultadoAutenticacion sinPasosPendientes(ResultadoAutenticacion usuario) {
        return new ResultadoAutenticacion(usuario.id(), usuario.email(), usuario.nombre(), usuario.rol(),
                usuario.avatar());
    }

    private ContextoPeticion contexto(HttpServletRequest peticion) {
        return new ContextoPeticion(resolutorIp.resolver(peticion), peticion.getHeader(HttpHeaders.USER_AGENT));
    }
}
