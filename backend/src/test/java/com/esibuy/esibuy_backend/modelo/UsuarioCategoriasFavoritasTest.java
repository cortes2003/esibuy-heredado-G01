package com.esibuy.esibuy_backend.modelo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.core.MongoExceptionTranslator;
import org.springframework.data.mongodb.core.convert.MappingMongoConverter;
import org.springframework.data.mongodb.core.mapping.MongoMappingContext;

import com.esibuy.esibuy_backend.configuracion.ConfiguracionMongo;

/** HU-04, T4.1, CP-FAV-01: modelo y conversion BSON con la configuracion real, sin servidor MongoDB. */
class UsuarioCategoriasFavoritasTest {

    private static final String CATEGORIA_A = "64b7f0c2a1b2c3d4e5f60718";
    private static final String CATEGORIA_B = "64b7f0c2a1b2c3d4e5f60719";
    private static MappingMongoConverter conversor;

    @BeforeAll
    static void configurarConversor() throws Exception {
        ConfiguracionMongo configuracion = new ConfiguracionMongo();
        var conversiones = configuracion.conversionesMongo();
        MongoMappingContext contexto = new MongoMappingContext();
        contexto.setSimpleTypeHolder(conversiones.getSimpleTypeHolder());
        contexto.afterPropertiesSet();
        MongoDatabaseFactory fabrica = mock(MongoDatabaseFactory.class);
        when(fabrica.getExceptionTranslator()).thenReturn(new MongoExceptionTranslator());
        conversor = configuracion.mappingMongoConverter(fabrica, contexto, conversiones);
        conversor.afterPropertiesSet();
    }

    private static Usuario usuario() {
        return new Usuario("cliente@ejemplo.es", "hash-de-prueba", Rol.CLIENTE,
                PerfilUsuario.builder().nombre("Ana").apellidos("Garcia").telefono("612345678").build());
    }

    private static Document documento(Usuario usuario) {
        Document documento = new Document();
        conversor.write(usuario, documento);
        return documento;
    }

    @Test
    void cpFav01_unUsuarioNuevo_tieneUnaListaVaciaQueSeSerializa() {
        Usuario usuario = usuario();

        assertThat(usuario.getCategoriasFavoritas()).isEmpty();
        assertThat(documento(usuario)).containsEntry("categoriasFavoritas", List.of());
    }

    @Test
    void cpFav01_lasReferencias_seEscribenComoObjectIdYSeLeenComoString() {
        Usuario usuario = usuario();
        usuario.actualizarCategoriasFavoritas(List.of(CATEGORIA_A, CATEGORIA_B));

        Document documento = documento(usuario);

        assertThat(documento.getList("categoriasFavoritas", ObjectId.class))
                .containsExactly(new ObjectId(CATEGORIA_A), new ObjectId(CATEGORIA_B));
        assertThat(conversor.read(Usuario.class, documento).getCategoriasFavoritas())
                .containsExactly(CATEGORIA_A, CATEGORIA_B);
        assertThat(documento).doesNotContainKey("_class");
    }

    @Test
    void cpFav01_unDocumentoAntiguoSinElCampo_seLeeConFavoritasVacias() {
        Document antiguo = documento(usuario());
        antiguo.remove("categoriasFavoritas");

        Usuario recuperado = conversor.read(Usuario.class, antiguo);

        assertThat(recuperado.getCategoriasFavoritas()).isEmpty();
        Document guardado = documento(recuperado);
        assertThat(guardado).doesNotContainKey("categoriasFavoritas");
        assertThat(guardado).isEqualTo(antiguo);
    }

    @Test
    void cpFav01_cambiarYVaciarFavoritas_conservaLosDemasCampos() {
        Usuario usuario = usuario();
        usuario.cambiarEstado(EstadoUsuario.ACTIVO);
        usuario.cambiarContrasena("otro-hash", Instant.parse("2026-11-22T10:00:00Z"));
        Document antes = documento(usuario);
        antes.remove("categoriasFavoritas");

        usuario.actualizarCategoriasFavoritas(List.of(CATEGORIA_A, CATEGORIA_B));
        Document despues = documento(usuario);
        despues.remove("categoriasFavoritas");
        assertThat(despues).isEqualTo(antes);

        usuario.actualizarCategoriasFavoritas(List.of());
        assertThat(usuario.getCategoriasFavoritas()).isEmpty();
        despues = documento(usuario);
        despues.remove("categoriasFavoritas");
        assertThat(despues).isEqualTo(antes);
    }

    @Test
    void cpFav01_modificarLaListaOriginal_oLaDevuelta_noCambiaLaSeleccion() {
        Usuario usuario = usuario();
        List<String> seleccion = new ArrayList<>(List.of(CATEGORIA_A));
        usuario.actualizarCategoriasFavoritas(seleccion);

        seleccion.add(CATEGORIA_B);

        assertThat(usuario.getCategoriasFavoritas()).containsExactly(CATEGORIA_A);
        assertThatThrownBy(() -> usuario.getCategoriasFavoritas().add(CATEGORIA_B))
                .isInstanceOf(UnsupportedOperationException.class);

        Usuario recuperado = conversor.read(Usuario.class, documento(usuario));
        assertThatThrownBy(() -> recuperado.getCategoriasFavoritas().clear())
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void cpFav01_unaListaNulaOConElementosNulos_noReemplazaLaSeleccion() {
        Usuario usuario = usuario();
        usuario.actualizarCategoriasFavoritas(List.of(CATEGORIA_A));

        assertThatThrownBy(() -> usuario.actualizarCategoriasFavoritas(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> usuario.actualizarCategoriasFavoritas(Arrays.asList(CATEGORIA_B, null)))
                .isInstanceOf(NullPointerException.class);
        assertThat(usuario.getCategoriasFavoritas()).containsExactly(CATEGORIA_A);
    }

    @Test
    void cpFav01_leerFavoritas_conservaTambienElSegundoFactorYLaMarcaDeCredenciales() {
        Document original = documento(usuario());
        original.put("contrasenaCambiadaEn", Date.from(Instant.parse("2026-11-22T10:00:00Z")));
        original.put("dosFactores", new Document("activo", false));
        original.put("categoriasFavoritas", List.of(new ObjectId(CATEGORIA_A)));

        assertThat(documento(conversor.read(Usuario.class, original))).isEqualTo(original);
    }
}
