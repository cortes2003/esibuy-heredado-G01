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

import com.esibuy.esibuy_backend.dto.EstadoConfiguracionFactoresDTO;
import com.esibuy.esibuy_backend.dto.RespuestaActivacionDosFactoresDTO;
import com.esibuy.esibuy_backend.dto.RespuestaCodigosRecuperacionDTO;
import com.esibuy.esibuy_backend.dto.RespuestaLoginDTO;
import com.esibuy.esibuy_backend.dto.RespuestaTercerFactorRequeridoDTO;
import com.esibuy.esibuy_backend.dto.SolicitudConfirmacionDosFactoresDTO;
import com.esibuy.esibuy_backend.seguridad.EstablecedorSesion;
import com.esibuy.esibuy_backend.servicio.ContextoPeticion;
import com.esibuy.esibuy_backend.servicio.ResolutorIpCliente;
import com.esibuy.esibuy_backend.servicio.ServicioConfiguracionFactores;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Configuracion forzada de factores (HU-14), POST /api/auth/configuracion-factores/**. Publica (cuelga de /api/auth) pero con
 * token CSRF y SOLO util con una configuracion pendiente en la sesion, que abre el login cuando un ADMIN o un VENDEDOR acierta la
 * contrasena sin tener todos los factores que su rol exige. Sin ella, 401 siempre con el mismo mensaje. La cuenta es la de esa
 * configuracion, nunca un parametro. Siempre es POST (y no GET) porque cuelga de /api/auth, donde solo el POST es publico.
 *
 * <p>Flujo: estado (que falta) → 2fa/activacion + 2fa/confirmar (QR y primer codigo; devuelve los codigos de recuperacion una sola
 * vez) → 3fa/enviar + 3fa/confirmar (codigo al correo; 3fa/reenviar para otro) → completar, que concede la sesion (misma respuesta
 * que un login) o, si la cuenta ya tenia el 3FA, manda el codigo del login y responde {"requiereTercerFactor": true}.
 * Errores traducidos por {@link ManejadorExcepciones}. Tests: ControladorConfiguracionFactoresTest (CP-3FA-151 a CP-3FA-165).
 */
@RestController
@RequestMapping("/api/auth/configuracion-factores")
public class ControladorConfiguracionFactores {

    private final ServicioConfiguracionFactores servicio;
    private final EstablecedorSesion establecedorSesion;
    private final ResolutorIpCliente resolutorIp;

    public ControladorConfiguracionFactores(ServicioConfiguracionFactores servicio, EstablecedorSesion establecedorSesion,
                                            ResolutorIpCliente resolutorIp) {
        this.servicio = servicio;
        this.establecedorSesion = establecedorSesion;
        this.resolutorIp = resolutorIp;
    }

    @PostMapping("/estado")
    public ResponseEntity<EstadoConfiguracionFactoresDTO> estado(HttpServletRequest peticion) {
        return ResponseEntity.ok(servicio.estado(peticion));
    }

    @PostMapping("/2fa/activacion")
    public ResponseEntity<RespuestaActivacionDosFactoresDTO> iniciarDosFactores(HttpServletRequest peticion) {
        return ResponseEntity.ok(servicio.iniciarDosFactores(peticion, contexto(peticion)));
    }

    @PostMapping(path = "/2fa/confirmar", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaCodigosRecuperacionDTO> confirmarDosFactores(
            @RequestBody SolicitudConfirmacionDosFactoresDTO solicitud, HttpServletRequest peticion) {
        rechazarCodigoEnLaUrl(peticion);
        return ResponseEntity.ok(servicio.confirmarDosFactores(peticion, solicitud.codigo(), contexto(peticion)));
    }

    @PostMapping("/3fa/enviar")
    public ResponseEntity<Void> enviarCodigoCorreo(HttpServletRequest peticion) {
        servicio.enviarCodigoCorreo(peticion, contexto(peticion));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/3fa/reenviar")
    public ResponseEntity<Void> reenviarCodigoCorreo(HttpServletRequest peticion) {
        servicio.reenviarCodigoCorreo(peticion, contexto(peticion));
        return ResponseEntity.noContent().build();
    }

    @PostMapping(path = "/3fa/confirmar", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> confirmarTercerFactor(@RequestBody SolicitudConfirmacionDosFactoresDTO solicitud,
                                                      HttpServletRequest peticion) {
        rechazarCodigoEnLaUrl(peticion);
        servicio.confirmarTercerFactor(peticion, solicitud.codigo(), contexto(peticion));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/completar")
    public ResponseEntity<Object> completar(HttpServletRequest peticion) {
        ServicioConfiguracionFactores.Completado completado = servicio.completar(peticion, contexto(peticion));
        var usuario = completado.usuario();
        if (!completado.concederSesion()) {
            return ResponseEntity.ok(new RespuestaTercerFactorRequeridoDTO(true,
                    ControladorTercerFactorLogin.MENSAJE_FALTA_TERCER_FACTOR));
        }
        establecedorSesion.establecer(peticion, usuario);
        return ResponseEntity.ok(new RespuestaLoginDTO(usuario.id(), usuario.email(), usuario.nombre(), usuario.rol(),
                usuario.avatar(), ControladorLogin.MENSAJE_LOGIN_CORRECTO));
    }

    // Un codigo en la URL acabaria en logs y en el historial: se rechaza aunque el cuerpo sea valido
    private static void rechazarCodigoEnLaUrl(HttpServletRequest peticion) {
        if (peticion.getParameter("codigo") != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }

    private ContextoPeticion contexto(HttpServletRequest peticion) {
        return new ContextoPeticion(resolutorIp.resolver(peticion), peticion.getHeader(HttpHeaders.USER_AGENT));
    }
}
