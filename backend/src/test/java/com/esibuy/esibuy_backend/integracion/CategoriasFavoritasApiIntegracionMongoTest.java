package com.esibuy.esibuy_backend.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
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

/** T4.2, CP-FAV-02: API y filtros reales con usuarios y categorias del MongoDB aislado de pruebas. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class CategoriasFavoritasApiIntegracionMongoTest extends IntegracionLoginBase {

    private static final String PREFIJO = "cp-fav02-";
    private static final String RUTA = "/api/cliente/categorias-favoritas";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private MongoTemplate mongo;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private EstablecedorSesion establecedorSesion;

    private ObjectId categoriaA;
    private ObjectId categoriaB;

    private record Cuenta(ObjectId id, String email, Rol rol) {
    }

    private record TokenCsrf(String cabecera, String valor) {
    }

    @BeforeEach
    void crearCategoriasExistentes() {
        categoriaA = new ObjectId();
        categoriaB = new ObjectId();
        mongo.getCollection("categorias").insertMany(List.of(
                new Document("_id", categoriaA).append("nombre", PREFIJO + UUID.randomUUID()).append("descripcion", "Categoria A"),
                new Document("_id", categoriaB).append("nombre", PREFIJO + UUID.randomUUID()).append("descripcion", "Categoria B")));
    }

    @AfterEach
    void limpiarDatosDePrueba() {
        mongo.getCollection("usuarios").deleteMany(Filters.regex("email", "^" + PREFIJO));
        mongo.getCollection("categorias").deleteMany(Filters.regex("nombre", "^" + PREFIJO));
        SecurityContextHolder.clearContext();
    }

    private Cuenta crearCuenta(Rol rol) {
        Cuenta cuenta = new Cuenta(new ObjectId(), PREFIJO + UUID.randomUUID() + "@ejemplo.es", rol);
        mongo.getCollection("usuarios").insertOne(new Document("_id", cuenta.id())
                .append("email", cuenta.email()).append("password", "hash-de-prueba")
                .append("rol", List.of(rol.name())).append("estado", "ACTIVO")
                .append("perfil", new Document("nombre", "Ana").append("apellidos", "Garcia")
                        .append("dni", "12345678Z").append("telefono", "612345678"))
                .append("contrasenaCambiadaEn", new Date(0)).append("dosFactores", new Document("activo", false))
                .append("datoHeredado", new Document("valor", "se conserva aunque el modelo no lo conozca")));
        return cuenta;
    }

    private MockHttpSession sesion(Cuenta cuenta) {
        MockHttpServletRequest peticion = new MockHttpServletRequest();
        establecedorSesion.establecer(peticion,
                new ResultadoAutenticacion(cuenta.id().toHexString(), cuenta.email(), "Ana", cuenta.rol(), null));
        return (MockHttpSession) peticion.getSession(false);
    }

    private Document documento(Cuenta cuenta) {
        return mongo.getCollection("usuarios").find(Filters.eq("_id", cuenta.id())).first();
    }

    private static Document sinFavoritas(Document documento) {
        Document copia = new Document(documento);
        copia.remove("categoriasFavoritas");
        return copia;
    }

    private String cuerpo(List<String> ids) {
        return json.writeValueAsString(Map.of("categoriasFavoritas", ids));
    }

    private ResultActions guardar(Cuenta cuenta, List<String> ids) throws Exception {
        return mvc.perform(put(RUTA).session(sesion(cuenta)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo(ids)));
    }

    private TokenCsrf solicitarToken(MockHttpSession sesion) throws Exception {
        String respuesta = mvc.perform(get("/api/auth/csrf").session(sesion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.headerName").isNotEmpty())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        var datos = json.readTree(respuesta);
        return new TokenCsrf(datos.get("headerName").asText(), datos.get("token").asText());
    }

    private ResultActions guardarConToken(MockHttpSession sesion, TokenCsrf token, List<String> ids) throws Exception {
        return mvc.perform(put(RUTA).session(sesion).header(token.cabecera(), token.valor())
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo(ids)));
    }

    private void prepararSeleccion(Cuenta cuenta, ObjectId categoria) {
        mongo.getCollection("usuarios").updateOne(Filters.eq("_id", cuenta.id()),
                new Document("$set", new Document("categoriasFavoritas", List.of(categoria))));
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = {"CLIENTE", "PREMIUM"})
    void cpFav02_anadirVariasQuitarYVaciar_seConservaEntreSesionesSinCambiarOtrosDatos(Rol rol) throws Exception {
        Cuenta cuenta = crearCuenta(rol);
        Document original = documento(cuenta);
        mvc.perform(get(RUTA).session(sesion(cuenta))).andExpect(status().isOk())
                .andExpect(jsonPath("$.categoriasFavoritas").isEmpty());
        assertThat(documento(cuenta)).isEqualTo(original);

        guardar(cuenta, List.of(categoriaA.toHexString())).andExpect(status().isOk())
                .andExpect(jsonPath("$.categoriasFavoritas[0]").value(categoriaA.toHexString()));
        guardar(cuenta, List.of(categoriaA.toHexString(), categoriaB.toHexString())).andExpect(status().isOk());
        assertThat(documento(cuenta).getList("categoriasFavoritas", ObjectId.class)).containsExactly(categoriaA, categoriaB);
        mvc.perform(get(RUTA).session(sesion(cuenta))).andExpect(status().isOk())
                .andExpect(jsonPath("$.categoriasFavoritas.length()").value(2))
                .andExpect(jsonPath("$.categoriasFavoritas[1]").value(categoriaB.toHexString()));

        guardar(cuenta, List.of(categoriaA.toHexString(), categoriaB.toHexString())).andExpect(status().isOk());
        guardar(cuenta, List.of(categoriaB.toHexString())).andExpect(status().isOk());
        assertThat(documento(cuenta).getList("categoriasFavoritas", ObjectId.class)).containsExactly(categoriaB);
        guardar(cuenta, List.of()).andExpect(status().isOk());
        mvc.perform(get(RUTA).session(sesion(cuenta))).andExpect(status().isOk())
                .andExpect(jsonPath("$.categoriasFavoritas").isEmpty());
        assertThat(sinFavoritas(documento(cuenta))).isEqualTo(original);
    }

    @Test
    void cpFav02_unaCategoriaNoExiste_rechazaTodaLaPeticionYConservaLaSeleccion() throws Exception {
        Cuenta cuenta = crearCuenta(Rol.CLIENTE);
        guardar(cuenta, List.of(categoriaA.toHexString())).andExpect(status().isOk());
        Document original = documento(cuenta);

        guardar(cuenta, List.of(categoriaB.toHexString(), new ObjectId().toHexString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.categoriasFavoritas[0]").value("CATEGORIA_INEXISTENTE"));

        assertThat(documento(cuenta)).isEqualTo(original);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"invalido", "64b7f0c2a1b2c3d4e5f6071Z", "{\"$ne\":null}"})
    void cpFav02_idMalformado_noProduceActualizacionesParciales(String id) throws Exception {
        Cuenta cuenta = crearCuenta(Rol.CLIENTE);
        guardar(cuenta, List.of(categoriaA.toHexString())).andExpect(status().isOk());
        Document original = documento(cuenta);

        guardar(cuenta, Arrays.asList(categoriaB.toHexString(), id)).andExpect(status().isBadRequest());

        assertThat(documento(cuenta)).isEqualTo(original);
    }

    @Test
    void cpFav02_losParametrosNoPermitenLeerNiCambiarLasFavoritasDeOtroCliente() throws Exception {
        Cuenta propia = crearCuenta(Rol.CLIENTE);
        Cuenta ajena = crearCuenta(Rol.CLIENTE);
        guardar(ajena, List.of(categoriaA.toHexString())).andExpect(status().isOk());
        Document ajenoOriginal = documento(ajena);

        mvc.perform(put(RUTA).session(sesion(propia)).with(csrf()).param("idUsuario", ajena.id().toHexString())
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo(List.of(categoriaB.toHexString()))))
                .andExpect(status().isOk());
        mvc.perform(get(RUTA).session(sesion(propia)).param("idUsuario", ajena.id().toHexString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.categoriasFavoritas[0]").value(categoriaB.toHexString()));

        assertThat(documento(ajena)).isEqualTo(ajenoOriginal);
        assertThat(documento(propia).getList("categoriasFavoritas", ObjectId.class)).containsExactly(categoriaB);
    }

    @Test
    void cpFav02_unCuerpoConDatosAjenosALaSeleccion_noModificaNingunUsuario() throws Exception {
        Cuenta propia = crearCuenta(Rol.CLIENTE);
        Cuenta ajena = crearCuenta(Rol.PREMIUM);
        Document original = documento(propia);
        Document ajenoOriginal = documento(ajena);
        String manipulado = json.writeValueAsString(Map.of("categoriasFavoritas", List.of(categoriaA.toHexString()),
                "idUsuario", ajena.id().toHexString(), "rol", "ADMIN", "email", "otro@ejemplo.es"));

        mvc.perform(put(RUTA).session(sesion(propia)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(manipulado)).andExpect(status().isBadRequest());

        assertThat(documento(propia)).isEqualTo(original);
        assertThat(documento(ajena)).isEqualTo(ajenoOriginal);
    }

    @Test
    void cpFav02_sinCsrfOConTokenIncorrecto_devuelve403YConservaElDocumento() throws Exception {
        Cuenta cuenta = crearCuenta(Rol.CLIENTE);
        Document original = documento(cuenta);

        mvc.perform(put(RUTA).session(sesion(cuenta)).contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo(List.of(categoriaA.toHexString())))).andExpect(status().isForbidden());
        mvc.perform(put(RUTA).session(sesion(cuenta)).with(csrf().useInvalidToken()).contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo(List.of(categoriaA.toHexString())))).andExpect(status().isForbidden());

        assertThat(documento(cuenta)).isEqualTo(original);
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = {"VENDEDOR", "ADMIN"})
    void cpFav02_otroRol_noPuedeUtilizarLaApi(Rol rol) throws Exception {
        Cuenta cuenta = crearCuenta(rol);
        Document original = documento(cuenta);

        mvc.perform(get(RUTA).session(sesion(cuenta))).andExpect(status().isForbidden());
        guardar(cuenta, List.of(categoriaA.toHexString())).andExpect(status().isForbidden());

        assertThat(documento(cuenta)).isEqualTo(original);
    }

    @Test
    void cpFav02_sinSesion_devuelve401YConservaLosDatos() throws Exception {
        Cuenta cuenta = crearCuenta(Rol.CLIENTE);
        Document original = documento(cuenta);

        mvc.perform(get(RUTA)).andExpect(status().isUnauthorized());
        mvc.perform(put(RUTA).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo(List.of(categoriaA.toHexString())))).andExpect(status().isUnauthorized());

        assertThat(documento(cuenta)).isEqualTo(original);
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = {"CLIENTE", "PREMIUM"})
    void cpFav06_tokenRealDeLaSesion_permiteGestionarSoloLasFavoritasPropias(Rol rol) throws Exception {
        Cuenta propia = crearCuenta(rol);
        Cuenta ajena = crearCuenta(Rol.CLIENTE);
        prepararSeleccion(propia, categoriaA);
        prepararSeleccion(ajena, categoriaB);
        Document ajenoOriginal = documento(ajena);
        MockHttpSession sesion = sesion(propia);
        TokenCsrf token = solicitarToken(sesion);

        mvc.perform(get(RUTA).session(sesion).param("idUsuario", ajena.id().toHexString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoriasFavoritas[0]").value(categoriaA.toHexString()));
        mvc.perform(put(RUTA).session(sesion).header(token.cabecera(), token.valor())
                .param("idUsuario", ajena.id().toHexString()).contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo(List.of(categoriaB.toHexString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoriasFavoritas[0]").value(categoriaB.toHexString()));

        assertThat(documento(propia).getList("categoriasFavoritas", ObjectId.class)).containsExactly(categoriaB);
        assertThat(documento(ajena)).isEqualTo(ajenoOriginal);
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = {"CLIENTE", "PREMIUM"})
    void cpFav06_tokenAusenteIncorrectoODeOtraSesion_devuelve403SinCambiarFavoritas(Rol rol) throws Exception {
        Cuenta cuenta = crearCuenta(rol);
        prepararSeleccion(cuenta, categoriaA);
        Document original = documento(cuenta);
        MockHttpSession sesion = sesion(cuenta);
        TokenCsrf valido = solicitarToken(sesion);
        TokenCsrf otraSesion = solicitarToken(sesion(cuenta));
        List<String> seleccion = List.of(categoriaB.toHexString());

        mvc.perform(put(RUTA).session(sesion).contentType(MediaType.APPLICATION_JSON).content(cuerpo(seleccion)))
                .andExpect(status().isForbidden());
        assertThat(documento(cuenta)).isEqualTo(original);
        guardarConToken(sesion, new TokenCsrf(valido.cabecera(), "incorrecto"), seleccion)
                .andExpect(status().isForbidden());
        assertThat(documento(cuenta)).isEqualTo(original);
        guardarConToken(sesion, otraSesion, seleccion).andExpect(status().isForbidden());
        assertThat(documento(cuenta)).isEqualTo(original);
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = {"VENDEDOR", "ADMIN"})
    void cpFav06_unTokenRealNoDaPermisosDeClienteAOtrosRoles(Rol rol) throws Exception {
        Cuenta cuenta = crearCuenta(rol);
        Document original = documento(cuenta);
        MockHttpSession sesion = sesion(cuenta);
        TokenCsrf token = solicitarToken(sesion);

        mvc.perform(get(RUTA).session(sesion)).andExpect(status().isForbidden());
        guardarConToken(sesion, token, List.of(categoriaA.toHexString())).andExpect(status().isForbidden());

        assertThat(documento(cuenta)).isEqualTo(original);
    }

    @Test
    void cpFav06_unTokenRealSinAutenticacion_noPermiteLeerNiGuardar() throws Exception {
        Cuenta cuenta = crearCuenta(Rol.CLIENTE);
        prepararSeleccion(cuenta, categoriaA);
        Document original = documento(cuenta);
        MockHttpSession anonima = new MockHttpSession();
        TokenCsrf token = solicitarToken(anonima);

        mvc.perform(get(RUTA).session(anonima)).andExpect(status().isUnauthorized());
        guardarConToken(anonima, token, List.of(categoriaB.toHexString())).andExpect(status().isUnauthorized());

        assertThat(documento(cuenta)).isEqualTo(original);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"$ne\":null}", "64b7f0c2a1b2c3d4e5f60718\n", " 64b7f0c2a1b2c3d4e5f60718"})
    void cpFav06_idMalformadoConTokenReal_rechazaTodaLaSeleccion(String id) throws Exception {
        Cuenta cuenta = crearCuenta(Rol.CLIENTE);
        prepararSeleccion(cuenta, categoriaA);
        Document original = documento(cuenta);
        MockHttpSession sesion = sesion(cuenta);
        TokenCsrf token = solicitarToken(sesion);

        guardarConToken(sesion, token, List.of(categoriaB.toHexString(), id)).andExpect(status().isBadRequest());

        assertThat(documento(cuenta)).isEqualTo(original);
    }

    @Test
    void cpFav06_categoriaInexistenteConTokenReal_rechazaTodaLaSeleccion() throws Exception {
        Cuenta cuenta = crearCuenta(Rol.PREMIUM);
        prepararSeleccion(cuenta, categoriaA);
        Document original = documento(cuenta);
        MockHttpSession sesion = sesion(cuenta);
        TokenCsrf token = solicitarToken(sesion);

        guardarConToken(sesion, token, List.of(categoriaB.toHexString(), new ObjectId().toHexString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.categoriasFavoritas[0]").value("CATEGORIA_INEXISTENTE"));

        assertThat(documento(cuenta)).isEqualTo(original);
    }
}
