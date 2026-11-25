package com.esibuy.esibuy_backend.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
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
import com.jayway.jsonpath.JsonPath;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;

/**
 * HU-14, T14.6: la autenticacion segun el rol, con MongoDB real. Casos CP-LOG-91 a CP-LOG-118.
 *
 * Matriz rol x factores activos de la cuenta: lo que responde el PRIMER paso del login y, en todos los casos que no son un login
 * completo, que la sesion que queda NO da acceso a nada (401 en /api/auth/me). Las reglas:
 *  - CLIENTE y PREMIUM: sin factores entran solo con la contrasena; con 2FA piden primero el codigo de la aplicacion; con solo el 3FA,
 *    el codigo del correo. Nunca se les obliga a configurar nada.
 *  - ADMIN y VENDEDOR: sin 2FA o sin 3FA NO entran: tienen que configurar lo que falte. Si ya tienen el 2FA, se les pide ese codigo
 *    antes de configurar nada.
 *  - Una cuenta no activa recibe siempre el rechazo generico, tambien un ADMIN sin factores: ni se le abre una configuracion.
 *  - Un ADMIN con solo el 3FA configura el 2FA y despues, al completar, se le pide su codigo del correo: ningun factor se salta.
 * Los secretos de estas cuentas son de relleno: el primer paso no los descifra. Los correos y el TOTP reales se prueban en
 * ConfiguracionFactoresIntegracionMongoTest.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class LoginPorRolIntegracionMongoTest extends IntegracionLoginBase {

    private static final String PREFIJO_EMAIL = "login-rol-";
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

    /** Lo que responde el primer paso del login. */
    enum Primero { SESION, SEGUNDO_FACTOR, TERCER_FACTOR, CONFIGURACION }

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

    // ------------------------------------------------------------------ matriz

    static Stream<Arguments> matriz() {
        return Stream.of(
                // rol, 2FA, 3FA, primer paso
                Arguments.of("CLIENTE", false, false, Primero.SESION),
                Arguments.of("CLIENTE", true, false, Primero.SEGUNDO_FACTOR),
                Arguments.of("CLIENTE", false, true, Primero.TERCER_FACTOR),
                Arguments.of("CLIENTE", true, true, Primero.SEGUNDO_FACTOR),
                Arguments.of("PREMIUM", false, false, Primero.SESION),
                Arguments.of("PREMIUM", true, false, Primero.SEGUNDO_FACTOR),
                Arguments.of("PREMIUM", false, true, Primero.TERCER_FACTOR),
                Arguments.of("PREMIUM", true, true, Primero.SEGUNDO_FACTOR),
                Arguments.of("VENDEDOR", false, false, Primero.CONFIGURACION),
                Arguments.of("VENDEDOR", true, false, Primero.SEGUNDO_FACTOR),
                Arguments.of("VENDEDOR", false, true, Primero.CONFIGURACION),
                Arguments.of("VENDEDOR", true, true, Primero.SEGUNDO_FACTOR),
                Arguments.of("ADMIN", false, false, Primero.CONFIGURACION),
                Arguments.of("ADMIN", true, false, Primero.SEGUNDO_FACTOR),
                Arguments.of("ADMIN", false, true, Primero.CONFIGURACION),
                Arguments.of("ADMIN", true, true, Primero.SEGUNDO_FACTOR));
    }

    @ParameterizedTest(name = "{0}, 2FA={1}, 3FA={2} -> {3}")
    @MethodSource("matriz")
    void primerPaso_segunElRolYLosFactoresDeLaCuenta(String rol, boolean dosFactores, boolean tercerFactor, Primero esperado)
            throws Exception { // CP-LOG-91 a CP-LOG-106
        ObjectId id = crearCuenta(rol, "ACTIVO", dosFactores, tercerFactor);

        MvcResult acceso = login(emailDe(id));

        String cuerpo = cuerpoDe(acceso);
        assertThat(acceso.getResponse().getStatus()).as(cuerpo).isEqualTo(200);
        switch (esperado) {
            case SESION -> {
                assertThat((String) JsonPath.read(cuerpo, "$.rol")).isEqualTo(rol);
                assertThat(estadoDe(sesionDe(acceso), "/api/auth/me")).isEqualTo(200);
            }
            case SEGUNDO_FACTOR -> assertSinSesion(acceso, "requiereSegundoFactor");
            case TERCER_FACTOR -> assertSinSesion(acceso, "requiereTercerFactor");
            case CONFIGURACION -> assertSinSesion(acceso, "configuracionRequerida");
        }
        if (esperado != Primero.SESION) {
            // Sin datos de la cuenta en la respuesta: ni el id, ni el correo, ni el rol
            assertThat(cuerpo).doesNotContain(id.toHexString(), emailDe(id), "\"rol\"");
        }
    }

    private void assertSinSesion(MvcResult acceso, String campo) throws Exception {
        assertThat((Boolean) JsonPath.read(cuerpoDe(acceso), "$." + campo)).isTrue();
        MockHttpSession sesion = sesionDe(acceso);
        if (sesion != null) {
            assertThat(estadoDe(sesion, "/api/auth/me")).isEqualTo(401);
            assertThat(estadoDe(sesion, "/api/factores")).isEqualTo(401);
            assertThat(estadoDe(sesion, "/api/admin/usuarios")).isEqualTo(401);
        }
    }

    // ------------------------------------------------------------------ otras reglas por rol

    @ParameterizedTest
    @EnumSource(value = com.esibuy.esibuy_backend.modelo.EstadoUsuario.class, names = {"DESACTIVADO", "BLOQUEADO"})
    void adminSinFactoresEnUnaCuentaNoActiva_recibeElRechazoGenericoYNingunaConfiguracion(
            com.esibuy.esibuy_backend.modelo.EstadoUsuario estado) throws Exception { // CP-LOG-107 y CP-LOG-108
        ObjectId id = crearCuenta("ADMIN", estado.name(), false, false);

        MvcResult acceso = login(emailDe(id));

        assertThat(acceso.getResponse().getStatus()).isEqualTo(401);
        assertThat(cuerpoDe(acceso)).doesNotContain("configuracionRequerida");
        // Ni siquiera con una sesion abierta de antes se puede tocar la configuracion
        assertThat(enviar("/api/auth/configuracion-factores/estado", sesionDe(acceso)).getResponse().getStatus()).isEqualTo(401);
    }

    @ParameterizedTest
    @EnumSource(value = com.esibuy.esibuy_backend.modelo.EstadoUsuario.class, names = {"EN_REVISION"})
    void adminSinFactoresEnRevision_conLaContrasenaCorrecta_recibeElAvisoDeRevisionYNoLaConfiguracion(
            com.esibuy.esibuy_backend.modelo.EstadoUsuario estado) throws Exception { // CP-LOG-109
        ObjectId id = crearCuenta("ADMIN", estado.name(), false, false);

        MvcResult acceso = login(emailDe(id));

        assertThat(acceso.getResponse().getStatus()).isEqualTo(403);
        assertThat((String) JsonPath.read(cuerpoDe(acceso), "$.codigo")).isEqualTo("CUENTA_EN_REVISION");
    }

    @Test
    void contrasenaIncorrectaDeUnAdminSinFactores_esElRechazoGenerico_yNoDelataQueExigeFactores() throws Exception { // CP-LOG-110
        ObjectId id = crearCuenta("ADMIN", "ACTIVO", false, false);

        MvcResult acceso = mockMvc.perform(post("/api/auth/login").with(csrf()).with(desdeUnaIpNueva())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + emailDe(id) + "\",\"contrasena\":\"Otra-Clave-Distinta-77!\"}")).andReturn();

        assertThat(acceso.getResponse().getStatus()).isEqualTo(401);
        assertThat(cuerpoDe(acceso)).doesNotContain("configuracion", "Factor");
    }

    @Test
    void adminConSoloElTercerFactor_configuraElSegundoYDespuesSePideSuCodigoDelCorreo() throws Exception { // CP-LOG-111
        ObjectId id = crearCuenta("ADMIN", "ACTIVO", false, true);
        MockHttpSession sesion = sesionDe(login(emailDe(id)));
        MvcResult qr = enviar("/api/auth/configuracion-factores/2fa/activacion", sesion);
        byte[] secreto = Base32.decodificar(JsonPath.read(cuerpoDe(qr), "$.secreto"));
        MvcResult confirmacion = enviar("/api/auth/configuracion-factores/2fa/confirmar", sesion,
                "{\"codigo\":\"" + totp.codigo(secreto, totp.pasoActual()) + "\"}");
        assertThat(confirmacion.getResponse().getStatus()).as(cuerpoDe(confirmacion)).isEqualTo(200);

        MvcResult completado = enviar("/api/auth/configuracion-factores/completar", sesion);

        // No hay sesion: ya tenia el 3FA y no se ha superado en esta configuracion, asi que se le pide su codigo
        assertThat(completado.getResponse().getStatus()).as(cuerpoDe(completado)).isEqualTo(200);
        assertThat((Boolean) JsonPath.read(cuerpoDe(completado), "$.requiereTercerFactor")).isTrue();
        assertThat(estadoDe(sesion, "/api/auth/me")).isEqualTo(401);
        String codigo = ultimoCodigoDelCorreo();
        MvcResult entrada = enviar("/api/auth/3fa/verificar", sesion, "{\"codigo\":\"" + codigo + "\"}");
        assertThat(entrada.getResponse().getStatus()).as(cuerpoDe(entrada)).isEqualTo(200);
        assertThat((String) JsonPath.read(cuerpoDe(entrada), "$.rol")).isEqualTo("ADMIN");
        assertThat(estadoDe(sesionDe(entrada), "/api/auth/me")).isEqualTo(200);
    }

    @Test
    void clienteSinFactores_noSeLeObligaANadaYSuSesionLoRefleja() throws Exception { // CP-LOG-112
        ObjectId id = crearCuenta("CLIENTE", "ACTIVO", false, false);
        MockHttpSession sesion = sesionDe(login(emailDe(id)));

        MvcResult estado = mockMvc.perform(get("/api/factores").session(sesion)).andReturn();

        assertThat((Boolean) JsonPath.read(cuerpoDe(estado), "$.dosFactoresObligatorio")).isFalse();
        assertThat((Boolean) JsonPath.read(cuerpoDe(estado), "$.tercerFactorObligatorio")).isFalse();
        assertThat((Boolean) JsonPath.read(cuerpoDe(estado), "$.puedeDesactivar")).isTrue();
        // Y no se le abre ninguna configuracion forzada
        assertThat(enviar("/api/auth/configuracion-factores/estado", sesion).getResponse().getStatus()).isEqualTo(401);
    }

    @Test
    void clienteNoPuedeUsarLaConfiguracionForzada_aunqueTengaUnaSesionAnonimaNueva() throws Exception { // CP-LOG-113
        ObjectId id = crearCuenta("CLIENTE", "ACTIVO", false, false);
        MvcResult acceso = login(emailDe(id));
        MockHttpSession sesion = sesionDe(acceso);

        for (String ruta : List.of("estado", "2fa/activacion", "3fa/enviar", "completar")) {
            assertThat(enviar("/api/auth/configuracion-factores/" + ruta, sesion).getResponse().getStatus()).as(ruta).isEqualTo(401);
        }
    }

    // ------------------------------------------------------------------ utilidades

    private String emailDe(ObjectId id) {
        return PREFIJO_EMAIL + id.toHexString() + "@ejemplo.es";
    }

    private ObjectId crearCuenta(String rol, String estado, boolean dosFactores, boolean tercerFactor) {
        ObjectId id = new ObjectId();
        Document cuenta = new Document("_id", id)
                .append("email", emailDe(id))
                .append("password", codificador.encode(CONTRASENA))
                .append("estado", estado)
                .append("rol", List.of(rol))
                .append("perfil", new Document("nombre", "Ana").append("apellidos", "Garcia"));
        if (dosFactores) {
            cuenta.append("dosFactores", new Document("activo", true)
                    .append("secretoCifrado", "1:" + UUID.randomUUID().toString().replace("-", ""))
                    .append("activadoEn", new Date()).append("codigosRecuperacion", List.of()));
        }
        if (tercerFactor) {
            cuenta.append("tercerFactor", new Document("activo", true).append("activadoEn", new Date()));
        }
        usuarios.insertOne(cuenta);
        return id;
    }

    private RequestPostProcessor desdeUnaIpNueva() {
        String ip = "192.0.2." + contadorIp.getAndIncrement();
        return peticion -> {
            peticion.setRemoteAddr(ip);
            return peticion;
        };
    }

    private MvcResult login(String email) throws Exception {
        return mockMvc.perform(post("/api/auth/login").with(csrf()).with(desdeUnaIpNueva())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"contrasena\":\"" + CONTRASENA + "\"}")).andReturn();
    }

    private MvcResult enviar(String ruta, MockHttpSession sesion) throws Exception {
        return enviar(ruta, sesion, null);
    }

    private MvcResult enviar(String ruta, MockHttpSession sesion, String cuerpo) throws Exception {
        var peticion = post(ruta).with(csrf()).with(desdeUnaIpNueva()).contentType(MediaType.APPLICATION_JSON);
        if (cuerpo != null) {
            peticion = peticion.content(cuerpo);
        }
        if (sesion != null) {
            peticion = peticion.session(sesion);
        }
        return mockMvc.perform(peticion).andReturn();
    }

    private static MockHttpSession sesionDe(MvcResult resultado) {
        return (MockHttpSession) resultado.getRequest().getSession(false);
    }

    private static String cuerpoDe(MvcResult resultado) throws Exception {
        return resultado.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private int estadoDe(MockHttpSession sesion, String ruta) throws Exception {
        return mockMvc.perform(get(ruta).session(sesion)).andReturn().getResponse().getStatus();
    }

    private String ultimoCodigoDelCorreo() throws Exception {
        long limite = System.currentTimeMillis() + 5000;
        List<String> codigos = codigosRecibidos();
        while (codigos.isEmpty() && System.currentTimeMillis() < limite) {
            Thread.sleep(25);
            codigos = codigosRecibidos();
        }
        assertThat(codigos).as("correos con codigo").isNotEmpty();
        return codigos.get(codigos.size() - 1);
    }

    private List<String> codigosRecibidos() {
        return correo.recibidos.stream().map(m -> CODIGO_DE_SEIS_CIFRAS.matcher(m.cuerpo()))
                .filter(Matcher::find).map(m -> m.group(1)).toList();
    }
}
