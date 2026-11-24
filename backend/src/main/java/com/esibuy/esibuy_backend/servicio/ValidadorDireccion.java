package com.esibuy.esibuy_backend.servicio;

import java.util.regex.Pattern;

import com.esibuy.esibuy_backend.dto.SolicitudDireccionDTO;
import com.esibuy.esibuy_backend.excepcion.CodigoError;
import com.esibuy.esibuy_backend.excepcion.DatosDireccionInvalidosException;

/**
 * Reglas de los campos de una direccion (HU-15, CP-DIR). El servidor siempre valida, aunque el formulario ya lo haga.
 * Devuelve todos los errores a la vez, por campo y con codigo. Los valores se comprueban sin espacios en los extremos.
 * <ul>
 *   <li>Calle: letras (con tilde, ñ, ü), numeros, espacios y . , ' ’ - / º ª; al menos una letra.</li>
 *   <li>Ciudad, provincia y destinatario: letras, espacios y . , ' ’ -; sin numeros.</li>
 * </ul>
 */
final class ValidadorDireccion {

    static final int LONGITUD_DESTINATARIO = 100;
    static final int LONGITUD_CALLE = 100;
    static final int LONGITUD_CIUDAD = 80;
    static final int LONGITUD_PROVINCIA = 80;

    private static final Pattern TIENE_LETRA = Pattern.compile("[\\p{L}&&[^ºª]]"); // º y ª son letras para Unicode, pero no cuentan
    private static final Pattern SOLO_CARACTERES_DE_CALLE = Pattern.compile("^[\\p{L}0-9 .,'’ºª/-]+$");
    private static final Pattern CODIGO_POSTAL = Pattern.compile("^(0[1-9]|[1-4][0-9]|5[0-2])[0-9]{3}$");
    private static final Pattern SOLO_CARACTERES_DE_NOMBRE = Pattern.compile("^[\\p{L} .,'’-]+$");

    private ValidadorDireccion() {
    }

    static void validar(SolicitudDireccionDTO solicitud) {
        ErroresValidacion errores = new ErroresValidacion();
        validarTexto("destinatario", solicitud.destinatario(), LONGITUD_DESTINATARIO, SOLO_CARACTERES_DE_NOMBRE, errores);
        validarTexto("calle", solicitud.calle(), LONGITUD_CALLE, SOLO_CARACTERES_DE_CALLE, errores);
        validarTexto("ciudad", solicitud.ciudad(), LONGITUD_CIUDAD, SOLO_CARACTERES_DE_NOMBRE, errores);
        validarTexto("provincia", solicitud.provincia(), LONGITUD_PROVINCIA, SOLO_CARACTERES_DE_NOMBRE, errores);
        ReglasCampos.validarTextoObligatorio("numero", solicitud.numero() == null ? null : solicitud.numero().strip(),
                10, errores);
        ReglasCampos.validarTextoOpcional("pisoPuerta", solicitud.pisoPuerta(), 30, errores);
        validarCodigoPostal(solicitud.codigoPostal(), errores);
        errores.lanzarSiHay(DatosDireccionInvalidosException::new);
    }

    private static void validarCodigoPostal(String codigoPostal, ErroresValidacion errores) {
        if (codigoPostal == null || codigoPostal.isBlank()) {
            errores.anadir("codigoPostal", CodigoError.OBLIGATORIO);
        } else if (!CODIGO_POSTAL.matcher(codigoPostal).matches()) {
            errores.anadir("codigoPostal", CodigoError.FORMATO_INVALIDO);
        }
    }

    private static void validarTexto(String campo, String valor, int longitudMaxima, Pattern permitidos,
                                     ErroresValidacion errores) {
        if (valor == null || valor.isBlank()) {
            errores.anadir(campo, CodigoError.OBLIGATORIO);
            return;
        }
        String texto = valor.strip();
        if (texto.codePointCount(0, texto.length()) > longitudMaxima) {
            errores.anadir(campo, CodigoError.LONGITUD_EXCESIVA);
        } else if (!TIENE_LETRA.matcher(texto).find()) {
            errores.anadir(campo, CodigoError.SIN_LETRAS);
        } else if (!permitidos.matcher(texto).matches()) {
            errores.anadir(campo, CodigoError.FORMATO_INVALIDO);
        }
    }
}
