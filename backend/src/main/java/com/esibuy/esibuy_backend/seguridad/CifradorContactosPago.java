package com.esibuy.esibuy_backend.seguridad;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** HU-17 (CP-PAG). Sobre v1: nonce aleatorio de 96 bits y cifrado con tag de 128 bits.
 * El ID de contacto se autentica como AAD. Nunca se descifra para listar o simular pagos.
 */
@Component
public class CifradorContactosPago {
    private final SecretKeySpec clave;
    private final SecureRandom aleatorio = new SecureRandom();

    public CifradorContactosPago(@Value("${ESIBUY_CONTACTOS_PAGO_ENCRYPTION_KEY:}") String configurada) {
        if (configurada == null || configurada.isBlank()) {
            clave = null; // Permite consultar el historico; las altas fallan de forma cerrada.
            return;
        }
        try {
            byte[] bytes = Base64.getDecoder().decode(configurada);
            if (bytes.length != 32) throw new IllegalArgumentException();
            clave = new SecretKeySpec(bytes, "AES");
            java.util.Arrays.fill(bytes, (byte) 0);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("Configuracion de cifrado de contactos de pago invalida");
        }
    }

    public String cifrar(String contacto, String idMetodoPago) {
        comprobarClave();
        byte[] nonce = new byte[12];
        aleatorio.nextBytes(nonce);
        try {
            Cipher cipher = preparar(Cipher.ENCRYPT_MODE, nonce, idMetodoPago);
            return "v1:" + Base64.getEncoder().encodeToString(nonce) + ":"
                    + Base64.getEncoder().encodeToString(cipher.doFinal(contacto.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No se ha podido proteger la contacto");
        }
    }

    public String descifrar(String sobre, String idMetodoPago) {
        comprobarClave();
        try {
            String[] partes = sobre.split(":", -1);
            if (partes.length != 3 || !"v1".equals(partes[0])) throw new IllegalArgumentException();
            byte[] nonce = Base64.getDecoder().decode(partes[1]);
            if (nonce.length != 12) throw new IllegalArgumentException();
            return new String(preparar(Cipher.DECRYPT_MODE, nonce, idMetodoPago)
                    .doFinal(Base64.getDecoder().decode(partes[2])), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException("No se ha podido leer la contacto protegida");
        }
    }

    private Cipher preparar(int modo, byte[] nonce, String idMetodoPago) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(modo, clave, new GCMParameterSpec(128, nonce));
        cipher.updateAAD(("ESIBuy:contacto-pago:v1:" + idMetodoPago).getBytes(StandardCharsets.UTF_8));
        return cipher;
    }

    private void comprobarClave() {
        if (clave == null) throw new IllegalStateException("Cifrado de contactos de pago no configurado");
    }
}
