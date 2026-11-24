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

    private NormalizadorBusqueda() {
    }


    public static String normalizar(String texto) {
        if (texto == null || texto.length() > 100)
            return "";
        String valor = Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).strip().replaceAll("\\s+", " ");
        if (valor.length() < 2 || valor.contains("@") || valor.contains(":") || valor.contains("=")
                || valor.matches(".*(?:[0-9][ -]*){7,}.*")
                || valor.matches(".*\\b(?:password|contrasena|token|secret|cvv|iban|dni)\\b.*")
                || valor.matches(".*\\b[a-z0-9_-]{32,}\\b.*")
                || !valor.matches("[a-z0-9][a-z0-9 +.'-]*"))
            return "";
        return valor;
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
