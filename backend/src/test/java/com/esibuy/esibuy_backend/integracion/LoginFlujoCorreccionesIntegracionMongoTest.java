package com.esibuy.esibuy_backend.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.esibuy.esibuy_backend.seguridad.EstablecedorSesion;
import com.esibuy.esibuy_backend.seguridad.GestorDesafioSegundoFactor;
import com.esibuy.esibuy_backend.servicio.Base32;
import com.esibuy.esibuy_backend.servicio.GeneradorTotp;
import com.jayway.jsonpath.JsonPath;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;

/**
 * HU-13, T13.5: flujo de inicio de sesion de punta a punta (seguridad real, MongoDB real y sesion real).
 *  - CP-LOG-40: una cuenta EN_REVISION con la contrasena correcta recibe el aviso (403 con codigo) y no obtiene sesion
 *    ni desafio 2FA; con la contrasena incorrecta recibe el 401 generico.
 *  - CP-LOG-41: un codigo 2FA incorrecto mantiene el paso (400); el quinto agota los intentos (401) y el usuario vuelve al
 *    inicio del login, donde puede empezar de nuevo y entrar con el codigo correcto. Sin sesion en ningun momento antes de
 *    acertar el codigo.
 *  - T13.6 (CP-LOG-42 y CP-LOG-43): respuestas genericas identicas y limites de fuerza bruta intactos.
 *  - T13.8 (CP-SEG-14): la contrasena sola de una cuenta con 2FA no da sesion autenticada; solo el codigo correcto.
 * Las cuentas con 2FA se preparan por la API, como lo haria la persona, y los codigos TOTP se calculan con el mismo
 * generador que el servidor.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class LoginFlujoCorreccionesIntegracionMongoTest extends IntegracionLoginBase {

    private static final String PREFIJO_EMAIL = "login-hu13-";
    private static final String CONTRASENA = "Clave-De-Prueba-42!";
    private static final String CODIGO_MALO = "000000";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private MongoTemplate mongo;
    @Autowired
    private PasswordEncoder codificador;
    @Autowired
    private GeneradorTotp totp;

    private MongoCollection<Document> usuarios;
    private final AtomicInteger contadorIp = new AtomicInteger(1);

    @BeforeEach
    void prepararColeccion() {
        usuarios = mongo.getCollection("usuarios");
    }

    @AfterEach
    void limpiar() {
        usuarios.deleteMany(Filters.regex("email", "^" + PREFIJO_EMAIL));
    }

    // ------------------------------------------------------------------ utilidades

    private record Cuenta(ObjectId id, String email) {
    }

    private record CuentaConDosFactores(Cuenta cuenta, byte[] secreto, long ultimoPaso) {
    }

    private Cuenta crearCuenta(String estado) {
        ObjectId id = new ObjectId();
        String email = PREFIJO_EMAIL + UUID.randomUUID() + "@ejemplo.es";
        usuarios.insertOne(new Document("_id", id)
                .append("email", email)
                .append("password", codificador.encode(CONTRASENA))
                .append("estado", estado)
                .append("rol", List.of("CLIENTE"))
                .append("perfil", new Document("nombre", "Ana").append("apellidos", "Garcia")));
        return new Cuenta(id, email);
    }

    // Cada peticion sale de una IP distinta: el limite por IP del login no debe intervenir en estas pruebas
    private RequestPostProcessor desdeUnaIpNueva() {
        String ip = "198.51.100." + contadorIp.getAndIncrement();
        return peticion -> {
            peticion.setRemoteAddr(ip);
            return peticion;
        };
    }

    private MvcResult login(String email, String contrasena) throws Exception {
        return mockMvc.perform(post("/api/auth/login").with(csrf()).with(desdeUnaIpNueva())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"contrasena\":\"" + contrasena + "\"}")).andReturn();
    }

    private static MockHttpSession sesionDe(MvcResult resultado) {
        return (MockHttpSession) resultado.getRequest().getSession(false);
    }

    private MvcResult verificar(MockHttpSession sesion, String codigo) throws Exception {
        return mockMvc.perform(post("/api/auth/2fa/verificar").session(sesion).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"codigo\":\"" + codigo + "\"}")).andReturn();
    }

    private MockHttpServletRequestBuilder postJson(String ruta, MockHttpSession sesion, String cuerpo) {
        return post(ruta).session(sesion).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(cuerpo);
    }

    private static String cuerpoDe(MvcResult resultado) throws Exception {
        return resultado.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private int estado(MockHttpSession sesion, String ruta) throws Exception {
        return mockMvc.perform(get(ruta).session(sesion)).andReturn().getResponse().getStatus();
    }

    /** Activa el 2FA por la API, como lo haria la persona. */
    private CuentaConDosFactores conDosFactores() throws Exception {
        Cuenta cuenta = crearCuenta("ACTIVO");
        MockHttpSession sesion = sesionDe(login(cuenta.email(), CONTRASENA));
        MvcResult inicio = mockMvc.perform(postJson("/api/2fa/activacion", sesion,
                "{\"contrasena\":\"" + CONTRASENA + "\"}")).andReturn();
        byte[] secreto = Base32.decodificar(JsonPath.read(cuerpoDe(inicio), "$.secreto"));
        long paso = totp.pasoActual();
        MvcResult confirmacion = mockMvc.perform(postJson("/api/2fa/activacion/confirmar", sesion,
                "{\"codigo\":\"" + totp.codigo(secreto, paso) + "\"}")).andReturn();
        assertThat(confirmacion.getResponse().getStatus()).as(cuerpoDe(confirmacion)).isEqualTo(200);
        return new CuentaConDosFactores(cuenta, secreto, paso);
    }

    // ------------------------------------------------------------------ CP-LOG-40

    @Test
    void cuentaEnRevision_conLaContrasenaCorrecta_recibeElAvisoSinSesionNiDesafio() throws Exception { // CP-LOG-40
        Cuenta cuenta = crearCuenta("EN_REVISION");

        MvcResult resultado = login(cuenta.email(), CONTRASENA);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(403);
        String cuerpo = cuerpoDe(resultado);
        assertThat((String) JsonPath.read(cuerpo, "$.codigo")).isEqualTo("CUENTA_EN_REVISION");
        assertThat((String) JsonPath.read(cuerpo, "$.mensaje")).containsIgnoringCase("revision");
        Map<String, Object> campos = JsonPath.read(cuerpo, "$");
        assertThat(campos.keySet()).containsExactlyInAnyOrder("codigo", "mensaje");
        assertThat(cuerpo).doesNotContain(cuenta.email(), cuenta.id().toHexString(), CONTRASENA)
                .doesNotContain("requiereSegundoFactor");
        // Sin sesion (ni autenticada ni con un desafio 2FA pendiente): el siguiente paso no existe
        assertThat(sesionDe(resultado)).isNull();
        // La cuenta sigue en revision: el login no cambia nada en la base
        assertThat(usuarios.find(Filters.eq("_id", cuenta.id())).first().getString("estado")).isEqualTo("EN_REVISION");
    }

    @Test
    void cuentaEnRevision_conLaContrasenaIncorrecta_recibeElRechazoGenericoSinMencionarLaRevision() throws Exception { // CP-LOG-40
        Cuenta cuenta = crearCuenta("EN_REVISION");

        MvcResult resultado = login(cuenta.email(), "Otra-Contrasena-99!");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(401);
        assertThat(cuerpoDe(resultado)).doesNotContainIgnoringCase("revision").doesNotContain("codigo");
        assertThat(sesionDe(resultado)).isNull();
    }

    // ------------------------------------------------------------------ CP-LOG-41

    @Test
    void conDosFactores_unCodigoIncorrectoMantieneElPaso_yAlAgotarLosIntentosSeVuelveAlInicio() throws Exception { // CP-LOG-41
        CuentaConDosFactores cuenta = conDosFactores();
        MvcResult primerPaso = login(cuenta.cuenta().email(), CONTRASENA);
        assertThat(primerPaso.getResponse().getStatus()).isEqualTo(200);
        MockHttpSession pendiente = sesionDe(primerPaso);

        // Del primero al cuarto codigo incorrecto: sigue en el paso del codigo, sin sesion
        for (int i = 1; i <= 4; i++) {
            MvcResult fallo = verificar(pendiente, CODIGO_MALO);
            assertThat(fallo.getResponse().getStatus()).as("intento %d", i).isEqualTo(400);
            assertThat((String) JsonPath.read(cuerpoDe(fallo), "$.errores.codigo[0]")).isEqualTo("CODIGO_INCORRECTO");
            assertThat(estado(pendiente, "/api/auth/me")).isEqualTo(401);
        }

        // El quinto agota el desafio: 401, se vuelve al inicio del login (ni siquiera el codigo bueno vale ya)
        MvcResult agotado = verificar(pendiente, CODIGO_MALO);
        assertThat(agotado.getResponse().getStatus()).isEqualTo(401);
        assertThat(cuerpoDe(agotado)).doesNotContain("errores", CODIGO_MALO);
        String codigoBueno = totp.codigo(cuenta.secreto(), cuenta.ultimoPaso() + 1);
        assertThat(verificar(pendiente, codigoBueno).getResponse().getStatus()).isEqualTo(401);
        assertThat(estado(pendiente, "/api/auth/me")).isEqualTo(401);

        // Empezar de nuevo desde la contrasena: pide otra vez el codigo y, con el correcto, entra
        MvcResult otroPrimerPaso = login(cuenta.cuenta().email(), CONTRASENA);
        assertThat(otroPrimerPaso.getResponse().getStatus()).isEqualTo(200);
        assertThat((Boolean) JsonPath.read(cuerpoDe(otroPrimerPaso), "$.requiereSegundoFactor")).isTrue();
        MvcResult entrada = verificar(sesionDe(otroPrimerPaso), codigoBueno);
        assertThat(entrada.getResponse().getStatus()).as(cuerpoDe(entrada)).isEqualTo(200);
        assertThat(estado(sesionDe(entrada), "/api/auth/me")).isEqualTo(200);
    }

    // ------------------------------------------------------------------ T13.8: sin sesion antes de completar el 2FA

    private static boolean tieneSesionAutenticada(MockHttpSession sesion) {
        return sesion != null
                && (sesion.getAttribute(EstablecedorSesion.ATRIBUTO_USUARIO) != null
                || sesion.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY) != null);
    }

    @Test
    void conDosFactores_nuncaHaySesionAutenticadaAntesDeAcertarElCodigo() throws Exception { // CP-SEG-14
        CuentaConDosFactores cuenta = conDosFactores();

        // Paso 1: solo hay un desafio pendiente, nunca los atributos de una sesion autenticada
        MvcResult primerPaso = login(cuenta.cuenta().email(), CONTRASENA);
        MockHttpSession pendiente = sesionDe(primerPaso);
        assertThat(pendiente).isNotNull();
        assertThat(pendiente.getAttribute(GestorDesafioSegundoFactor.ATRIBUTO_DESAFIO)).isNotNull();
        assertThat(tieneSesionAutenticada(pendiente)).isFalse();
        assertThat(cuerpoDe(primerPaso)).doesNotContain(cuenta.cuenta().id().toHexString(), "\"rol\"");
        for (String ruta : List.of("/api/auth/me", "/api/perfil", "/api/carrito", "/api/2fa")) {
            assertThat(estado(pendiente, ruta)).as(ruta).isEqualTo(401);
        }

        // Un codigo incorrecto tampoco la concede
        assertThat(verificar(pendiente, CODIGO_MALO).getResponse().getStatus()).isEqualTo(400);
        assertThat(tieneSesionAutenticada(pendiente)).isFalse();
        assertThat(estado(pendiente, "/api/auth/me")).isEqualTo(401);

        // Solo el codigo correcto crea la sesion, y es otra distinta de la pendiente
        MvcResult segundoPaso = verificar(pendiente, totp.codigo(cuenta.secreto(), cuenta.ultimoPaso() + 1));
        assertThat(segundoPaso.getResponse().getStatus()).as(cuerpoDe(segundoPaso)).isEqualTo(200);
        MockHttpSession definitiva = sesionDe(segundoPaso);
        assertThat(definitiva.getId()).isNotEqualTo(pendiente.getId());
        assertThat(tieneSesionAutenticada(definitiva)).isTrue();
        assertThat(definitiva.getAttribute(GestorDesafioSegundoFactor.ATRIBUTO_DESAFIO)).isNull();
        assertThat(estado(definitiva, "/api/auth/me")).isEqualTo(200);
        // La sesion pendiente ya no sirve: el desafio es de un solo uso
        assertThat(estado(pendiente, "/api/auth/me")).isEqualTo(401);
    }

    // ------------------------------------------------------------------ T13.6: genericos y limites

    @Test
    void elRechazoGenerico_esIdenticoParaCorreoInexistenteYParaCualquierEstadoConContrasenaIncorrecta() throws Exception { // CP-LOG-42
        MvcResult inexistente = login(PREFIJO_EMAIL + "no-existe@ejemplo.es", CONTRASENA);
        String esperado = cuerpoDe(inexistente);
        assertThat(inexistente.getResponse().getStatus()).isEqualTo(401);

        for (String estado : List.of("ACTIVO", "EN_REVISION", "DESACTIVADO", "BLOQUEADO")) {
            MvcResult resultado = login(crearCuenta(estado).email(), "Otra-Contrasena-99!");

            assertThat(resultado.getResponse().getStatus()).as(estado).isEqualTo(401);
            assertThat(cuerpoDe(resultado)).as(estado).isEqualTo(esperado);
            assertThat(sesionDe(resultado)).as(estado).isNull();
        }
        // Y las cuentas desactivada o bloqueada con la contrasena correcta tampoco revelan su estado
        for (String estado : List.of("DESACTIVADO", "BLOQUEADO")) {
            MvcResult resultado = login(crearCuenta(estado).email(), CONTRASENA);

            assertThat(resultado.getResponse().getStatus()).as(estado).isEqualTo(401);
            assertThat(cuerpoDe(resultado)).as(estado).isEqualTo(esperado);
        }
    }

    @Test
    void elAvisoDeRevisionNoSumaFallos_yElBloqueoPorFuerzaBrutaSigueSinRevelarElEstado() throws Exception { // CP-LOG-43
        Cuenta enRevision = crearCuenta("EN_REVISION");

        // La contrasena era buena: repetir el aviso no cuenta como intento fallido ni bloquea la cuenta
        for (int i = 1; i <= 8; i++) {
            assertThat(login(enRevision.email(), CONTRASENA).getResponse().getStatus()).as("aviso %d", i).isEqualTo(403);
        }

        // Cinco contrasenas incorrectas si bloquean temporalmente, como en cualquier otra cuenta
        for (int i = 1; i <= 5; i++) {
            assertThat(login(enRevision.email(), "Otra-Contrasena-99!").getResponse().getStatus()).isEqualTo(401);
        }
        MvcResult bloqueada = login(enRevision.email(), CONTRASENA);

        // 429 con Retry-After, tambien con la contrasena correcta, y sin mencionar la revision
        assertThat(bloqueada.getResponse().getStatus()).isEqualTo(429);
        assertThat(bloqueada.getResponse().getHeader("Retry-After")).isNotBlank();
        assertThat(cuerpoDe(bloqueada)).doesNotContainIgnoringCase("revision").doesNotContain("CUENTA_EN_REVISION");
    }
}
