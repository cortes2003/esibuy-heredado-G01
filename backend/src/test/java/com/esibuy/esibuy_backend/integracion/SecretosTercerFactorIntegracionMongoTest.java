package com.esibuy.esibuy_backend.integracion;

import static org.awaitility.Awaitility.await;
import java.time.Duration;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.esibuy.esibuy_backend.servicio.Base32;
import com.esibuy.esibuy_backend.servicio.EnviadorCorreo;
import com.esibuy.esibuy_backend.servicio.GeneradorTotp;
import com.esibuy.esibuy_backend.servicio.MensajeCorreo;
import com.esibuy.esibuy_backend.util.CapturadorLogs;
import com.jayway.jsonpath.JsonPath;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;

/**
 * HU-14, T14.8: ni los codigos ni los secretos se filtran, de punta a punta con MongoDB real. Casos CP-SEG-42 a CP-SEG-45. Se
 * recorren los flujos que los manejan (configuracion forzada de un ADMIN, login con los dos factores, un cliente que activa y
 * desactiva el 3FA, y el codigo del correo del registro) y se comprueba que:
 *  - ningun codigo del correo, ni ninguna contrasena, ni el secreto del 2FA, ni los codigos de recuperacion, ni los codigos TOTP
 *    aparecen en los logs de la aplicacion (loggers com.esibuy), con el nivel al maximo;
 *  - los codigos del correo no viajan en ninguna respuesta HTTP: solo llegan por el correo;
 *  - la cuenta guardada en la base de datos no contiene ningun codigo del correo ni el secreto en claro.
 * Los eventos de auditoria si aparecen (se ve que el flujo ocurrio y que se midio lo correcto).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class SecretosTercerFactorIntegracionMongoTest extends IntegracionLoginBase {

    private static final String PREFIJO_EMAIL = "secretos-3fa-";
    private static final String CONTRASENA = "Clave-De-Prueba-42!";
    private static final Pattern CODIGO_DE_SEIS_CIFRAS = Pattern.compile("\\b(\\d{6})\\b");

    static class GrabadorDeCorreos implements EnviadorCorreo {
        final List<MensajeCorreo> recibidos = new CopyOnWriteArrayList<>();

        @Override
        public void enviar(MensajeCorreo mensaje) {
            recibidos.add(mensaje);
        }
    }

    @TestConfiguration
    static class ConfiguracionDeCorreo {
        @Bean
        @Primary
        GrabadorDeCorreos grabadorDeCorreos() {
            return new GrabadorDeCorreos();
        }
    }

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private MongoTemplate mongo;
    @Autowired
    private PasswordEncoder codificador;
    @Autowired
    private GeneradorTotp totp;
    @Autowired
    private GrabadorDeCorreos correo;

    private MongoCollection<Document> usuarios;
    private final AtomicInteger contadorIp = new AtomicInteger(1);
    private final List<String> respuestas = new ArrayList<>();

    @BeforeEach
    void prepararColeccion() {
        usuarios = mongo.getCollection("usuarios");
        correo.recibidos.clear();
        respuestas.clear();
    }

    @AfterEach
    void limpiar() {
        usuarios.deleteMany(Filters.regex("email", "^" + PREFIJO_EMAIL));
    }

    // ------------------------------------------------------------------ utilidades

    private RequestPostProcessor desdeUnaIpNueva() {
        String ip = "198.19.0." + contadorIp.getAndIncrement();
        return peticion -> {
            peticion.setRemoteAddr(ip);
            return peticion;
        };
    }

    private MvcResult enviar(String ruta, MockHttpSession sesion, String cuerpo) throws Exception {
        var peticion = post(ruta).with(csrf()).with(desdeUnaIpNueva()).contentType(MediaType.APPLICATION_JSON);
        if (cuerpo != null) {
            peticion = peticion.content(cuerpo);
        }
        if (sesion != null) {
            peticion = peticion.session(sesion);
        }
        MvcResult resultado = mockMvc.perform(peticion).andReturn();
        respuestas.add(cuerpoDe(resultado));
        return resultado;
    }

    private MvcResult login(String email) throws Exception {
        return enviar("/api/auth/login", null, "{\"email\":\"" + email + "\",\"contrasena\":\"" + CONTRASENA + "\"}");
    }

    private static MockHttpSession sesionDe(MvcResult resultado) {
        return (MockHttpSession) resultado.getRequest().getSession(false);
    }

    private static String cuerpoDe(MvcResult resultado) throws Exception {
        return resultado.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private static String codigo(String valor) {
        return "{\"codigo\":\"" + valor + "\"}";
    }

    private List<String> codigosDelCorreo() {
        return correo.recibidos.stream().map(m -> CODIGO_DE_SEIS_CIFRAS.matcher(m.cuerpo()))
                .filter(Matcher::find).map(m -> m.group(1)).toList();
    }

    private String codigoDelCorreo(int n) throws Exception {
        await().atMost(Duration.ofSeconds(5)).pollInterval(Duration.ofMillis(25)).until(() -> codigosDelCorreo().size() >= n);
        assertThat(codigosDelCorreo()).hasSizeGreaterThanOrEqualTo(n);
        return codigosDelCorreo().get(n - 1);
    }

    private ObjectId crearCuenta(String rol) {
        ObjectId id = new ObjectId();
        usuarios.insertOne(new Document("_id", id).append("email", emailDe(id))
                .append("password", codificador.encode(CONTRASENA)).append("estado", "ACTIVO")
                .append("rol", List.of(rol)).append("perfil", new Document("nombre", "Ana").append("apellidos", "Garcia")));
        return id;
    }

    private static String emailDe(ObjectId id) {
        return PREFIJO_EMAIL + id.toHexString() + "@ejemplo.es";
    }

    private static List<String> logsDeLaAplicacion(CapturadorLogs logs) {
        return logs.eventos().stream().filter(e -> e.getLoggerName().startsWith("com.esibuy"))
                .map(e -> e.getFormattedMessage() + (e.getThrowableProxy() == null ? "" : e.getThrowableProxy().getMessage()))
                .toList();
    }

    // ------------------------------------------------------------------ casos

    @Test
    void laConfiguracionYElLoginDeUnAdmin_noDejanCodigosNiSecretosEnLosLogs() throws Exception { // CP-SEG-42
        ObjectId id = crearCuenta("ADMIN");
        List<String> sensibles = new ArrayList<>(List.of(CONTRASENA));
        try (CapturadorLogs logs = CapturadorLogs.iniciar()) {
            MockHttpSession configuracion = sesionDe(login(emailDe(id)));
            MvcResult qr = enviar("/api/auth/configuracion-factores/2fa/activacion", configuracion, null);
            String secreto = JsonPath.read(cuerpoDe(qr), "$.secreto");
            sensibles.add(secreto);
            long paso = totp.pasoActual();
            String totpDeConfiguracion = totp.codigo(Base32.decodificar(secreto), paso);
            MvcResult confirmacion = enviar("/api/auth/configuracion-factores/2fa/confirmar", configuracion,
                    codigo(totpDeConfiguracion));
            List<String> recuperacion = JsonPath.read(cuerpoDe(confirmacion), "$.codigosRecuperacion");
            sensibles.addAll(recuperacion);
            sensibles.addAll(recuperacion.stream().map(c -> c.replace("-", "")).toList());
            sensibles.add(totpDeConfiguracion);
            enviar("/api/auth/configuracion-factores/3fa/enviar", configuracion, null);
            String codigoDeConfiguracion = codigoDelCorreo(1);
            sensibles.add(codigoDeConfiguracion);
            enviar("/api/auth/configuracion-factores/3fa/confirmar", configuracion, codigo(codigoDeConfiguracion));
            enviar("/api/auth/configuracion-factores/completar", configuracion, null);

            // Login completo con los dos factores, con un codigo del correo incorrecto antes del bueno
            MockHttpSession sesion = sesionDe(login(emailDe(id)));
            String totpDelLogin = totp.codigo(Base32.decodificar(secreto), paso + 1);
            sensibles.add(totpDelLogin);
            enviar("/api/auth/2fa/verificar", sesion, codigo(totpDelLogin));
            String codigoDelLogin = codigoDelCorreo(2);
            sensibles.add(codigoDelLogin);
            enviar("/api/auth/3fa/verificar", sesion, codigo(codigoDelLogin.equals("000000") ? "000001" : "000000"));
            MvcResult entrada = enviar("/api/auth/3fa/verificar", sesion, codigo(codigoDelLogin));
            assertThat(entrada.getResponse().getStatus()).as(cuerpoDe(entrada)).isEqualTo(200);

            List<String> deLaAplicacion = logsDeLaAplicacion(logs);
            assertThat(deLaAplicacion).isNotEmpty().allSatisfy(texto -> sensibles.forEach(
                    sensible -> assertThat(texto).doesNotContain(sensible)));
            assertThat(String.join("\n", deLaAplicacion)).contains("LOGIN_CONFIGURACION_FACTORES_REQUERIDA",
                    "CONFIGURACION_FACTORES_COMPLETADA", "LOGIN_TERCER_FACTOR_ENVIADO", "LOGIN_TERCER_FACTOR_FALLIDO",
                    "LOGIN_TERCER_FACTOR_CORRECTO");
        }
    }

    @Test
    void unClienteQueActivaYDesactivaElTercerFactor_noDejaCodigosNiContrasenasEnLosLogs() throws Exception { // CP-SEG-43
        ObjectId id = crearCuenta("CLIENTE");
        List<String> sensibles = new ArrayList<>(List.of(CONTRASENA));
        try (CapturadorLogs logs = CapturadorLogs.iniciar()) {
            MockHttpSession sesion = sesionDe(login(emailDe(id)));
            enviar("/api/3fa/codigo", sesion, "{\"contrasena\":\"" + CONTRASENA + "\"}");
            String paraActivar = codigoDelCorreo(1);
            sensibles.add(paraActivar);
            enviar("/api/3fa/activar", sesion, codigo(paraActivar));
            enviar("/api/3fa/codigo", sesion, "{\"contrasena\":\"Otra-Clave-Distinta-77!\"}");
            sensibles.add("Otra-Clave-Distinta-77!");
            enviar("/api/3fa/codigo", sesion, "{\"contrasena\":\"" + CONTRASENA + "\"}");
            String paraDesactivar = codigoDelCorreo(2);
            sensibles.add(paraDesactivar);
            MvcResult desactivado = enviar("/api/3fa/desactivar", sesion, codigo(paraDesactivar));
            assertThat(desactivado.getResponse().getStatus()).as(cuerpoDe(desactivado)).isEqualTo(204);

            List<String> deLaAplicacion = logsDeLaAplicacion(logs);
            assertThat(deLaAplicacion).isNotEmpty().allSatisfy(texto -> sensibles.forEach(
                    sensible -> assertThat(texto).doesNotContain(sensible)));
            assertThat(String.join("\n", deLaAplicacion)).contains("TERCER_FACTOR_ACTIVADO", "TERCER_FACTOR_DESACTIVADO");
        }
    }

    @Test
    void elCodigoDelCorreoDelRegistro_noSeEscribeEnLosLogsNiViajaEnLaRespuesta() throws Exception { // CP-SEG-44
        String email = PREFIJO_EMAIL + UUID.randomUUID() + "@ejemplo.es";
        try (CapturadorLogs logs = CapturadorLogs.iniciar()) {
            MockHttpSession sesion = new MockHttpSession();
            MvcResult envio = enviar("/api/auth/registro/3fa", sesion, "{\"email\":\"" + email + "\"}");
            assertThat(envio.getResponse().getStatus()).isEqualTo(204);
            String codigoDelRegistro = codigoDelCorreo(1);

            assertThat(logsDeLaAplicacion(logs)).isNotEmpty()
                    .allSatisfy(texto -> assertThat(texto).doesNotContain(codigoDelRegistro));
            assertThat(String.join("\n", logsDeLaAplicacion(logs))).contains("REGISTRO_TERCER_FACTOR_ENVIADO");
            assertThat(cuerpoDe(envio)).isEmpty();
        }
    }

    @Test
    void losCodigosDelCorreoNoViajanEnNingunaRespuestaYLaCuentaNoGuardaNingunCodigo() throws Exception { // CP-SEG-45
        ObjectId id = crearCuenta("ADMIN");
        MockHttpSession configuracion = sesionDe(login(emailDe(id)));
        MvcResult qr = enviar("/api/auth/configuracion-factores/2fa/activacion", configuracion, null);
        String secreto = JsonPath.read(cuerpoDe(qr), "$.secreto");
        enviar("/api/auth/configuracion-factores/2fa/confirmar", configuracion,
                codigo(totp.codigo(Base32.decodificar(secreto), totp.pasoActual())));
        enviar("/api/auth/configuracion-factores/3fa/enviar", configuracion, null);
        String codigoDelCorreo = codigoDelCorreo(1);
        enviar("/api/auth/configuracion-factores/3fa/reenviar", configuracion, null);
        enviar("/api/auth/configuracion-factores/3fa/confirmar", configuracion, codigo("000000"));

        // Ninguna respuesta del flujo completo lleva el codigo del correo
        assertThat(respuestas).isNotEmpty().allSatisfy(cuerpo -> assertThat(cuerpo).doesNotContain(codigoDelCorreo));
        // Y la cuenta guardada no contiene ningun codigo del correo ni el secreto del 2FA en claro
        String cuenta = usuarios.find(Filters.eq("_id", id)).first().toJson();
        assertThat(cuenta).doesNotContain(codigoDelCorreo).doesNotContain(secreto);
        assertThat(codigosDelCorreo()).allSatisfy(c -> assertThat(cuenta).doesNotContain(c));
    }
}
