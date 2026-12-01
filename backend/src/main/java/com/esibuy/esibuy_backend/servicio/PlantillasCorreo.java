package com.esibuy.esibuy_backend.servicio;

import java.time.Duration;
import java.util.regex.Pattern;

/**
 * Textos de los correos de la recuperacion de contrasena. Texto plano (sin HTML). El enlace se construye siempre con la
 * URL base de la configuracion y lleva el token en el fragmento (tras #), que el navegador nunca envia al servidor ni
 * en la cabecera Referer. El aviso de cuenta pendiente no lleva enlace ni token. Tests: PlantillasCorreoTest
 * (CP-COR-60 a CP-COR-69).
 */
public class PlantillasCorreo {

    private static final String PATRON_CODIGO = "\\d{6}";
    private static final String CODIGO_MAL_FORMADO = "El codigo del tercer factor no tiene el formato esperado";
    private static final String VALIDEZ_NO_POSITIVA = "La validez del codigo debe ser positiva";

    /** Ruta de la pantalla de restablecimiento del frontend. */
    static final String RUTA_RESTABLECER = "/restablecer-contrasena";

    /** Solo base64url: asi el token no puede colar texto ni alterar la URL. */
    private static final Pattern FORMATO_TOKEN = Pattern.compile("^[A-Za-z0-9_-]{32,128}$");

    private final String urlBase;

    public PlantillasCorreo(PropiedadesCorreo propiedades) {
        this.urlBase = propiedades.urlBaseFrontend();
    }

    /** Correo con el enlace de recuperacion (cuenta activa). */
    public MensajeCorreo recuperacion(String destinatario, String token, Duration validez) {
        if (token == null || !FORMATO_TOKEN.matcher(token).matches()) {
            throw new IllegalArgumentException("El token de recuperacion no tiene el formato esperado");
        }
        if (validez == null || validez.isZero() || validez.isNegative()) {
            throw new IllegalArgumentException("La validez del enlace debe ser positiva");
        }
        String enlace = urlBase + RUTA_RESTABLECER + "#token=" + token;
        String cuerpo = """
                Hola,

                Hemos recibido una solicitud para restablecer la contraseña de tu cuenta de ESIBuy.

                Para elegir una contraseña nueva, abre este enlace:

                %s

                El enlace caduca en %s y solo puede usarse una vez.

                Si no has solicitado este cambio, ignora este mensaje: tu contraseña no se modificará.

                El equipo de ESIBuy
                """.formatted(enlace, minutos(validez));
        return new MensajeCorreo(destinatario, "Recuperación de tu contraseña de ESIBuy", cuerpo);
    }

    /** Correo que avisa de que la cuenta esta pendiente de activacion y aun no puede cambiar la contrasena. */
    public MensajeCorreo cuentaPendiente(String destinatario) {
        String cuerpo = """
                Hola,

                Hemos recibido una solicitud para recuperar la contraseña de esta cuenta de ESIBuy, pero tu cuenta \
                está pendiente de activación y por ahora no puedes cambiar la contraseña.

                Cuando tu cuenta sea activada podrás iniciar sesión y, si lo necesitas, volver a solicitar la \
                recuperación.

                Si no has hecho esta solicitud, ignora este mensaje.

                El equipo de ESIBuy
                """;
        return new MensajeCorreo(destinatario, "Tu cuenta de ESIBuy está pendiente de activación", cuerpo);
    }

    /** Codigo de un solo uso del tercer factor (HU-14). Seis cifras; sin enlaces. */
    public MensajeCorreo codigoTercerFactor(String destinatario, String codigo, Duration validez) {
        if (codigo == null || !codigo.matches(PATRON_CODIGO)) {
            throw new IllegalArgumentException(CODIGO_MAL_FORMADO);
        }
        if (validez == null || validez.isZero() || validez.isNegative()) {
            throw new IllegalArgumentException(VALIDEZ_NO_POSITIVA);
        }
        String cuerpo = """
                Hola,

                Tu código de verificación para iniciar sesión en ESIBuy es:

                %s

                Caduca en %d minutos y solo puede usarse una vez. No lo compartas con nadie: el equipo de ESIBuy nunca te lo pedirá.

                Si no has intentado iniciar sesión, alguien conoce tu contraseña: cámbiala cuanto antes.

                El equipo de ESIBuy
                """.formatted(codigo, Math.max(1, validez.toMinutes()));
        return new MensajeCorreo(destinatario, "Tu código de verificación de ESIBuy", cuerpo);
    }

    /** Codigo del tercer factor para confirmar un cambio en la seguridad de la cuenta (activarlo, desactivarlo...). */
    public MensajeCorreo codigoTercerFactorCuenta(String destinatario, String codigo, Duration validez) {
        if (codigo == null || !codigo.matches(PATRON_CODIGO)) {
            throw new IllegalArgumentException(CODIGO_MAL_FORMADO);
        }
        if (validez == null || validez.isZero() || validez.isNegative()) {
            throw new IllegalArgumentException(VALIDEZ_NO_POSITIVA);
        }
        String cuerpo = """
                Hola,

                Tu código para confirmar un cambio en la seguridad de tu cuenta de ESIBuy es:

                %s

                Caduca en %d minutos y solo puede usarse una vez. No lo compartas con nadie: el equipo de ESIBuy nunca te lo pedirá.

                Si no has pedido este cambio, alguien ha entrado en tu cuenta: cambia tu contraseña cuanto antes.

                El equipo de ESIBuy
                """.formatted(codigo, Math.max(1, validez.toMinutes()));
        return new MensajeCorreo(destinatario, "Confirma el cambio de seguridad en tu cuenta de ESIBuy", cuerpo);
    }

    /** Aviso de que se ha activado el codigo por correo (3FA) en la cuenta. Sin codigos ni enlaces. */
    public MensajeCorreo tercerFactorActivado(String destinatario) {
        String cuerpo = """
                Hola,

                Se ha activado el código de verificación por correo en tu cuenta de ESIBuy. Desde ahora, al iniciar sesión \
                te enviaremos un código a este correo.

                Si no has sido tú, cambia tu contraseña cuanto antes y revisa la seguridad de tu cuenta.

                El equipo de ESIBuy
                """;
        return new MensajeCorreo(destinatario, "Código por correo activado en tu cuenta de ESIBuy", cuerpo);
    }

    /** Aviso de que se ha desactivado el codigo por correo (3FA) de la cuenta. */
    public MensajeCorreo tercerFactorDesactivado(String destinatario) {
        String cuerpo = """
                Hola,

                Se ha desactivado el código de verificación por correo en tu cuenta de ESIBuy.

                Si no has sido tú, cambia tu contraseña cuanto antes y vuelve a activarlo desde tu perfil.

                El equipo de ESIBuy
                """;
        return new MensajeCorreo(destinatario, "Código por correo desactivado en tu cuenta de ESIBuy", cuerpo);
    }

    /** Aviso de que se ha desactivado la verificacion en dos pasos de la cuenta. */
    public MensajeCorreo dosFactoresDesactivado(String destinatario) {
        String cuerpo = """
                Hola,

                Se ha desactivado la verificación en dos pasos en tu cuenta de ESIBuy. Ya no se te pedirá el código de tu \
                aplicación autenticadora al iniciar sesión.

                Si no has sido tú, cambia tu contraseña cuanto antes y vuelve a activarla desde tu perfil.

                El equipo de ESIBuy
                """;
        return new MensajeCorreo(destinatario, "Verificación en dos pasos desactivada en tu cuenta de ESIBuy", cuerpo);
    }

    /** Codigo de un solo uso para verificar el correo al registrarse con el tercer factor (HU-14). Sin enlaces. */
    public MensajeCorreo codigoTercerFactorRegistro(String destinatario, String codigo, Duration validez) {
        if (codigo == null || !codigo.matches(PATRON_CODIGO)) {
            throw new IllegalArgumentException(CODIGO_MAL_FORMADO);
        }
        if (validez == null || validez.isZero() || validez.isNegative()) {
            throw new IllegalArgumentException(VALIDEZ_NO_POSITIVA);
        }
        String cuerpo = """
                Hola,

                Tu código para verificar este correo y terminar tu registro en ESIBuy es:

                %s

                Caduca en %d minutos y solo puede usarse una vez. No lo compartas con nadie.

                Si no has empezado tú el registro, ignora este mensaje: no se creará ninguna cuenta.

                El equipo de ESIBuy
                """.formatted(codigo, Math.max(1, validez.toMinutes()));
        return new MensajeCorreo(destinatario, "Verifica tu correo para registrarte en ESIBuy", cuerpo);
    }

    /** Aviso de que se ha activado la verificacion en dos pasos. Sin enlaces, secretos ni codigos. */
    public MensajeCorreo dosFactoresActivado(String destinatario) {
        String cuerpo = """
                Hola,

                Se ha activado la verificación en dos pasos en tu cuenta de ESIBuy. Desde ahora, al iniciar sesión \
                necesitarás también el código de tu aplicación autenticadora.

                Si no has sido tú, cambia tu contraseña cuanto antes y revisa la seguridad de tu cuenta.

                El equipo de ESIBuy
                """;
        return new MensajeCorreo(destinatario, "Verificación en dos pasos activada en tu cuenta de ESIBuy", cuerpo);
    }

    /** Aviso de que se han generado codigos de recuperacion nuevos: los anteriores ya no valen. */
    public MensajeCorreo codigosRecuperacionRegenerados(String destinatario) {
        String cuerpo = """
                Hola,

                Se han generado códigos de recuperación nuevos para tu cuenta de ESIBuy. Los anteriores han dejado de \
                funcionar.

                Si no has sido tú, cambia tu contraseña cuanto antes y revisa la seguridad de tu cuenta.

                El equipo de ESIBuy
                """;
        return new MensajeCorreo(destinatario, "Nuevos códigos de recuperación en tu cuenta de ESIBuy", cuerpo);
    }

    /** Minutos redondeados hacia arriba (nunca "0 minutos"), en singular o plural. */
    private static String minutos(Duration validez) {
        long minutos = Math.max(1, (validez.toSeconds() + 59) / 60);
        return minutos + (minutos == 1 ? " minuto" : " minutos");
    }
}
