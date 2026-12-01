package com.esibuy.esibuy_backend.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.esibuy.esibuy_backend.modelo.PerfilUsuario;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.modelo.Usuario;
import com.esibuy.esibuy_backend.repositorio.RepositorioUsuario;
import com.mongodb.MongoWriteException;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Updates;

/** HU-04, T4.1, CP-FAV-01: persistencia y esquema reales; solo utiliza el MongoDB de Testcontainers. */
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class CategoriasFavoritasIntegracionMongoTest extends IntegracionLoginBase {

    private static final String PREFIJO_EMAIL = "categorias-favoritas-";
    private static final ObjectId CATEGORIA_A = new ObjectId("64b7f0c2a1b2c3d4e5f60718");
    private static final ObjectId CATEGORIA_B = new ObjectId("64b7f0c2a1b2c3d4e5f60719");

    @Autowired
    private RepositorioUsuario repositorio;
    @Autowired
    private MongoTemplate mongo;

    private MongoCollection<Document> usuarios() {
        return mongo.getCollection("usuarios");
    }

    @AfterEach
    void limpiarUsuariosDePrueba() {
        usuarios().deleteMany(Filters.regex("email", "^" + PREFIJO_EMAIL));
    }

    private static String email() {
        return PREFIJO_EMAIL + UUID.randomUUID() + "@ejemplo.es";
    }

    private static Document usuarioAntiguo() {
        return new Document("_id", new ObjectId()).append("email", email())
                .append("password", "hash-de-prueba").append("rol", List.of("PREMIUM"))
                .append("estado", "ACTIVO")
                .append("perfil", new Document("nombre", "Ana").append("apellidos", "Garcia")
                        .append("dni", "12345678Z").append("telefono", "612345678"))
                .append("contrasenaCambiadaEn", Date.from(Instant.parse("2026-11-22T10:00:00Z")))
                .append("dosFactores", new Document("activo", false));
    }

    private Document documento(ObjectId id) {
        return usuarios().find(Filters.eq("_id", id)).first();
    }

    private static Document sinFavoritasNiDni(Document documento) {
        Document copia = new Document(documento);
        copia.remove("categoriasFavoritas");
        Document perfil = new Document(copia.get("perfil", Document.class));
        perfil.remove("dni");
        copia.put("perfil", perfil);
        return copia;
    }

    @Test
    void cpFav01_unUsuarioNuevo_seGuardaConListaVacia() {
        Usuario usuario = new Usuario(email(), "hash-de-prueba", Rol.CLIENTE,
                PerfilUsuario.builder().nombre("Ana").apellidos("Garcia").build());

        Usuario guardado = repositorio.save(usuario);

        assertThat(documento(new ObjectId(guardado.getId()))).containsEntry("categoriasFavoritas", List.of());
        assertThat(repositorio.findById(guardado.getId()).orElseThrow().getCategoriasFavoritas()).isEmpty();
    }

    @Test
    void cpFav01_guardarRecuperarYVaciar_conservaTodosLosDemasDatos() {
        Document antiguo = usuarioAntiguo();
        usuarios().insertOne(antiguo);
        ObjectId id = antiguo.getObjectId("_id");
        Usuario usuario = repositorio.findById(id.toHexString()).orElseThrow();
        assertThat(usuario.getCategoriasFavoritas()).isEmpty();

        usuario.actualizarCategoriasFavoritas(List.of(CATEGORIA_A.toHexString(), CATEGORIA_B.toHexString()));
        repositorio.save(usuario);

        assertThat(documento(id).getList("categoriasFavoritas", ObjectId.class))
                .containsExactly(CATEGORIA_A, CATEGORIA_B);
        assertThat(sinFavoritasNiDni(documento(id))).isEqualTo(sinFavoritasNiDni(antiguo));
        assertThat(documento(id).get("perfil", Document.class).getString("dni")).startsWith("dni:");
        Usuario recuperado = repositorio.findById(id.toHexString()).orElseThrow();
        assertThat(recuperado.getPerfil().getDni()).isEqualTo("12345678Z");
        assertThat(recuperado.getCategoriasFavoritas()).containsExactly(CATEGORIA_A.toHexString(), CATEGORIA_B.toHexString());

        recuperado.actualizarCategoriasFavoritas(List.of());
        repositorio.save(recuperado);

        assertThat(documento(id)).containsEntry("categoriasFavoritas", List.of());
        assertThat(sinFavoritasNiDni(documento(id))).isEqualTo(sinFavoritasNiDni(antiguo));
    }

    @Test
    void cpFav01_unUsuarioAntiguo_puedeSeguirGuardandoseSinOtrosCambios() {
        Document antiguo = usuarioAntiguo();
        usuarios().insertOne(antiguo);
        ObjectId id = antiguo.getObjectId("_id");

        repositorio.save(repositorio.findById(id.toHexString()).orElseThrow());

        assertThat(documento(id)).doesNotContainKey("categoriasFavoritas");
        assertThat(sinFavoritasNiDni(documento(id))).isEqualTo(sinFavoritasNiDni(antiguo));
        assertThat(documento(id).get("perfil", Document.class).getString("dni")).startsWith("dni:");
    }

    private static Stream<Arguments> estructurasInvalidas() {
        return Stream.of(
                Arguments.of("null", (Object) null),
                Arguments.of("texto", "categoria"),
                Arguments.of("numero", 7),
                Arguments.of("objeto", new Document("id", CATEGORIA_A)),
                Arguments.of("lista de cadenas", List.of(CATEGORIA_A.toHexString())),
                Arguments.of("lista de numeros", List.of(7)),
                Arguments.of("lista con null", Arrays.asList(CATEGORIA_A, null)));
    }

    @ParameterizedTest(name = "CP-FAV-01: rechaza {0}")
    @MethodSource("estructurasInvalidas")
    void cpFav01_elEsquemaRechazaEstructurasInvalidas_sinModificarElDocumento(String descripcion, Object valor) {
        Document original = usuarioAntiguo().append("categoriasFavoritas", List.of(CATEGORIA_A));
        usuarios().insertOne(original);
        ObjectId id = original.getObjectId("_id");

        MongoWriteException error = assertThrows(MongoWriteException.class,
                () -> usuarios().updateOne(Filters.eq("_id", id), Updates.set("categoriasFavoritas", valor)), descripcion);

        assertThat(error.getError().getCode()).isEqualTo(121);
        assertThat(documento(id)).isEqualTo(original);
    }
}
