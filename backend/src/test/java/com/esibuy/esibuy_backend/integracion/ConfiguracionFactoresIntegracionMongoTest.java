package com.esibuy.esibuy_backend.integracion;

import static org.awaitility.Awaitility.await;
import java.time.Duration;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.nio.charset.StandardCharsets;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.esibuy.esibuy_backend.servicio.Base32;
import com.esibuy.esibuy_backend.servicio.EnviadorCorreo;
import com.esibuy.esibuy_backend.servicio.GeneradorTotp;
import com.esibuy.esibuy_backend.servicio.MensajeCorreo;
import com.jayway.jsonpath.JsonPath;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;

/**
 * HU-14, T14.5: la configuracion forzada de factores y los factores del perfil, de extremo a extremo con MongoDB real y los correos
 * grabados. Casos CP-3FA-179 a CP-3FA-190. Lo que fijan:
 *  - Un ADMIN o VENDEDOR sin factores NO obtiene sesion con la contrasena: el login abre una configuracion pendiente, con la que
 *    no se puede entrar a nada protegido (401). Solo configurando el 2FA (QR y primer codigo) y el 3FA (codigo del correo) y
 *    completando se obtiene la sesion; despues, el login pide los dos factores, en orden, y solo asi da sesion.
 *  - Quien ya tenia el 2FA pero no el 3FA pasa primero por el codigo de su aplicacion; configurar el 3FA no se lo salta.
 *  - Sin configuracion pendiente, las operaciones de configuracion son un 401; y no se puede completar sin tenerlos completos (409).
 *  - Un CLIENTE activa y desactiva el 3FA desde su perfil (contrasena + codigo del correo) y el 2FA (contrasena + codigo);
 *    un ADMIN no puede desactivar ninguno (409), aunque llame a la API directamente.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class ConfiguracionFactoresIntegracionMongoTest extends IntegracionLoginBase {

    private static final String PREFIJO_EMAIL = "config-factores-";
    private static final String CONTRASENA = "Clave-De-Prueba-42!";
    private static final Pattern CODIGO_DE_SEIS_CIFRAS = Pattern.compile("\\b(\\d{6})\\b");

    /** Sustituye el envio por SMTP por un grabador de correos: de ahi salen los codigos reales del 3FA. */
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

    @BeforeEach
    void prepararColeccion() {
        usuarios = mongo.getCollection("usuarios");
        correo.recibidos.clear();
    }

    @AfterEach
    void limpiar() {
        usuarios.deleteMany(Filters.regex("email", "^" + PREFIJO_EMAIL));
    }

    // ------------------------------------------------------------------ utilidades

    private record Cuenta(ObjectId id, String email) {
    }

    private Cuenta crearCuenta(String rol) {
        ObjectId id = new ObjectId();
        String email = PREFIJO_EMAIL + UUID.randomUUID() + "@ejemplo.es";
        usuarios.insertOne(new Document("_id", id)
                .append("email", email)
                .append("password", codificador.encode(CONTRASENA))
                .append("estado", "ACTIVO")
                .append("rol", List.of(rol))
                .append("perfil", new Document("nombre", "Ana").append("apellidos", "Garcia")));
        return new Cuenta(id, email);
    }

    private RequestPostProcessor desdeUnaIpNueva() {
        String ip = "198.51.100." + contadorIp.getAndIncrement();
        return peticion -> {
            peticion.setRemoteAddr(ip);
            return peticion;
        };
    }

    private MvcResult login(Cuenta cuenta) throws Exception {
        return mockMvc.perform(post("/api/auth/login").with(csrf()).with(desdeUnaIpNueva())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + cuenta.email() + "\",\"contrasena\":\"" + CONTRASENA + "\"}")).andReturn();
    }

    private static MockHttpSession sesionDe(MvcResult resultado) {
        return (MockHttpSession) resultado.getRequest().getSession(false);
    }

    private MockHttpServletRequestBuilder postJson(String ruta, MockHttpSession sesion, String cuerpo) {
        MockHttpServletRequestBuilder peticion = post(ruta).with(csrf()).with(desdeUnaIpNueva())
                .contentType(MediaType.APPLICATION_JSON);
        if (cuerpo != null) {
            peticion = peticion.content(cuerpo);
        }
        return sesion == null ? peticion : peticion.session(sesion);
    }

    private MvcResult enviar(String ruta, MockHttpSession sesion, String cuerpo) throws Exception {
        return mockMvc.perform(postJson(ruta, sesion, cuerpo)).andReturn();
    }

    private static String cuerpoDe(MvcResult resultado) throws Exception {
        return resultado.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private int estadoDe(MockHttpSession sesion, String ruta) throws Exception {
        return mockMvc.perform(get(ruta).session(sesion)).andReturn().getResponse().getStatus();
    }

    private static String codigo(String valor) {
        return "{\"codigo\":\"" + valor + "\"}";
    }

    /**
     * Espera (los correos se mandan en segundo plano) hasta que haya `n` correos con un codigo de seis cifras y devuelve el del
     * n-esimo. Los avisos (2FA activado, 3FA activado...) no llevan ningun codigo y no cuentan.
     */
    private String ultimoCodigoDelCorreo(int n) throws Exception {
        await().atMost(Duration.ofSeconds(5)).pollInterval(Duration.ofMillis(25)).until(() -> codigosRecibidos().size() >= n);
        List<String> codigos = codigosRecibidos();
        assertThat(codigos).as("correos con codigo recibidos").hasSizeGreaterThanOrEqualTo(n);
        return codigos.get(n - 1);
    }

    private List<String> codigosRecibidos() {
        return correo.recibidos.stream().map(m -> CODIGO_DE_SEIS_CIFRAS.matcher(m.cuerpo()))
                .filter(Matcher::find).map(m -> m.group(1)).toList();
    }

    private Document usuario(Cuenta cuenta) {
        return usuarios.find(Filters.eq("_id", cuenta.id())).first();
    }

    /** El secreto del 2FA recien configurado y el paso TOTP que se uso para confirmarlo (el siguiente codigo valido es paso + 1). */
    private record DosFactoresConfigurados(byte[] secreto, long paso) {
    }

    /** Configura el 2FA con la sesion de configuracion y devuelve lo necesario para calcular los codigos despues. */
    private DosFactoresConfigurados configurarDosFactores(MockHttpSession sesion) throws Exception {
        MvcResult qr = enviar("/api/auth/configuracion-factores/2fa/activacion", sesion, null);
        assertThat(qr.getResponse().getStatus()).as(cuerpoDe(qr)).isEqualTo(200);
        byte[] secreto = Base32.decodificar(JsonPath.read(cuerpoDe(qr), "$.secreto"));
        long paso = totp.pasoActual();
        MvcResult confirmacion = enviar("/api/auth/configuracion-factores/2fa/confirmar", sesion,
                codigo(totp.codigo(secreto, paso)));
        assertThat(confirmacion.getResponse().getStatus()).as(cuerpoDe(confirmacion)).isEqualTo(200);
        assertThat((List<?>) JsonPath.read(cuerpoDe(confirmacion), "$.codigosRecuperacion")).hasSize(10);
        return new DosFactoresConfigurados(secreto, paso);
    }

    private void configurarTercerFactor(MockHttpSession sesion, int correosPrevios) throws Exception {
        MvcResult envio = enviar("/api/auth/configuracion-factores/3fa/enviar", sesion, null);
        assertThat(envio.getResponse().getStatus()).as(cuerpoDe(envio)).isEqualTo(204);
        String codigo = ultimoCodigoDelCorreo(correosPrevios + 1);
        MvcResult confirmacion = enviar("/api/auth/configuracion-factores/3fa/confirmar", sesion, codigo(codigo));
        assertThat(confirmacion.getResponse().getStatus()).as(cuerpoDe(confirmacion)).isEqualTo(204);
    }

    // ------------------------------------------------------------------ casos

    @Test
    void adminSinFactores_laContrasenaNoDaSesion_yNoSePuedeEntrarANadaConLaConfiguracionPendiente() throws Exception { // CP-3FA-179
        Cuenta admin = crearCuenta("ADMIN");

        MvcResult acceso = login(admin);

        assertThat(acceso.getResponse().getStatus()).isEqualTo(200);
        assertThat((Boolean) JsonPath.read(cuerpoDe(acceso), "$.configuracionRequerida")).isTrue();
        assertThat(cuerpoDe(acceso)).doesNotContain(admin.email(), admin.id().toHexString(), "ADMIN");
        MockHttpSession sesion = sesionDe(acceso);
        // Con esa sesion pendiente, el resto de la aplicacion la trata como anonima
        assertThat(estadoDe(sesion, "/api/auth/me")).isEqualTo(401);
        assertThat(estadoDe(sesion, "/api/admin/usuarios")).isEqualTo(401);
        assertThat(estadoDe(sesion, "/api/factores")).isEqualTo(401);
        assertThat(enviar("/api/2fa/activacion", sesion, "{\"contrasena\":\"" + CONTRASENA + "\"}").getResponse().getStatus())
                .isEqualTo(401);
    }

    @Test
    void adminSinFactores_configuraLosDosYObtieneLaSesion_yDespuesElLoginPideLosDosEnOrden() throws Exception { // CP-3FA-180
        Cuenta admin = crearCuenta("ADMIN");
        MockHttpSession sesion = sesionDe(login(admin));
        MvcResult estado = enviar("/api/auth/configuracion-factores/estado", sesion, null);
        assertThat((Boolean) JsonPath.read(cuerpoDe(estado), "$.faltaDosFactores")).isTrue();
        assertThat((Boolean) JsonPath.read(cuerpoDe(estado), "$.faltaTercerFactor")).isTrue();

        // Sin tenerlos completos no se puede completar
        assertThat(enviar("/api/auth/configuracion-factores/completar", sesion, null).getResponse().getStatus()).isEqualTo(409);

        DosFactoresConfigurados dosFactores = configurarDosFactores(sesion);
        configurarTercerFactor(sesion, 0);
        MvcResult completado = enviar("/api/auth/configuracion-factores/completar", sesion, null);

        assertThat(completado.getResponse().getStatus()).as(cuerpoDe(completado)).isEqualTo(200);
        assertThat((String) JsonPath.read(cuerpoDe(completado), "$.rol")).isEqualTo("ADMIN");
        MockHttpSession sesionAdmin = sesionDe(completado);
        assertThat(estadoDe(sesionAdmin, "/api/auth/me")).isEqualTo(200);
        Document guardado = usuario(admin);
        assertThat(guardado.get("dosFactores", Document.class).getBoolean("activo")).isTrue();
        assertThat(guardado.get("tercerFactor", Document.class).getBoolean("activo")).isTrue();
        assertThat(guardado.get("tercerFactor", Document.class).get("activadoEn")).isNotNull();

        // A partir de ahora, la contrasena sola no basta: primero el codigo de la aplicacion y despues el del correo
        MvcResult otroAcceso = login(admin);
        assertThat((Boolean) JsonPath.read(cuerpoDe(otroAcceso), "$.requiereSegundoFactor")).isTrue();
        MockHttpSession sesionLogin = sesionDe(otroAcceso);
        assertThat(estadoDe(sesionLogin, "/api/auth/me")).isEqualTo(401);
        MvcResult totpCorrecto = enviar("/api/auth/2fa/verificar", sesionLogin, codigo(totp.codigo(dosFactores.secreto(), dosFactores.paso() + 1)));
        assertThat(totpCorrecto.getResponse().getStatus()).as(cuerpoDe(totpCorrecto)).isEqualTo(200);
        assertThat((Boolean) JsonPath.read(cuerpoDe(totpCorrecto), "$.requiereTercerFactor")).isTrue();
        assertThat(estadoDe(sesionLogin, "/api/auth/me")).isEqualTo(401);
        String codigoLogin = ultimoCodigoDelCorreo(2);
        MvcResult entrada = enviar("/api/auth/3fa/verificar", sesionLogin, codigo(codigoLogin));
        assertThat(entrada.getResponse().getStatus()).as(cuerpoDe(entrada)).isEqualTo(200);
        assertThat(estadoDe(sesionDe(entrada), "/api/auth/me")).isEqualTo(200);
    }

    @Test
    void elCodigoPedidoParaConfigurar_noValeComoPasoDelLogin() throws Exception { // CP-3FA-181
        Cuenta admin = crearCuenta("ADMIN");
        MockHttpSession sesion = sesionDe(login(admin));
        configurarDosFactores(sesion);
        enviar("/api/auth/configuracion-factores/3fa/enviar", sesion, null);
        String codigoDeConfiguracion = ultimoCodigoDelCorreo(1);

        // El mismo codigo en el paso del login: no hay desafio del login, asi que es un 401 y no concede nada
        MvcResult intento = enviar("/api/auth/3fa/verificar", sesion, codigo(codigoDeConfiguracion));

        assertThat(intento.getResponse().getStatus()).isEqualTo(401);
        assertThat(estadoDe(sesion, "/api/auth/me")).isEqualTo(401);
    }

    @Test
    void vendedorConDosFactoresSinTercero_pasaPorSuCodigoAntesDeConfigurarElTercero() throws Exception { // CP-3FA-182
        // Un vendedor que ya tenia el 2FA: se configura el 2FA por la API de la cuenta y despues se le quita el 3FA (no lo tenia)
        Cuenta vendedor = crearCuenta("VENDEDOR");
        MockHttpSession primera = sesionDe(login(vendedor));
        DosFactoresConfigurados dosFactores = configurarDosFactores(primera);

        MvcResult acceso = login(vendedor);

        // Primero el codigo de la aplicacion: la contrasena sola no abre la configuracion del 3FA
        assertThat((Boolean) JsonPath.read(cuerpoDe(acceso), "$.requiereSegundoFactor")).isTrue();
        MockHttpSession sesion = sesionDe(acceso);
        assertThat(enviar("/api/auth/configuracion-factores/3fa/enviar", sesion, null).getResponse().getStatus()).isEqualTo(401);

        MvcResult totpCorrecto = enviar("/api/auth/2fa/verificar", sesion, codigo(totp.codigo(dosFactores.secreto(), dosFactores.paso() + 1)));
        assertThat((Boolean) JsonPath.read(cuerpoDe(totpCorrecto), "$.configuracionRequerida")).isTrue();
        assertThat(estadoDe(sesion, "/api/auth/me")).isEqualTo(401);
        MvcResult estado = enviar("/api/auth/configuracion-factores/estado", sesion, null);
        assertThat((Boolean) JsonPath.read(cuerpoDe(estado), "$.faltaDosFactores")).isFalse();
        assertThat((Boolean) JsonPath.read(cuerpoDe(estado), "$.faltaTercerFactor")).isTrue();
        // El 2FA que ya tiene no se puede volver a configurar
        assertThat(enviar("/api/auth/configuracion-factores/2fa/activacion", sesion, null).getResponse().getStatus()).isEqualTo(409);

        configurarTercerFactor(sesion, 0);
        MvcResult completado = enviar("/api/auth/configuracion-factores/completar", sesion, null);

        assertThat(completado.getResponse().getStatus()).as(cuerpoDe(completado)).isEqualTo(200);
        assertThat((String) JsonPath.read(cuerpoDe(completado), "$.rol")).isEqualTo("VENDEDOR");
        assertThat(estadoDe(sesionDe(completado), "/api/auth/me")).isEqualTo(200);
    }

    @Test
    void sinConfiguracionPendiente_todasLasOperacionesDeConfiguracionSonUn401() throws Exception { // CP-3FA-183
        for (String ruta : List.of("estado", "2fa/activacion", "3fa/enviar", "3fa/reenviar", "completar")) {
            assertThat(enviar("/api/auth/configuracion-factores/" + ruta, null, null).getResponse().getStatus())
                    .as(ruta).isEqualTo(401);
        }
        for (String ruta : List.of("2fa/confirmar", "3fa/confirmar")) {
            assertThat(enviar("/api/auth/configuracion-factores/" + ruta, null, codigo("123456")).getResponse().getStatus())
                    .as(ruta).isEqualTo(401);
        }
    }

    @Test
    void sinTokenCsrf_laConfiguracionSeRechaza() throws Exception { // CP-3FA-184
        Cuenta admin = crearCuenta("ADMIN");
        MockHttpSession sesion = sesionDe(login(admin));

        int estado = mockMvc.perform(post("/api/auth/configuracion-factores/estado").session(sesion))
                .andReturn().getResponse().getStatus();

        assertThat(estado).isEqualTo(403);
    }

    @Test
    void unCodigoDelCorreoIncorrectoNoActivaElTercerFactor() throws Exception { // CP-3FA-185
        Cuenta admin = crearCuenta("ADMIN");
        MockHttpSession sesion = sesionDe(login(admin));
        configurarDosFactores(sesion);
        enviar("/api/auth/configuracion-factores/3fa/enviar", sesion, null);
        String bueno = ultimoCodigoDelCorreo(1);
        String malo = bueno.equals("000000") ? "000001" : "000000";

        MvcResult intento = enviar("/api/auth/configuracion-factores/3fa/confirmar", sesion, codigo(malo));

        assertThat(intento.getResponse().getStatus()).isEqualTo(400);
        assertThat((String) JsonPath.read(cuerpoDe(intento), "$.errores.codigo[0]")).isEqualTo("CODIGO_INCORRECTO");
        assertThat(usuario(admin).get("tercerFactor")).isNull();
        assertThat(enviar("/api/auth/configuracion-factores/completar", sesion, null).getResponse().getStatus()).isEqualTo(409);
    }

    @Test
    void clienteActivaYDesactivaElTercerFactorDesdeElPerfil() throws Exception { // CP-3FA-186
        Cuenta cliente = crearCuenta("CLIENTE");
        MockHttpSession sesion = sesionDe(login(cliente));
        MvcResult estado = mockMvc.perform(get("/api/factores").session(sesion)).andReturn();
        assertThat((Boolean) JsonPath.read(cuerpoDe(estado), "$.tercerFactorActivo")).isFalse();
        assertThat((Boolean) JsonPath.read(cuerpoDe(estado), "$.puedeDesactivar")).isTrue();
        assertThat((Boolean) JsonPath.read(cuerpoDe(estado), "$.tercerFactorObligatorio")).isFalse();

        // Activar: contrasena -> codigo al correo -> activar
        assertThat(enviar("/api/3fa/codigo", sesion, "{\"contrasena\":\"" + CONTRASENA + "\"}").getResponse().getStatus())
                .isEqualTo(204);
        assertThat(enviar("/api/3fa/activar", sesion, codigo(ultimoCodigoDelCorreo(1))).getResponse().getStatus()).isEqualTo(204);
        assertThat(usuario(cliente).get("tercerFactor", Document.class).getBoolean("activo")).isTrue();
        // La sesion sigue valiendo y el estado lo refleja
        assertThat(estadoDe(sesion, "/api/factores")).isEqualTo(200);

        // Con el 3FA activo, el login pide el codigo del correo (y no hay sesion hasta escribirlo)
        MvcResult otroLogin = login(cliente);
        assertThat((Boolean) JsonPath.read(cuerpoDe(otroLogin), "$.requiereTercerFactor")).isTrue();
        assertThat(estadoDe(sesionDe(otroLogin), "/api/auth/me")).isEqualTo(401);
        String codigoLogin = ultimoCodigoDelCorreo(2);
        MvcResult entrada = enviar("/api/auth/3fa/verificar", sesionDe(otroLogin), codigo(codigoLogin));
        MockHttpSession sesionCliente = sesionDe(entrada);
        assertThat(estadoDe(sesionCliente, "/api/auth/me")).isEqualTo(200);

        // Desactivar: contrasena -> codigo al correo -> desactivar
        assertThat(enviar("/api/3fa/codigo", sesionCliente, "{\"contrasena\":\"" + CONTRASENA + "\"}").getResponse().getStatus())
                .isEqualTo(204);
        MvcResult desactivado = enviar("/api/3fa/desactivar", sesionCliente, codigo(ultimoCodigoDelCorreo(3)));
        assertThat(desactivado.getResponse().getStatus()).as(cuerpoDe(desactivado)).isEqualTo(204);
        assertThat(usuario(cliente).get("tercerFactor")).isNull();
    }

    @Test
    void pedirElCodigoConLaContrasenaIncorrecta_esUn400YNoManda_nada() throws Exception { // CP-3FA-187
        Cuenta cliente = crearCuenta("CLIENTE");
        MockHttpSession sesion = sesionDe(login(cliente));

        MvcResult intento = enviar("/api/3fa/codigo", sesion, "{\"contrasena\":\"Otra-Clave-Distinta-77!\"}");

        assertThat(intento.getResponse().getStatus()).isEqualTo(400);
        assertThat((String) JsonPath.read(cuerpoDe(intento), "$.errores.contrasena[0]")).isEqualTo("CONTRASENA_INCORRECTA");
        await().during(Duration.ofMillis(150)).atMost(Duration.ofSeconds(2)).until(() -> correo.recibidos.isEmpty());
        assertThat(correo.recibidos).isEmpty();
    }

    @Test
    void activarSinHaberPedidoElCodigo_esUn401() throws Exception { // CP-3FA-188
        Cuenta cliente = crearCuenta("CLIENTE");
        MockHttpSession sesion = sesionDe(login(cliente));

        MvcResult intento = enviar("/api/3fa/activar", sesion, codigo("123456"));

        assertThat(intento.getResponse().getStatus()).isEqualTo(401);
        assertThat(usuario(cliente).get("tercerFactor")).isNull();
    }

    @Test
    void clienteActivaYDesactivaElDosFactoresConContrasenaYCodigo() throws Exception { // CP-3FA-189
        Cuenta cliente = crearCuenta("CLIENTE");
        MockHttpSession sesion = sesionDe(login(cliente));
        MvcResult inicio = enviar("/api/2fa/activacion", sesion, "{\"contrasena\":\"" + CONTRASENA + "\"}");
        byte[] secreto = Base32.decodificar(JsonPath.read(cuerpoDe(inicio), "$.secreto"));
        long paso = totp.pasoActual();
        MvcResult confirmacion = enviar("/api/2fa/activacion/confirmar", sesion, codigo(totp.codigo(secreto, paso)));
        assertThat(confirmacion.getResponse().getStatus()).as(cuerpoDe(confirmacion)).isEqualTo(200);
        MockHttpSession sesionNueva = sesionDe(confirmacion);

        // Con un codigo incorrecto no se desactiva
        MvcResult malo = enviar("/api/2fa/desactivar", sesionNueva,
                "{\"contrasena\":\"" + CONTRASENA + "\",\"codigo\":\"000000\"}");
        assertThat(malo.getResponse().getStatus()).isEqualTo(400);
        assertThat(usuario(cliente).get("dosFactores", Document.class).getBoolean("activo")).isTrue();

        MvcResult bueno = enviar("/api/2fa/desactivar", sesionNueva,
                "{\"contrasena\":\"" + CONTRASENA + "\",\"codigo\":\"" + totp.codigo(secreto, paso + 1) + "\"}");

        assertThat(bueno.getResponse().getStatus()).as(cuerpoDe(bueno)).isEqualTo(204);
        assertThat(usuario(cliente).get("dosFactores")).isNull();
        // La sesion actual se renueva y sigue valiendo; el login ya no pide el codigo
        assertThat(estadoDe(sesionDe(bueno), "/api/auth/me")).isEqualTo(200);
        assertThat(cuerpoDe(login(cliente))).doesNotContain("requiereSegundoFactor");
    }

    @Test
    void adminNoPuedeDesactivarSusFactores_niLlamandoDirectamenteALaApi() throws Exception { // CP-3FA-190
        Cuenta admin = crearCuenta("ADMIN");
        MockHttpSession configuracion = sesionDe(login(admin));
        DosFactoresConfigurados dosFactores = configurarDosFactores(configuracion);
        configurarTercerFactor(configuracion, 0);
        MockHttpSession sesion = sesionDe(enviar("/api/auth/configuracion-factores/completar", configuracion, null));
        MvcResult estado = mockMvc.perform(get("/api/factores").session(sesion)).andReturn();
        assertThat((Boolean) JsonPath.read(cuerpoDe(estado), "$.dosFactoresObligatorio")).isTrue();
        assertThat((Boolean) JsonPath.read(cuerpoDe(estado), "$.tercerFactorObligatorio")).isTrue();
        assertThat((Boolean) JsonPath.read(cuerpoDe(estado), "$.puedeDesactivar")).isFalse();

        MvcResult dos = enviar("/api/2fa/desactivar", sesion,
                "{\"contrasena\":\"" + CONTRASENA + "\",\"codigo\":\"" + totp.codigo(dosFactores.secreto(), dosFactores.paso() + 1) + "\"}");
        MvcResult tres = enviar("/api/3fa/codigo", sesion, "{\"contrasena\":\"" + CONTRASENA + "\"}");
        MvcResult desactivarTres = enviar("/api/3fa/desactivar", sesion, codigo("123456"));

        assertThat(dos.getResponse().getStatus()).isEqualTo(409);
        assertThat(tres.getResponse().getStatus()).isEqualTo(409);
        assertThat(desactivarTres.getResponse().getStatus()).isEqualTo(409);
        Document guardado = usuario(admin);
        assertThat(guardado.get("dosFactores", Document.class).getBoolean("activo")).isTrue();
        assertThat(guardado.get("tercerFactor", Document.class).getBoolean("activo")).isTrue();
    }
}
