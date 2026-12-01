package com.esibuy.esibuy_backend.servicio;

import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import org.bson.types.ObjectId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.dao.DataAccessException;
import com.esibuy.esibuy_backend.seguridad.CifradorTarjetas;
import com.esibuy.esibuy_backend.excepcion.ServicioNoDisponibleException;

import com.esibuy.esibuy_backend.dto.MetodoPagoAltaDTO;
import com.esibuy.esibuy_backend.dto.MetodoPagoDTO;
import com.esibuy.esibuy_backend.excepcion.MetodoPagoInvalidoException;
import com.esibuy.esibuy_backend.excepcion.MetodoPagoNoEncontradoException;
import com.esibuy.esibuy_backend.modelo.MetodoPago;
import com.esibuy.esibuy_backend.repositorio.RepositorioMetodoPago;

/**
 * Metodos de pago del cliente (HU-24.x). Son "de juguete": no se comprueba que la tarjeta exista, solo que los datos
 * tengan un formato razonable y que no este caducada. HU-18 cifra el numero completo; nunca guarda CVV.
 */
@Service
public class ServicioMetodoPago {

    private static final Logger log = LoggerFactory.getLogger(ServicioMetodoPago.class);

    static final int MAXIMO_POR_CLIENTE = 10;
    private static final int LONGITUD_MAXIMA_TITULAR = 100;
    private static final String PATRON_NUMERO = "\\d{12,19}";
    private static final String PATRON_CADUCIDAD = "(0[1-9]|1[0-2])/\\d{2}";
    private static final String PATRON_CVV = "\\d{3,4}";
    private static final String PATRON_MOVIL = "[67]\\d{8}";
    private static final int LONGITUD_MAXIMA_CORREO = 254;
    private static final String PATRON_USUARIO_CORREO = "[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+";
    private static final String PATRON_ETIQUETA_DOMINIO = "[A-Za-z0-9-]+";

    private final RepositorioMetodoPago repositorio;
    private final Clock reloj;
    private final CifradorTarjetas cifrador;
    private final com.esibuy.esibuy_backend.seguridad.CifradorContactosPago contactos;

    @org.springframework.beans.factory.annotation.Autowired
    public ServicioMetodoPago(RepositorioMetodoPago repositorio, Clock reloj, CifradorTarjetas cifrador,
            com.esibuy.esibuy_backend.seguridad.CifradorContactosPago contactos) {
        this.repositorio = repositorio;
        this.reloj = reloj;
        this.cifrador = cifrador;
        this.contactos = contactos;
    }

    public ServicioMetodoPago(RepositorioMetodoPago repositorio, Clock reloj,
            CifradorTarjetas cifrador) {
        this.contactos = new com.esibuy.esibuy_backend.seguridad.CifradorContactosPago("");
        this.cifrador = cifrador;
        this.repositorio = repositorio;
        this.reloj = reloj;
    }

    // HU-24.1 Ver mis metodos de pago (del mas antiguo al mas nuevo)
    public List<MetodoPagoDTO> listar(String idCliente) {
        return repositorio.buscarPorCliente(new ObjectId(idCliente)).stream()
                .sorted(Comparator.comparing(MetodoPago::getCreadoEn, Comparator.nullsFirst(Comparator.naturalOrder())))
                .map(ServicioMetodoPago::aDTO)
                .toList();
    }

    // HU-24.2 Anadir metodo de pago
    public MetodoPagoDTO anadir(String idCliente, MetodoPagoAltaDTO datos) {
        if (datos == null) {
            throw new MetodoPagoInvalidoException("Faltan los datos del metodo de pago");
        }
        if (datos.tipo() != null && datos.tipo() != com.esibuy.esibuy_backend.modelo.TipoMetodoPago.TARJETA) {
            return anadirContacto(idCliente, datos);
        }
        if (datos.correo() != null || datos.telefono() != null) {
            throw new MetodoPagoInvalidoException("Los campos no corresponden al metodo elegido");
        }
        String titular = recortado(datos.titular());
        if (titular.isEmpty() || titular.length() > LONGITUD_MAXIMA_TITULAR) {
            throw new MetodoPagoInvalidoException("Indica el titular de la tarjeta");
        }
        // Se aceptan espacios y guiones al escribir el numero ("1234 5678 ...")
        String numero = datos.numeroTarjeta() == null ? "" : datos.numeroTarjeta().replaceAll("[\\s-]", "");
        if (!numero.matches(PATRON_NUMERO)) {
            throw new MetodoPagoInvalidoException("El numero de tarjeta debe tener entre 12 y 19 digitos");
        }
        String caducidad = recortado(datos.caducidad());
        if (!caducidad.matches(PATRON_CADUCIDAD)) {
            throw new MetodoPagoInvalidoException("La caducidad debe tener el formato MM/AA");
        }
        if (estaCaducada(caducidad)) {
            throw new MetodoPagoInvalidoException("La tarjeta esta caducada");
        }
        // El CVV se comprueba como en un pago normal, pero no se guarda nunca
        String cvv = recortado(datos.cvv());
        if (!cvv.matches(PATRON_CVV)) {
            throw new MetodoPagoInvalidoException("El CVV debe tener 3 o 4 digitos");
        }
        comprobarMaximo(idCliente);
        String ultimosDigitos = numero.substring(numero.length() - 4);
        String id = new ObjectId().toHexString();
        MetodoPago nueva = new MetodoPago(id, idCliente, titular, ultimosDigitos, caducidad, Instant.now(reloj),
                cifrador.cifrar(numero, id));
        MetodoPago guardado;
        try {
            guardado = repositorio.save(nueva);
        } catch (DataAccessException e) {
            // Mongo puede incluir el documento rechazado en la causa: no enviarlo a logs ni a la API.
            throw new ServicioNoDisponibleException(null);
        }
        log.info("Metodo de pago anadido: cliente={} ultimosDigitos={}", idCliente, ultimosDigitos);
        return aDTO(guardado);
    }

    private MetodoPagoDTO anadirContacto(String cliente, MetodoPagoAltaDTO datos) {
        if (datos.numeroTarjeta() != null || datos.cvv() != null || datos.caducidad() != null || datos.titular() != null) {
            throw new MetodoPagoInvalidoException("Los campos no corresponden al metodo elegido");
        }
        boolean paypal = datos.tipo() == com.esibuy.esibuy_backend.modelo.TipoMetodoPago.PAYPAL;
        String contacto = paypal ? correoPaypal(datos) : telefonoBizum(datos);
        String descripcion = paypal
                ? "PayPal " + contacto.charAt(0) + "***@" + contacto.charAt(contacto.indexOf('@') + 1) + "***"
                : "Bizum *** *** " + contacto.substring(6);
        comprobarMaximo(cliente);
        String id = new ObjectId().toHexString();
        MetodoPago nuevo = MetodoPago.contacto(id, cliente, datos.tipo(),
                contactos.cifrar(contacto, datos.tipo() + ":" + id), descripcion, reloj.instant());
        try {
            return aDTO(repositorio.save(nuevo));
        } catch (DataAccessException e) {
            throw new ServicioNoDisponibleException(null);
        }
    }

    private static String correoPaypal(MetodoPagoAltaDTO datos) {
        String correo = recortado(datos.correo());
        if (datos.telefono() != null || !esCorreoValido(correo)) {
            throw new MetodoPagoInvalidoException("Indica un correo PayPal valido");
        }
        return correo;
    }

    // Movil español, con o sin espacios y prefijo +34
    private static String telefonoBizum(MetodoPagoAltaDTO datos) {
        String telefono = datos.telefono() == null ? "" : datos.telefono().replace(" ", "");
        if (telefono.startsWith("+34")) {
            telefono = telefono.substring(3);
        }
        if (datos.correo() != null || !telefono.matches(PATRON_MOVIL)) {
            throw new MetodoPagoInvalidoException("Indica un movil español de nueve cifras que empiece por 6 o 7");
        }
        return telefono;
    }

    private static String recortado(String valor) {
        return valor == null ? "" : valor.trim();
    }

    private void comprobarMaximo(String idCliente) {
        if (repositorio.contarPorCliente(new ObjectId(idCliente)) >= MAXIMO_POR_CLIENTE) {
            throw new MetodoPagoInvalidoException("Como maximo puedes guardar " + MAXIMO_POR_CLIENTE + " metodos de pago");
        }
    }

    // Se comprueba por partes: una sola expresion regular para el dominio podria desbordar la pila
    private static boolean esCorreoValido(String correo) {
        int arroba = correo.indexOf('@');
        if (arroba < 0 || correo.length() > LONGITUD_MAXIMA_CORREO
                || correo.startsWith(".") || correo.contains("..") || correo.contains(".@")) {
            return false;
        }
        String[] etiquetas = correo.substring(arroba + 1).split("\\.", -1);
        return correo.substring(0, arroba).matches(PATRON_USUARIO_CORREO)
                && etiquetas.length > 1
                && Arrays.stream(etiquetas).allMatch(ServicioMetodoPago::esEtiquetaDeDominio);
    }

    private static boolean esEtiquetaDeDominio(String etiqueta) {
        return etiqueta.matches(PATRON_ETIQUETA_DOMINIO) && !etiqueta.startsWith("-") && !etiqueta.endsWith("-");
    }

    // HU-24.3 Eliminar metodo de pago (solo uno propio)
    public void eliminar(String idCliente, String idMetodoPago) {
        if (idMetodoPago == null || !ObjectId.isValid(idMetodoPago)) {
            throw new MetodoPagoNoEncontradoException();
        }
        MetodoPago metodo = repositorio.buscarDelCliente(new ObjectId(idMetodoPago), new ObjectId(idCliente))
                .orElseThrow(MetodoPagoNoEncontradoException::new);
        repositorio.delete(metodo);
        log.info("Metodo de pago eliminado: cliente={} id={}", idCliente, idMetodoPago);
    }

    /** La tarjeta vale hasta el ultimo dia del mes indicado: "10/26" sigue valiendo durante octubre entero de 2026. */
    private boolean estaCaducada(String caducidad) {
        int mes = Integer.parseInt(caducidad.substring(0, 2));
        int anio = 2000 + Integer.parseInt(caducidad.substring(3));
        return YearMonth.of(anio, mes).isBefore(YearMonth.now(reloj));
    }

    private static MetodoPagoDTO aDTO(MetodoPago metodo) {
        return new MetodoPagoDTO(metodo.getId(), metodo.getTitular(), metodo.getUltimosDigitos(), metodo.getCaducidad(), metodo.isPendienteRegistro(), metodo.getTipo(), metodo.getDescripcion());
    }
}