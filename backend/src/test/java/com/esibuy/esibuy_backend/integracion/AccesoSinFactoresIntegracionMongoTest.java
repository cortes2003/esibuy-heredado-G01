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
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.esibuy.esibuy_backend.servicio.Base32;
import com.esibuy.esibuy_backend.servicio.EnviadorCorreo;
import com.esibuy.esibuy_backend.servicio.GeneradorTotp;
import com.esibuy.esibuy_backend.servicio.MensajeCorreo;
import com.jayway.jsonpath.JsonPath;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Updates;

/**
 * HU-14, T14.7: nadie accede a una cuenta ADMIN o VENDEDOR sin completar TODOS sus factores, y se prueba atacando el flujo, con
 * MongoDB real y los correos grabados. Casos CP-SEG-23 a CP-SEG-34. Intentos que NO deben funcionar:
 *  - Entrar con solo la contrasena, o con la contrasena y el codigo de la aplicacion pero sin el del correo (la sesion del paso
 *    intermedio no da acceso a nada, ni a /api/auth/me ni a /api/factores ni a /api/admin).
 *  - Saltarse un paso llamando al siguiente directamente (el del correo sin pasar por el de la aplicacion, o por la contrasena).
 *  - Reutilizar un codigo: el del correo vale una vez; el de la aplicacion no vale dos veces; el del correo de un inicio de sesion
 *    anterior no vale en el siguiente.
 *  - Seguir tras agotar los intentos (el codigo correcto despues del quinto fallo ya no vale).
 *  - Usar el codigo de otro desafio (el de configurar, o el de otra persona, que vive en otra sesion).
 *  - Conservar la sesion cuando la cuenta deja de estar activa entre el ultimo factor y el primer acceso.
 * Y lo que SI debe pasar: al completar el ultimo factor la sesion cambia de identificador (sin fijacion de sesion).
 * La caducidad de los 10 minutos del codigo se prueba con reloj controlado en ServicioTercerFactorTest (CP-3FA-25 y 26).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class AccesoSinFactoresIntegracionMongoTest extends IntegracionLoginBase {

    private static final String PREFIJO_EMAIL = "acceso-factores-";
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

    /** Un administrador con los dos factores ya configurados por la API, y lo que hace falta para entrar despues. */
    private record Administrador(ObjectId id, String email, byte[] secreto, long ultimoPaso) {
    }

    private RequestPostProcessor desdeUnaIpNueva() {
        String ip = "198.18.0." + contadorIp.getAndIncrement();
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

    private static String codigo(String valor) {
        return "{\"codigo\":\"" + valor + "\"}";
    }

    private List<String> codigosRecibidos() {
        return correo.recibidos.stream().map(m -> CODIGO_DE_SEIS_CIFRAS.matcher(m.cuerpo()))
                .filter(Matcher::find).map(m -> m.group(1)).toList();
    }

    /** Espera (los correos van en segundo plano) hasta que haya `n` correos con un codigo y devuelve el n-esimo. */
    private String codigoDelCorreo(int n) throws Exception {
        await().atMost(Duration.ofSeconds(5)).pollInterval(Duration.ofMillis(25)).until(() -> codigosRecibidos().size() >= n);
        List<String> codigos = codigosRecibidos();
        assertThat(codigos).as("correos con codigo").hasSizeGreaterThanOrEqualTo(n);
        return codigos.get(n - 1);
    }

    private static String distintoDe(String codigo) {
        return codigo.equals("000000") ? "000001" : "000000";
    }

    /** Da de alta un ADMIN sin factores y se los configura por la API de configuracion, como lo haria la persona. */
    private Administrador administradorConFactores() throws Exception {
        ObjectId id = new ObjectId();
        String email = PREFIJO_EMAIL + UUID.randomUUID() + "@ejemplo.es";
        usuarios.insertOne(new Document("_id", id).append("email", email)
                .append("password", codificador.encode(CONTRASENA)).append("estado", "ACTIVO")
                .append("rol", List.of("ADMIN"))
                .append("perfil", new Document("nombre", "Ana").append("apellidos", "Garcia")));
        MockHttpSession configuracion = sesionDe(login(email));
        MvcResult qr = enviar("/api/auth/configuracion-factores/2fa/activacion", configuracion, null);
        byte[] secreto = Base32.decodificar(JsonPath.read(cuerpoDe(qr), "$.secreto"));
        long paso = totp.pasoActual();
        enviar("/api/auth/configuracion-factores/2fa/confirmar", configuracion, codigo(totp.codigo(secreto, paso)));
        enviar("/api/auth/configuracion-factores/3fa/enviar", configuracion, null);
        enviar("/api/auth/configuracion-factores/3fa/confirmar", configuracion, codigo(codigoDelCorreo(1)));
        MvcResult completado = enviar("/api/auth/configuracion-factores/completar", configuracion, null);
        assertThat(completado.getResponse().getStatus()).as(cuerpoDe(completado)).isEqualTo(200);
        correo.recibidos.clear();
        return new Administrador(id, email, secreto, paso);
    }

    /** Primer paso (contrasena) y segundo (codigo de la aplicacion): deja la sesion esperando el codigo del correo. */
    private MockHttpSession hastaElCodigoDelCorreo(Administrador admin, long paso) throws Exception {
        MockHttpSession sesion = sesionDe(login(admin.email()));
        MvcResult totpCorrecto = enviar("/api/auth/2fa/verificar", sesion, codigo(totp.codigo(admin.secreto(), paso)));
        assertThat(totpCorrecto.getResponse().getStatus()).as(cuerpoDe(totpCorrecto)).isEqualTo(200);
        assertThat((Boolean) JsonPath.read(cuerpoDe(totpCorrecto), "$.requiereTercerFactor")).isTrue();
        return sesion;
    }

    private void assertSinAcceso(MockHttpSession sesion) throws Exception {
        assertThat(estadoDe(sesion, "/api/auth/me")).isEqualTo(401);
        assertThat(estadoDe(sesion, "/api/factores")).isEqualTo(401);
        assertThat(estadoDe(sesion, "/api/admin/usuarios")).isEqualTo(401);
    }

    // ------------------------------------------------------------------ casos

    @Test
    void conSoloLaContrasena_unAdminConFactoresNoObtieneAcceso() throws Exception { // CP-SEG-23
        Administrador admin = administradorConFactores();

        MvcResult acceso = login(admin.email());

        assertThat((Boolean) JsonPath.read(cuerpoDe(acceso), "$.requiereSegundoFactor")).isTrue();
        assertSinAcceso(sesionDe(acceso));
    }

    @Test
    void conLaContrasenaYElCodigoDeLaAplicacionPeroSinElDelCorreo_tampocoHayAcceso() throws Exception { // CP-SEG-24
        Administrador admin = administradorConFactores();

        MockHttpSession sesion = hastaElCodigoDelCorreo(admin, admin.ultimoPaso() + 1);

        assertSinAcceso(sesion);
    }

    @Test
    void saltarseElPasoDeLaAplicacion_llamandoDirectamenteAlDelCorreo_noFunciona() throws Exception { // CP-SEG-25
        Administrador admin = administradorConFactores();
        MockHttpSession sesion = sesionDe(login(admin.email()));

        // Se intenta el paso del correo (y su reenvio) sin haber pasado por el de la aplicacion: no hay desafio del correo
        MvcResult verificar = enviar("/api/auth/3fa/verificar", sesion, codigo("123456"));
        MvcResult reenviar = enviar("/api/auth/3fa/reenviar", sesion, null);

        assertThat(verificar.getResponse().getStatus()).isEqualTo(401);
        assertThat(reenviar.getResponse().getStatus()).isEqualTo(401);
        assertSinAcceso(sesion);
        await().during(Duration.ofMillis(150)).atMost(Duration.ofSeconds(2)).until(() -> correo.recibidos.isEmpty());
        assertThat(correo.recibidos).isEmpty();
    }

    @Test
    void saltarseLaContrasena_llamandoDirectamenteALosPasosPosteriores_noFunciona() throws Exception { // CP-SEG-26
        Administrador admin = administradorConFactores();

        for (String ruta : List.of("/api/auth/2fa/verificar", "/api/auth/3fa/verificar")) {
            assertThat(enviar(ruta, null, codigo(totp.codigo(admin.secreto(), admin.ultimoPaso() + 1))).getResponse().getStatus())
                    .as(ruta).isEqualTo(401);
        }
        assertThat(enviar("/api/auth/3fa/reenviar", null, null).getResponse().getStatus()).isEqualTo(401);
    }

    @Test
    void elCodigoDelCorreoValeUnaSolaVez() throws Exception { // CP-SEG-27
        Administrador admin = administradorConFactores();
        MockHttpSession sesion = hastaElCodigoDelCorreo(admin, admin.ultimoPaso() + 1);
        String codigoBueno = codigoDelCorreo(1);

        MvcResult primera = enviar("/api/auth/3fa/verificar", sesion, codigo(codigoBueno));
        assertThat(primera.getResponse().getStatus()).as(cuerpoDe(primera)).isEqualTo(200);

        // Repetir el mismo codigo con la sesion de antes (ya invalida) o con una nueva sin desafio: 401
        assertThat(enviar("/api/auth/3fa/verificar", sesion, codigo(codigoBueno)).getResponse().getStatus()).isEqualTo(401);
        assertThat(enviar("/api/auth/3fa/verificar", sesionDe(login(admin.email())), codigo(codigoBueno)).getResponse().getStatus())
                .isEqualTo(401);
    }

    @Test
    void elCodigoDelCorreoDeUnInicioDeSesionAnterior_noValeEnElSiguiente() throws Exception { // CP-SEG-28
        // Un cliente con solo el 3FA (sin TOTP) para poder iniciar sesion dos veces seguidas: un TOTP no vale dos veces
        ObjectId id = new ObjectId();
        String email = PREFIJO_EMAIL + UUID.randomUUID() + "@ejemplo.es";
        usuarios.insertOne(new Document("_id", id).append("email", email)
                .append("password", codificador.encode(CONTRASENA)).append("estado", "ACTIVO")
                .append("rol", List.of("CLIENTE"))
                .append("perfil", new Document("nombre", "Ana").append("apellidos", "Garcia"))
                .append("tercerFactor", new Document("activo", true).append("activadoEn", new java.util.Date())));
        login(email);
        String codigoViejo = codigoDelCorreo(1);

        // Segundo inicio de sesion (otra sesion): llega otro codigo, y el viejo no vale
        MockHttpSession segunda = sesionDe(login(email));
        String codigoNuevo = codigoDelCorreo(2);
        MvcResult conElViejo = enviar("/api/auth/3fa/verificar", segunda, codigo(codigoViejo));

        if (!codigoViejo.equals(codigoNuevo)) {
            assertThat(conElViejo.getResponse().getStatus()).isEqualTo(400);
            assertThat((String) JsonPath.read(cuerpoDe(conElViejo), "$.errores.codigo[0]")).isEqualTo("CODIGO_INCORRECTO");
        }
        assertSinAcceso(segunda);
    }

    @Test
    void tras_elQuintoCodigoIncorrecto_ElCorrectoYaNoVale_yHayQueEmpezarDeNuevo() throws Exception { // CP-SEG-29
        Administrador admin = administradorConFactores();
        MockHttpSession sesion = hastaElCodigoDelCorreo(admin, admin.ultimoPaso() + 1);
        String bueno = codigoDelCorreo(1);
        String malo = distintoDe(bueno);

        for (int i = 0; i < 4; i++) {
            assertThat(enviar("/api/auth/3fa/verificar", sesion, codigo(malo)).getResponse().getStatus()).isEqualTo(400);
        }
        assertThat(enviar("/api/auth/3fa/verificar", sesion, codigo(malo)).getResponse().getStatus()).isEqualTo(401);

        assertThat(enviar("/api/auth/3fa/verificar", sesion, codigo(bueno)).getResponse().getStatus()).isEqualTo(401);
        assertSinAcceso(sesion);
    }

    @Test
    void elCodigoDeLaAplicacionNoValeDosVeces_niSirveParaSaltarseElDelCorreo() throws Exception { // CP-SEG-30
        Administrador admin = administradorConFactores();
        long paso = admin.ultimoPaso() + 1;
        hastaElCodigoDelCorreo(admin, paso);

        // El mismo codigo en otro inicio de sesion: ya se gasto
        MockHttpSession otra = sesionDe(login(admin.email()));
        MvcResult repetido = enviar("/api/auth/2fa/verificar", otra, codigo(totp.codigo(admin.secreto(), paso)));

        assertThat(repetido.getResponse().getStatus()).isEqualTo(400);
        assertThat((String) JsonPath.read(cuerpoDe(repetido), "$.errores.codigo[0]")).isEqualTo("CODIGO_INCORRECTO");
        assertSinAcceso(otra);
    }

    @Test
    void elCodigoDeOtraPersonaNoVale() throws Exception { // CP-SEG-31
        Administrador admin = administradorConFactores();
        // Otra persona con un inicio de sesion en curso: su codigo vive en SU sesion
        Administrador otro = administradorConFactores();
        correo.recibidos.clear();
        MockHttpSession deOtro = hastaElCodigoDelCorreo(otro, otro.ultimoPaso() + 1);
        String codigoDeOtro = codigoDelCorreo(1);
        assertThat(deOtro).isNotNull();

        MockHttpSession miSesion = hastaElCodigoDelCorreo(admin, admin.ultimoPaso() + 1);
        MvcResult conElCodigoAjeno = enviar("/api/auth/3fa/verificar", miSesion, codigo(codigoDeOtro));

        assertThat(conElCodigoAjeno.getResponse().getStatus()).isEqualTo(400);
        assertSinAcceso(miSesion);
    }

    @Test
    void siLaCuentaDejaDeEstarActivaEntreElUltimoFactorYElAcceso_noSeConservaLaSesion() throws Exception { // CP-SEG-32
        Administrador admin = administradorConFactores();
        MockHttpSession sesion = hastaElCodigoDelCorreo(admin, admin.ultimoPaso() + 1);
        String codigoBueno = codigoDelCorreo(1);
        usuarios.updateOne(Filters.eq("_id", admin.id()), Updates.set("estado", "BLOQUEADO"));

        MvcResult entrada = enviar("/api/auth/3fa/verificar", sesion, codigo(codigoBueno));

        // Aunque el codigo sea el correcto, la cuenta bloqueada pierde la sesion en la primera peticion autenticada
        MockHttpSession sesionNueva = sesionDe(entrada);
        if (sesionNueva != null) {
            assertThat(estadoDe(sesionNueva, "/api/auth/me")).isEqualTo(401);
            assertThat(estadoDe(sesionNueva, "/api/admin/usuarios")).isEqualTo(401);
        }
    }

    @Test
    void unaSesionCompletaDejaDeValerEnCuantoLaCuentaSeBloquea() throws Exception { // CP-SEG-33
        Administrador admin = administradorConFactores();
        MockHttpSession sesion = hastaElCodigoDelCorreo(admin, admin.ultimoPaso() + 1);
        MockHttpSession activa = sesionDe(enviar("/api/auth/3fa/verificar", sesion, codigo(codigoDelCorreo(1))));
        assertThat(estadoDe(activa, "/api/auth/me")).isEqualTo(200);

        usuarios.updateOne(Filters.eq("_id", admin.id()), Updates.set("estado", "BLOQUEADO"));

        assertThat(estadoDe(activa, "/api/auth/me")).isEqualTo(401);
    }

    @Test
    void alCompletarElUltimoFactor_laSesionCambiaDeIdentificador() throws Exception { // CP-SEG-34
        Administrador admin = administradorConFactores();
        MockHttpSession pendiente = hastaElCodigoDelCorreo(admin, admin.ultimoPaso() + 1);
        String idAntes = pendiente.getId();

        MvcResult entrada = enviar("/api/auth/3fa/verificar", pendiente, codigo(codigoDelCorreo(1)));

        assertThat(entrada.getResponse().getStatus()).as(cuerpoDe(entrada)).isEqualTo(200);
        assertThat(sesionDe(entrada).getId()).isNotEqualTo(idAntes);
        assertThat(estadoDe(sesionDe(entrada), "/api/auth/me")).isEqualTo(200);
    }
}
