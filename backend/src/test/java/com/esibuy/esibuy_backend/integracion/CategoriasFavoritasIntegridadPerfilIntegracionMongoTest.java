package com.esibuy.esibuy_backend.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.seguridad.EstablecedorSesion;
import com.esibuy.esibuy_backend.servicio.ResultadoAutenticacion;
import com.mongodb.client.model.Filters;

import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class CategoriasFavoritasIntegridadPerfilIntegracionMongoTest extends IntegracionLoginBase {

    private static final String PREFIJO = "cp-fav07-";
    private static final String RUTA = "/api/cliente/categorias-favoritas";
    private static final Date FECHA = Date.from(Instant.parse("2026-01-01T10:00:00Z"));

    @Autowired
    private MockMvc mvc;
    @Autowired
    private MongoTemplate mongo;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private EstablecedorSesion establecedorSesion;

    private final List<ObjectId> cuentasCreadas = new ArrayList<>();
    private ObjectId categoriaA;
    private ObjectId categoriaB;

    private record Cuenta(ObjectId id, String email, Rol rol) {
    }

    private record Sesion(MockHttpSession sesion, String cabeceraCsrf, String tokenCsrf) {
    }

    private record DatosCuenta(Document usuario, List<Document> direcciones, List<Document> metodosPago) {
    }

    @BeforeEach
    void crearCategorias() {
        categoriaA = new ObjectId();
        categoriaB = new ObjectId();
        mongo.getCollection("categorias").insertMany(List.of(
                new Document("_id", categoriaA).append("nombre", PREFIJO + UUID.randomUUID()),
                new Document("_id", categoriaB).append("nombre", PREFIJO + UUID.randomUUID())));
    }

    @AfterEach
    void limpiarDatosDePrueba() {
        mongo.getCollection("direcciones").deleteMany(Filters.in("idUsuario", cuentasCreadas));
        mongo.getCollection("metodosPago").deleteMany(Filters.in("idCliente", cuentasCreadas));
        mongo.getCollection("usuarios").deleteMany(Filters.in("_id", cuentasCreadas));
        mongo.getCollection("categorias").deleteMany(Filters.in("_id", categoriaA, categoriaB));
        SecurityContextHolder.clearContext();
    }

    private Cuenta crearCuenta(Rol rol) {
        Cuenta cuenta = new Cuenta(new ObjectId(), PREFIJO + UUID.randomUUID() + "@ejemplo.es", rol);
        cuentasCreadas.add(cuenta.id());
        Document perfil = new Document("nombre", "Ana").append("apellidos", "Garcia")
                .append("dni", "12345678Z").append("telefono", "612345678")
                .append("fechaNacimiento", Date.from(Instant.parse("2000-05-15T00:00:00Z")))
                .append("imagen", "avatar-02")
                .append("preferenciasAnteriores", new Document("idioma", "es").append("avisos", false));
        Document dosFactores = new Document("activo", true)
                .append("secretoCifrado", "1:datos_cifrados_de_prueba").append("activadoEn", FECHA)
                .append("ultimoPaso", 123456L)
                .append("codigosRecuperacion", List.of(
                        new Document("hash", "a".repeat(64)).append("usado", false),
                        new Document("hash", "b".repeat(64)).append("usado", true).append("usadoEn", FECHA)));
        mongo.getCollection("usuarios").insertOne(new Document("_id", cuenta.id())
                .append("email", cuenta.email()).append("password", "hash-de-prueba-conservado")
                .append("rol", List.of(rol.name())).append("estado", "ACTIVO").append("perfil", perfil)
                .append("categoriasFavoritas", List.of(categoriaA)).append("contrasenaCambiadaEn", FECHA)
                .append("dosFactores", dosFactores)
                .append("datoHeredado", new Document("version", 7L).append("etiquetas", List.of("anterior", "activo")))
                .append("campoOpcionalHeredado", null));
        mongo.getCollection("direcciones").insertOne(new Document("_id", new ObjectId())
                .append("idUsuario", cuenta.id()).append("destinatario", "Ana Garcia")
                .append("calle", "Calle de prueba").append("numero", "12").append("pisoPuerta", "2B")
                .append("codigoPostal", "13001").append("ciudad", "Ciudad Real")
                .append("provincia", "Ciudad Real").append("predeterminada", true));
        mongo.getCollection("metodosPago").insertOne(new Document("_id", new ObjectId())
                .append("idCliente", cuenta.id()).append("titular", "Ana Garcia")
                .append("ultimosDigitos", "4242").append("caducidad", "12/30").append("creadoEn", FECHA));
        return cuenta;
    }

    private Sesion iniciarSesion(Cuenta cuenta) throws Exception {
        MockHttpServletRequest peticion = new MockHttpServletRequest();
        establecedorSesion.establecer(peticion,
                new ResultadoAutenticacion(cuenta.id().toHexString(), cuenta.email(), "Ana", cuenta.rol(), "avatar-02"));
        MockHttpSession sesion = (MockHttpSession) peticion.getSession(false);
        String respuesta = mvc.perform(get("/api/auth/csrf").session(sesion)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        var token = json.readTree(respuesta);
        return new Sesion(sesion, token.get("headerName").asText(), token.get("token").asText());
    }

    private DatosCuenta consultarDatos(Cuenta cuenta) {
        Document usuario = mongo.getCollection("usuarios").find(Filters.eq("_id", cuenta.id())).first();
        assertThat(usuario).isNotNull();
        List<Document> direcciones = mongo.getCollection("direcciones").find(Filters.eq("idUsuario", cuenta.id()))
                .sort(new Document("_id", 1)).into(new ArrayList<>());
        List<Document> metodos = mongo.getCollection("metodosPago").find(Filters.eq("idCliente", cuenta.id()))
                .sort(new Document("_id", 1)).into(new ArrayList<>());
        return new DatosCuenta(usuario, direcciones, metodos);
    }

    private static Document sinFavoritas(Document documento) {
        Document copia = new Document(documento);
        copia.remove("categoriasFavoritas");
        return copia;
    }

    private ResultActions guardar(Sesion sesion, Map<String, ?> cuerpo) throws Exception {
        return mvc.perform(put(RUTA).session(sesion.sesion()).header(sesion.cabeceraCsrf(), sesion.tokenCsrf())
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(cuerpo)));
    }

    private String consultarPerfil(Sesion sesion) throws Exception {
        return mvc.perform(get("/api/perfil").session(sesion.sesion())).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = {"CLIENTE", "PREMIUM"})
    void cpFav07_anadirRepetirQuitarYVaciar_soloCambiaCategoriasFavoritas(Rol rol) throws Exception {
        Cuenta propia = crearCuenta(rol);
        Cuenta ajena = crearCuenta(rol == Rol.CLIENTE ? Rol.PREMIUM : Rol.CLIENTE);
        DatosCuenta antes = consultarDatos(propia);
        DatosCuenta ajenosAntes = consultarDatos(ajena);
        Sesion sesion = iniciarSesion(propia);
        var perfilAntes = json.readTree(consultarPerfil(sesion));
        List<List<String>> selecciones = List.of(
                List.of(categoriaA.toHexString(), categoriaB.toHexString()),
                List.of(categoriaA.toHexString(), categoriaB.toHexString()),
                List.of(categoriaB.toHexString()), List.of());

        for (List<String> seleccion : selecciones) {
            Map<String, List<String>> cuerpo = Map.of("categoriasFavoritas", seleccion);
            String respuesta = guardar(sesion, cuerpo).andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertThat(json.readTree(respuesta)).isEqualTo(json.readTree(json.writeValueAsString(cuerpo)));

            DatosCuenta despues = consultarDatos(propia);
            assertThat(despues.usuario().getList("categoriasFavoritas", ObjectId.class))
                    .containsExactlyElementsOf(seleccion.stream().map(ObjectId::new).toList());
            assertThat(sinFavoritas(despues.usuario())).isEqualTo(sinFavoritas(antes.usuario()));
            assertThat(despues.direcciones()).isEqualTo(antes.direcciones());
            assertThat(despues.metodosPago()).isEqualTo(antes.metodosPago());
            assertThat(consultarDatos(ajena)).isEqualTo(ajenosAntes);
            assertThat(json.readTree(consultarPerfil(sesion))).isEqualTo(perfilAntes);
        }
    }

    private static Stream<Arguments> propiedadesProtegidas() {
        Map<String, Object> cambios = Map.ofEntries(
                Map.entry("email", "cambiado@ejemplo.es"),
                Map.entry("password", "hash-manipulado"),
                Map.entry("passwordHash", "hash-manipulado"),
                Map.entry("rol", List.of("ADMIN")),
                Map.entry("roles", List.of("ADMIN")),
                Map.entry("estado", "BLOQUEADO"),
                Map.entry("perfil", new Document("nombre", "Otro nombre").append("apellidos", "Otros apellidos")
                        .append("dni", "87654321X").append("telefono", "698765432")
                        .append("fechaNacimiento", "1990-01-01").append("imagen", "avatar-03")),
                Map.entry("contrasenaCambiadaEn", "2030-01-01T00:00:00Z"),
                Map.entry("dosFactores", new Document("activo", false)),
                Map.entry("id", "64b7f0c2a1b2c3d4e5f60002"),
                Map.entry("idUsuario", "64b7f0c2a1b2c3d4e5f60002"));
        return Stream.of(Rol.CLIENTE, Rol.PREMIUM).flatMap(rol -> cambios.entrySet().stream()
                .map(cambio -> Arguments.of(rol, cambio.getKey(), cambio.getValue())));
    }

    @ParameterizedTest(name = "CP-FAV-07: {0}, propiedad {1}")
    @MethodSource("propiedadesProtegidas")
    void cpFav07_asignacionMasiva_rechazaLaPeticionSinModificarNingunDato(Rol rol, String campo, Object valor)
            throws Exception {
        Cuenta propia = crearCuenta(rol);
        Cuenta ajena = crearCuenta(Rol.CLIENTE);
        DatosCuenta antes = consultarDatos(propia);
        DatosCuenta ajenosAntes = consultarDatos(ajena);
        Sesion sesion = iniciarSesion(propia);
        Object valorSolicitado = campo.equals("id") || campo.equals("idUsuario") ? ajena.id().toHexString() : valor;
        Document cuerpo = new Document("categoriasFavoritas", List.of(categoriaB.toHexString()))
                .append(campo, valorSolicitado);

        guardar(sesion, cuerpo).andExpect(status().isBadRequest());

        assertThat(consultarDatos(propia)).isEqualTo(antes);
        assertThat(consultarDatos(ajena)).isEqualTo(ajenosAntes);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"invalido", "000000000000000000000000"})
    void cpFav07_seleccionInvalida_conservaFavoritasYTodosLosDemasDatos(String id) throws Exception {
        Cuenta propia = crearCuenta(Rol.PREMIUM);
        Cuenta ajena = crearCuenta(Rol.CLIENTE);
        DatosCuenta antes = consultarDatos(propia);
        DatosCuenta ajenosAntes = consultarDatos(ajena);
        Sesion sesion = iniciarSesion(propia);
        if (id != null && ObjectId.isValid(id)) {
            assertThat(mongo.getCollection("categorias").countDocuments(Filters.eq("_id", new ObjectId(id)))).isZero();
        }

        guardar(sesion, Map.of("categoriasFavoritas", Arrays.asList(categoriaB.toHexString(), id)))
                .andExpect(status().isBadRequest());

        assertThat(consultarDatos(propia)).isEqualTo(antes);
        assertThat(consultarDatos(ajena)).isEqualTo(ajenosAntes);
    }
}
