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

import com.esibuy.esibuy_backend.dto.SolicitudRegistroDosFactoresDTO;
import com.esibuy.esibuy_backend.servicio.ContextoPeticion;
import com.esibuy.esibuy_backend.servicio.ResolutorIpCliente;
import com.esibuy.esibuy_backend.servicio.ServicioRegistroTercerFactor;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Tercer factor del registro (POST /api/auth/registro/3fa, HU-14): manda al correo indicado un codigo de seis cifras que se
 * escribira al registrarse (campo codigoTercerFactor de POST /api/auth/registro). Publico pero con token CSRF y dentro del limite
 * de peticiones por IP del registro. Responde siempre 204 si el correo tiene formato valido, exista o no una cuenta con el: no
 * permite averiguar que correos estan registrados. Pedirlo otra vez para el mismo correo reenvia un codigo nuevo (429 si es antes
 * de un minuto o ya van tres reenvios). Errores traducidos por {@link ManejadorExcepciones}.
 * Tests: ControladorRegistroTercerFactorTest (CP-3FA-77 a CP-3FA-82).
 */
@RestController
@RequestMapping("/api/auth")
public class ControladorRegistroTercerFactor {

    private final ServicioRegistroTercerFactor servicio;
    private final ResolutorIpCliente resolutorIp;

    public ControladorRegistroTercerFactor(ServicioRegistroTercerFactor servicio, ResolutorIpCliente resolutorIp) {
        this.servicio = servicio;
        this.resolutorIp = resolutorIp;
    }

    @PostMapping(path = "/registro/3fa", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> enviar(@RequestBody SolicitudRegistroDosFactoresDTO solicitud, HttpServletRequest peticion) {
        // Un correo en la URL acabaria en logs y en el historial: se rechaza aunque el cuerpo sea valido
        if (peticion.getParameter("email") != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        ContextoPeticion contexto = new ContextoPeticion(resolutorIp.resolver(peticion),
                peticion.getHeader(HttpHeaders.USER_AGENT));
        servicio.enviar(peticion, solicitud.email(), contexto);
        return ResponseEntity.noContent().build();
    }
}
