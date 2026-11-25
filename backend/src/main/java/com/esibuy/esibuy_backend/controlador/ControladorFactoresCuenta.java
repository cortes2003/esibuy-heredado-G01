package com.esibuy.esibuy_backend.controlador;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.esibuy.esibuy_backend.dto.EstadoFactoresDTO;
import com.esibuy.esibuy_backend.dto.SolicitudActivacionDosFactoresDTO;
import com.esibuy.esibuy_backend.dto.SolicitudConfirmacionDosFactoresDTO;
import com.esibuy.esibuy_backend.seguridad.EstablecedorSesion;
import com.esibuy.esibuy_backend.servicio.ContextoPeticion;
import com.esibuy.esibuy_backend.servicio.ResolutorIpCliente;
import com.esibuy.esibuy_backend.servicio.ResultadoAutenticacion;
import com.esibuy.esibuy_backend.servicio.ServicioFactoresCuenta;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * Factores de autenticacion de la cuenta de la sesion, desde el perfil (HU-14): GET /api/factores (estado del 2FA y el 3FA, si el
 * rol los exige y si puede desactivarlos) y el tercer factor en /api/3fa: codigo (con la contrasena, manda el codigo al correo),
 * activar y desactivar (con ese codigo) y reenviar. Exigen sesion (401 sin ella) y token CSRF. La cuenta es siempre la de la sesion
 * (el principal es su id): nunca se recibe por parametro, asi que nadie puede tocar los factores de otro. El rol se vuelve a
 * comprobar en el servidor: un ADMIN o un VENDEDOR no pueden desactivarlos (409) aunque la interfaz no les muestre el boton.
 * Tras desactivar, la sesion se renueva: las demas sesiones de la cuenta dejan de valer y esta, que empieza justo despues, sigue.
 * Los errores los traduce {@link ManejadorExcepciones}. Tests: ControladorFactoresCuentaTest (CP-3FA-166 a CP-3FA-178).
 */
@RestController
public class ControladorFactoresCuenta {

    private final ServicioFactoresCuenta servicio;
    private final EstablecedorSesion establecedorSesion;
    private final ResolutorIpCliente resolutorIp;

    public ControladorFactoresCuenta(ServicioFactoresCuenta servicio, EstablecedorSesion establecedorSesion,
                                     ResolutorIpCliente resolutorIp) {
        this.servicio = servicio;
        this.establecedorSesion = establecedorSesion;
        this.resolutorIp = resolutorIp;
    }

    @GetMapping("/api/factores")
    public ResponseEntity<EstadoFactoresDTO> estado(Authentication autenticacion) {
        return ResponseEntity.ok(servicio.estado(autenticacion.getName()));
    }

    // Paso 1: con la contrasena, manda al correo de la cuenta el codigo que confirmara el cambio
    @PostMapping(path = "/api/3fa/codigo", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> solicitarCodigo(@RequestBody SolicitudActivacionDosFactoresDTO solicitud,
                                                Authentication autenticacion, HttpServletRequest peticion) {
        rechazarDatosEnLaUrl(peticion);
        servicio.solicitarCodigo(peticion, autenticacion.getName(), solicitud.contrasena(), contexto(peticion));
        return ResponseEntity.noContent().build();
    }

    @PostMapping(path = "/api/3fa/activar", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> activar(@RequestBody SolicitudConfirmacionDosFactoresDTO solicitud,
                                        Authentication autenticacion, HttpServletRequest peticion) {
        rechazarDatosEnLaUrl(peticion);
        servicio.activar(peticion, autenticacion.getName(), solicitud.codigo(), contexto(peticion));
        return ResponseEntity.noContent().build();
    }

    @PostMapping(path = "/api/3fa/desactivar", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> desactivar(@RequestBody SolicitudConfirmacionDosFactoresDTO solicitud,
                                           Authentication autenticacion, HttpServletRequest peticion) {
        rechazarDatosEnLaUrl(peticion);
        servicio.desactivar(peticion, autenticacion.getName(), solicitud.codigo(), contexto(peticion));
        renovarSesion(peticion);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/3fa/reenviar")
    public ResponseEntity<Void> reenviar(HttpServletRequest peticion) {
        servicio.reenviarCodigo(peticion, contexto(peticion));
        return ResponseEntity.noContent().build();
    }

    // Una contrasena o un codigo en la URL acabarian en logs y en el historial: se rechaza aunque el cuerpo sea valido
    private static void rechazarDatosEnLaUrl(HttpServletRequest peticion) {
        if (peticion.getParameter("contrasena") != null || peticion.getParameter("codigo") != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }

    private ContextoPeticion contexto(HttpServletRequest peticion) {
        return new ContextoPeticion(resolutorIp.resolver(peticion), peticion.getHeader(HttpHeaders.USER_AGENT));
    }

    // Invalida la sesion actual y crea otra con el mismo usuario: nuevo identificador tras un cambio de seguridad.
    private void renovarSesion(HttpServletRequest peticion) {
        HttpSession sesion = peticion.getSession(false);
        if (sesion != null && sesion.getAttribute(EstablecedorSesion.ATRIBUTO_USUARIO) instanceof ResultadoAutenticacion usuario) {
            establecedorSesion.establecer(peticion, usuario);
        }
    }
}
