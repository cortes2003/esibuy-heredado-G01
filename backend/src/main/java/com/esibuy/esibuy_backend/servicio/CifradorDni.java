
package com.esibuy.esibuy_backend.servicio;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class CifradorDni {

    private static final String PREFIJO = "dni:";
    private final CifradorSecretos cifrador;

    public CifradorDni(
            @Value("${esibuy.dni.clave:}") String claveBase64) {

        if (claveBase64 == null || claveBase64.isBlank()) {
            throw new IllegalStateException(
                    "Falta configurar ESIBUY_DNI_CLAVE");
        }

        try {
            byte[] clave = Base64.getDecoder()
                    .decode(claveBase64);

            this.cifrador = new CifradorSecretos(
                    Map.of(1, clave), 1);

        } catch (IllegalArgumentException e) {
            throw new IllegalStateException(
                    "Clave de DNI invalida: debe tener 32 bytes en Base64");
        }
    }

    public String cifrar(String dni, String email) {
        if (dni == null || dni.isBlank()) {
            return dni;
        }

        if (estaCifrado(dni)) {
            return dni;
        }

        return PREFIJO + cifrador.cifrar(
                dni.getBytes(StandardCharsets.UTF_8),
                "dni:" + email);
    }

    public String descifrar(String dni, String email) {
        if (dni == null || dni.isBlank()) {
            return dni;
        }

        // Compatibilidad  con datos antiguos.
        if (!estaCifrado(dni)) {
            return dni;
        }

        byte[] resultado = cifrador.descifrar(
                dni.substring(PREFIJO.length()),
                "dni:" + email);

        return new String(resultado, StandardCharsets.UTF_8);
    }

    public boolean estaCifrado(String dni) {
        return dni != null && dni.startsWith(PREFIJO);
    }
}
