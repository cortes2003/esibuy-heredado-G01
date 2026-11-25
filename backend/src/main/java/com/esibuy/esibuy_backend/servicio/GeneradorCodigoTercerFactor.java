package com.esibuy.esibuy_backend.servicio;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.regex.Pattern;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/*
 * Codigo de un solo uso del tercer factor (3FA, HU-14): seis cifras de un generador criptograficamente seguro, que se manda
 * por correo. En la sesion solo se guarda su HMAC-SHA-256 con el pepper y un prefijo propio del uso, asi que el hash nunca
 * coincide con otro HMAC calculado con el mismo pepper (contrasenas, codigos de recuperacion). La comparacion es en tiempo
 * constante. Con solo 10^6 posibilidades la proteccion no esta en el hash sino en los limites: caducidad corta, un unico
 * uso y pocos intentos por desafio (GestorDesafioTercerFactor). Tests: GeneradorCodigoTercerFactorTest (CP-3FA-01 a 08).
 */
public class GeneradorCodigoTercerFactor {

    public static final int LONGITUD_CODIGO = 6;

    private static final String ALGORITMO_HMAC = "HmacSHA256";
    private static final String PREFIJO_HMAC = "esibuy:3fa:codigo-correo:";
    private static final Pattern FORMATO = Pattern.compile("^\\d{" + LONGITUD_CODIGO + "}$");

    private final SecretKeySpec clavePepper;
    private final SecureRandom aleatorio;

    public GeneradorCodigoTercerFactor(String pepper) {
        this(pepper, new SecureRandom());
    }

    public GeneradorCodigoTercerFactor(String pepper, SecureRandom aleatorio) {
        if (pepper == null || pepper.isBlank()) {
            throw new IllegalStateException(
                    "Falta el pepper: define la propiedad esibuy.seguridad.pepper (ESIBUY_PEPPER)");
        }
        if (aleatorio == null) {
            throw new IllegalArgumentException("La fuente aleatoria es obligatoria");
        }
        this.clavePepper = new SecretKeySpec(pepper.getBytes(StandardCharsets.UTF_8), ALGORITMO_HMAC);
        this.aleatorio = aleatorio;
    }

    /** Un codigo nuevo de seis cifras (con ceros a la izquierda si hace falta). */
    public String nuevoCodigo() {
        return String.format("%0" + LONGITUD_CODIGO + "d", aleatorio.nextInt(1_000_000));
    }

    /** HMAC-SHA-256 en hexadecimal del codigo, con el pepper. */
    public String hash(String codigo) {
        if (codigo == null || !FORMATO.matcher(codigo).matches()) {
            throw new IllegalArgumentException("El codigo del tercer factor no tiene el formato esperado");
        }
        try {
            Mac mac = Mac.getInstance(ALGORITMO_HMAC);
            mac.init(clavePepper);
            return HexFormat.of().formatHex(mac.doFinal((PREFIJO_HMAC + codigo).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 no esta disponible en esta JVM", e);
        }
    }

    /** Lo que escribe el usuario sin espacios; null si no son exactamente seis cifras. */
    public static String normalizar(String entrada) {
        if (entrada == null) {
            return null;
        }
        String limpio = entrada.replaceAll("\\s", "");
        return FORMATO.matcher(limpio).matches() ? limpio : null;
    }

    /** True si lo escrito, normalizado, es el codigo cuyo hash se guardo. Tiempo constante; nunca lanza por un formato malo. */
    public boolean coincide(String hashGuardado, String entrada) {
        String codigo = normalizar(entrada);
        if (hashGuardado == null || codigo == null) {
            return false;
        }
        return MessageDigest.isEqual(hashGuardado.getBytes(StandardCharsets.UTF_8),
                hash(codigo).getBytes(StandardCharsets.UTF_8));
    }
}
