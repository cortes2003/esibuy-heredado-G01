package com.esibuy.esibuy_backend.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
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

/** T4.3, CP-FAV-03: borrado autorizado y limpieza de referencias con MongoDB y filtros reales. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class CategoriaEliminacionFavoritasIntegracionMongoTest extends IntegracionLoginBase {

    private static final String PREFIJO = "cp-fav03-";
    private static final String RUTA_CATEGORIAS = "/api/admin/categorias/";
    private static final String RUTA_FAVORITAS = "/api/cliente/categorias-favoritas";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private MongoTemplate mongo;
    @Autowired
    private EstablecedorSesion establecedorSesion;

    private ObjectId eliminada;
    private ObjectId conservadaA;
    private ObjectId conservadaB;
    private Cuenta admin;

    private record Cuenta(ObjectId id, String email, Rol rol) {
    }

    @BeforeEach
    void prepararCategoriasYAdministrador() {
        eliminada = new ObjectId();
        conservadaA = new ObjectId();
        conservadaB = new ObjectId();
        mongo.getCollection("categorias").insertMany(List.of(
                categoria(eliminada), categoria(conservadaA), categoria(conservadaB)));
        admin = crearCuenta(Rol.ADMIN, null);
    }

    private static Document categoria(ObjectId id) {
        return new Document("_id", id).append("nombre", PREFIJO + UUID.randomUUID()).append("descripcion", "Prueba");
    }

    private Cuenta crearCuenta(Rol rol, List<ObjectId> favoritas) {
        Cuenta cuenta = new Cuenta(new ObjectId(), PREFIJO + UUID.randomUUID() + "@ejemplo.es", rol);
        Document usuario = new Document("_id", cuenta.id()).append("email", cuenta.email())
                .append("password", "hash-de-prueba").append("rol", List.of(rol.name())).append("estado", "ACTIVO")
                .append("perfil", new Document("nombre", "Ana").append("apellidos", "Garcia")
                        .append("dni", "12345678Z").append("telefono", "612345678"))
                .append("contrasenaCambiadaEn", new Date(0)).append("dosFactores", new Document("activo", false))
                .append("datoHeredado", new Document("valor", "se conserva"));
        if (favoritas != null) {
            usuario.append("categoriasFavoritas", favoritas);
        }
        mongo.getCollection("usuarios").insertOne(usuario);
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

    private ResultActions guardarFavoritas(Cuenta cuenta, List<ObjectId> categorias) throws Exception {
        String cuerpo = new Document("categoriasFavoritas", categorias.stream().map(ObjectId::toHexString).toList())
                .toJson();
        return mvc.perform(put(RUTA_FAVORITAS).session(sesion(cuenta)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private static Document sinFavoritas(Document documento) {
        Document copia = new Document(documento);
        copia.remove("categoriasFavoritas");
        return copia;
    }

    @AfterEach
    void limpiarDatosDePrueba() {
        mongo.getCollection("usuarios").deleteMany(Filters.regex("email", "^" + PREFIJO));
        mongo.getCollection("categorias").deleteMany(Filters.regex("nombre", "^" + PREFIJO));
        mongo.getCollection("productos").deleteMany(Filters.regex("nombre", "^" + PREFIJO));
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 4})
    void cpFav03_borrarCategoria_retiraReferenciasYConservaTodosLosDemasDatos(int cantidad) throws Exception {
        List<Cuenta> afectados = new ArrayList<>();
        List<Document> originales = new ArrayList<>();
        for (int i = 0; i < cantidad; i++) {
            Cuenta cuenta = crearCuenta(i % 2 == 0 ? Rol.CLIENTE : Rol.PREMIUM,
                    List.of(conservadaA, eliminada, conservadaB));
            afectados.add(cuenta);
            originales.add(documento(cuenta));
        }
        Cuenta sinRelacion = crearCuenta(Rol.CLIENTE, List.of(conservadaA));
        Cuenta vacia = crearCuenta(Rol.PREMIUM, List.of());
        Cuenta antigua = crearCuenta(Rol.CLIENTE, null);
        Document sinRelacionAntes = documento(sinRelacion);
        Document vaciaAntes = documento(vacia);
        Document antiguaAntes = documento(antigua);
        Document adminAntes = documento(admin);

        mvc.perform(delete(RUTA_CATEGORIAS + eliminada.toHexString()).session(sesion(admin)).with(csrf()))
                .andExpect(status().isNoContent());

        assertThat(mongo.getCollection("categorias").find(Filters.eq("_id", eliminada)).first()).isNull();
        assertThat(mongo.getCollection("categorias").countDocuments(Filters.in("_id", conservadaA, conservadaB)))
                .isEqualTo(2);
        assertThat(mongo.getCollection("usuarios").countDocuments(Filters.eq("categoriasFavoritas", eliminada)))
                .isZero();
        for (int i = 0; i < afectados.size(); i++) {
            Cuenta cuenta = afectados.get(i);
            assertThat(documento(cuenta).getList("categoriasFavoritas", ObjectId.class))
                    .containsExactly(conservadaA, conservadaB);
            assertThat(sinFavoritas(documento(cuenta))).isEqualTo(sinFavoritas(originales.get(i)));
            mvc.perform(get(RUTA_FAVORITAS).session(sesion(cuenta))).andExpect(status().isOk())
                    .andExpect(jsonPath("$.categoriasFavoritas.length()").value(2))
                    .andExpect(jsonPath("$.categoriasFavoritas[0]").value(conservadaA.toHexString()))
                    .andExpect(jsonPath("$.categoriasFavoritas[1]").value(conservadaB.toHexString()));
        }
        assertThat(documento(sinRelacion)).isEqualTo(sinRelacionAntes);
        assertThat(documento(vacia)).isEqualTo(vaciaAntes);
        assertThat(documento(antigua)).isEqualTo(antiguaAntes);
        assertThat(documento(admin)).isEqualTo(adminAntes);
    }

    @Test
    void cpFav03_categoriaComoUnicaFavorita_retiraTodasSusAparicionesYDejaListaVacia() throws Exception {
        Cuenta cuenta = crearCuenta(Rol.PREMIUM, List.of(eliminada, eliminada));
        Document original = documento(cuenta);

        mvc.perform(delete(RUTA_CATEGORIAS + eliminada.toHexString()).session(sesion(admin)).with(csrf()))
                .andExpect(status().isNoContent());

        assertThat(documento(cuenta)).containsEntry("categoriasFavoritas", List.of());
        assertThat(sinFavoritas(documento(cuenta))).isEqualTo(sinFavoritas(original));
        mvc.perform(get(RUTA_FAVORITAS).session(sesion(cuenta))).andExpect(status().isOk())
                .andExpect(jsonPath("$.categoriasFavoritas").isEmpty());
    }

    @Test
    void cpFav03_categoriaConProductos_noSeBorraNiCambiaLasFavoritas() throws Exception {
        Cuenta cuenta = crearCuenta(Rol.CLIENTE, List.of(eliminada, conservadaA));
        Document original = documento(cuenta);
        mongo.getCollection("productos").insertOne(new Document("idVendedor", new ObjectId())
                .append("idCategorias", List.of(eliminada)).append("nombre", PREFIJO + UUID.randomUUID())
                .append("precio", new Document("base", 10)).append("stock", 1).append("visible", true));

        mvc.perform(delete(RUTA_CATEGORIAS + eliminada.toHexString()).session(sesion(admin)).with(csrf()))
                .andExpect(status().isConflict());

        assertThat(mongo.getCollection("categorias").find(Filters.eq("_id", eliminada)).first()).isNotNull();
        assertThat(documento(cuenta)).isEqualTo(original);
    }

    @Test
    void cpFav03_categoriaInexistente_noModificaLasFavoritas() throws Exception {
        Cuenta cuenta = crearCuenta(Rol.CLIENTE, List.of(eliminada, conservadaA));
        Document original = documento(cuenta);

        mvc.perform(delete(RUTA_CATEGORIAS + new ObjectId().toHexString()).session(sesion(admin)).with(csrf()))
                .andExpect(status().isNotFound());

        assertThat(documento(cuenta)).isEqualTo(original);
        assertThat(mongo.getCollection("categorias").find(Filters.eq("_id", eliminada)).first()).isNotNull();
    }

    @Test
    void cpFav03_sinPermisosOSinCsrf_noBorraLaCategoriaNiRetiraFavoritas() throws Exception {
        Cuenta cuenta = crearCuenta(Rol.CLIENTE, List.of(eliminada, conservadaA));
        Document original = documento(cuenta);

        mvc.perform(delete(RUTA_CATEGORIAS + eliminada.toHexString()).session(sesion(admin)))
                .andExpect(status().isForbidden());
        mvc.perform(delete(RUTA_CATEGORIAS + eliminada.toHexString()).session(sesion(cuenta)).with(csrf()))
                .andExpect(status().isForbidden());

        assertThat(documento(cuenta)).isEqualTo(original);
        assertThat(mongo.getCollection("categorias").find(Filters.eq("_id", eliminada)).first()).isNotNull();
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = {"CLIENTE", "PREMIUM"})
    void cpFav05_guardarBorrarYVolverASeleccionar_conservaLaSeleccionEntreSesiones(Rol rol) throws Exception {
        Cuenta cuenta = crearCuenta(rol, null);
        Document original = documento(cuenta);
        guardarFavoritas(cuenta, List.of(conservadaA, eliminada)).andExpect(status().isOk());
        assertThat(documento(cuenta).getList("categoriasFavoritas", ObjectId.class))
                .containsExactly(conservadaA, eliminada);

        mvc.perform(delete(RUTA_CATEGORIAS + eliminada.toHexString()).session(sesion(admin)).with(csrf()))
                .andExpect(status().isNoContent());

        mvc.perform(get(RUTA_FAVORITAS).session(sesion(cuenta))).andExpect(status().isOk())
                .andExpect(jsonPath("$.categoriasFavoritas.length()").value(1))
                .andExpect(jsonPath("$.categoriasFavoritas[0]").value(conservadaA.toHexString()));
        Document trasBorrar = documento(cuenta);

        guardarFavoritas(cuenta, List.of(conservadaB, eliminada)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.categoriasFavoritas[0]").value("CATEGORIA_INEXISTENTE"));
        assertThat(documento(cuenta)).isEqualTo(trasBorrar);

        guardarFavoritas(cuenta, List.of(conservadaB)).andExpect(status().isOk());
        mvc.perform(get(RUTA_FAVORITAS).session(sesion(cuenta))).andExpect(status().isOk())
                .andExpect(jsonPath("$.categoriasFavoritas.length()").value(1))
                .andExpect(jsonPath("$.categoriasFavoritas[0]").value(conservadaB.toHexString()));
        assertThat(documento(cuenta).getList("categoriasFavoritas", ObjectId.class)).containsExactly(conservadaB);
        assertThat(sinFavoritas(documento(cuenta))).isEqualTo(original);
    }
}
