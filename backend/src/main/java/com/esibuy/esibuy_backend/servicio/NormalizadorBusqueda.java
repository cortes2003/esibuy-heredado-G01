package com.esibuy.esibuy_backend.servicio;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * CP-RCM: conserva frases y modelos comerciales; descarta entradas con indicios
 * de datos privados.
 * No es un detector infalible de datos personales. Nunca se registra el texto
 * en logs.
 */
public final class NormalizadorBusqueda {

    private static final int MINIMO_CIFRAS_PRIVADAS = 7;

    private NormalizadorBusqueda() {
    }


    public static String normalizar(String texto) {
        if (texto == null || texto.length() > 100)
            return "";
        String valor = Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).strip().replaceAll("\\s+", " ");
        if (valor.length() < 2 || valor.contains("@") || valor.contains(":") || valor.contains("=")
                || tieneNumeroLargo(valor)
                || valor.matches(".*\\b(?:password|contrasena|token|secret|cvv|iban|dni)\\b.*")
                || valor.matches(".*\\b[a-z0-9_-]{32,}\\b.*")
                || !valor.matches("[a-z0-9][a-z0-9 +.'-]*"))
            return "";
        return valor;
    }

    // Siete o mas cifras seguidas, aunque lleven espacios o guiones entre ellas (telefonos, tarjetas).
    // Se recorre una sola vez: una expresion regular con repeticiones anidadas podria desbordar la pila.
    private static boolean tieneNumeroLargo(String valor) {
        int cifras = 0;
        for (int i = 0; i < valor.length(); i++) {
            char letra = valor.charAt(i);
            if (letra >= '0' && letra <= '9') {
                cifras++;
                if (cifras >= MINIMO_CIFRAS_PRIVADAS) {
                    return true;
                }
            } else if (letra != ' ' && letra != '-') {
                cifras = 0;
            }
        }
        return false;
    }

    /**
     * Regex literal tolerante a tildes, sin permitir operadores procedentes del
     * navegador.
     */

    public static String patron(String texto) {
        StringBuilder resultado = new StringBuilder();
        for (char letra : texto.toCharArray()) {
            resultado.append(switch (letra) {
                case 'a' -> "[aáàäâ]";
                case 'e' -> "[eéèëê]";
                case 'i' -> "[iíìïî]";
                case 'o' -> "[oóòöô]";
                case 'u' -> "[uúùüû]";
                case 'n' -> "[nñ]";
                default -> Pattern.quote(String.valueOf(letra));
            });
        }
        return resultado.toString();
    }
}
