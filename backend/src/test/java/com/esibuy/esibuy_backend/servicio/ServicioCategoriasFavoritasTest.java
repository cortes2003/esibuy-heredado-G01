package com.esibuy.esibuy_backend.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.security.access.AccessDeniedException;

import com.esibuy.esibuy_backend.excepcion.CodigoError;
import com.esibuy.esibuy_backend.excepcion.DatosInvalidosException;
import com.esibuy.esibuy_backend.excepcion.RecursoNoEncontradoException;
import com.esibuy.esibuy_backend.modelo.Categoria;
import com.esibuy.esibuy_backend.modelo.PerfilUsuario;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.modelo.Usuario;
import com.esibuy.esibuy_backend.repositorio.RepositorioCategoria;
import com.esibuy.esibuy_backend.repositorio.RepositorioUsuario;
import com.mongodb.client.result.UpdateResult;

/** T4.2, CP-FAV-02: consulta, validacion completa y actualizacion exclusiva de favoritas. */
@ExtendWith(MockitoExtension.class)
class ServicioCategoriasFavoritasTest {

    private static final String USUARIO = "64b7f0c2a1b2c3d4e5f60001";
    private static final String CATEGORIA_A = "64b7f0c2a1b2c3d4e5f60718";
    private static final String CATEGORIA_B = "64b7f0c2a1b2c3d4e5f60719";

    @Mock
    private RepositorioUsuario usuarios;
    @Mock
    private RepositorioCategoria categorias;
    @Mock
    private MongoTemplate mongo;
    @InjectMocks
    private ServicioCategoriasFavoritas servicio;

    private Usuario existeUsuario(Rol rol) {
        Usuario usuario = new Usuario("cliente@ejemplo.es", "hash", rol,
                PerfilUsuario.builder().nombre("Ana").apellidos("Garcia").build());
        when(usuarios.findById(USUARIO)).thenReturn(Optional.of(usuario));
        return usuario;
    }

    private static Categoria categoria(String id) {
        return new Categoria(id, "Categoria", "Descripcion");
    }

    private void escritura(long coincidentes, long modificados) {
        when(mongo.updateFirst(any(Query.class), any(Update.class), eq(Usuario.class)))
                .thenReturn(UpdateResult.acknowledged(coincidentes, modificados, null));
    }

    @Test
    void cpFav02_consultarSinSeleccion_devuelveListaVacia() {
        existeUsuario(Rol.CLIENTE);

        assertThat(servicio.obtener(USUARIO).categoriasFavoritas()).isEmpty();
        verifyNoInteractions(categorias, mongo);
    }

    @Test
    void cpFav02_consultarConSeleccion_devuelveLasReferenciasGuardadas() {
        existeUsuario(Rol.PREMIUM).actualizarCategoriasFavoritas(List.of(CATEGORIA_A, CATEGORIA_B));

        assertThat(servicio.obtener(USUARIO).categoriasFavoritas()).containsExactly(CATEGORIA_A, CATEGORIA_B);
        verifyNoInteractions(categorias, mongo);
    }

    @Test
    void cpFav02_usuarioInexistente_devuelveErrorSinEscribir() {
        when(usuarios.findById(USUARIO)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.obtener(USUARIO)).isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> servicio.actualizar(USUARIO, List.of(CATEGORIA_A)))
                .isInstanceOf(RecursoNoEncontradoException.class);
        verifyNoInteractions(categorias, mongo);
    }

    @Test
    void cpFav02_identidadMalformada_noLlegaALaBaseDeDatos() {
        assertThatThrownBy(() -> servicio.obtener("otro-usuario")).isInstanceOf(RecursoNoEncontradoException.class);
        verifyNoInteractions(usuarios, categorias, mongo);
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = {"CLIENTE", "PREMIUM"})
    void cpFav02_guardarSeleccionValida_actualizaSoloFavoritasDelCliente(Rol rol) {
        existeUsuario(rol);
        when(categorias.findAllById(List.of(CATEGORIA_A, CATEGORIA_B)))
                .thenReturn(List.of(categoria(CATEGORIA_A), categoria(CATEGORIA_B)));
        escritura(1, 1);

        assertThat(servicio.actualizar(USUARIO, List.of(CATEGORIA_A, CATEGORIA_B)).categoriasFavoritas())
                .containsExactly(CATEGORIA_A, CATEGORIA_B);

        ArgumentCaptor<Query> consulta = ArgumentCaptor.forClass(Query.class);
        ArgumentCaptor<Update> cambio = ArgumentCaptor.forClass(Update.class);
        verify(mongo).updateFirst(consulta.capture(), cambio.capture(), eq(Usuario.class));
        assertThat(consulta.getValue().getQueryObject()).containsEntry("_id", new ObjectId(USUARIO));
        assertThat(consulta.getValue().getQueryObject().get("rol", Document.class).getList("$in", Rol.class))
                .containsExactly(Rol.CLIENTE, Rol.PREMIUM);
        assertThat(cambio.getValue().getUpdateObject()).isEqualTo(new Document("$set",
                new Document("categoriasFavoritas", List.of(new ObjectId(CATEGORIA_A), new ObjectId(CATEGORIA_B)))));
        verify(usuarios, never()).save(any(Usuario.class));
    }

    @Test
    void cpFav02_vaciarSeleccion_noNecesitaConsultarCategorias() {
        existeUsuario(Rol.CLIENTE);
        escritura(1, 1);

        assertThat(servicio.actualizar(USUARIO, List.of()).categoriasFavoritas()).isEmpty();
        verifyNoInteractions(categorias);
        verify(mongo).updateFirst(any(Query.class), any(Update.class), eq(Usuario.class));
    }

    @Test
    void cpFav02_repetirLaSeleccion_esUnaOperacionValidaAunqueNoModifique() {
        existeUsuario(Rol.CLIENTE);
        when(categorias.findAllById(List.of(CATEGORIA_A))).thenReturn(List.of(categoria(CATEGORIA_A)));
        escritura(1, 0);

        assertThat(servicio.actualizar(USUARIO, List.of(CATEGORIA_A)).categoriasFavoritas()).containsExactly(CATEGORIA_A);
    }

    @Test
    void cpFav02_idsRepetidosYMayusculas_guardanUnaSolaReferenciaCanonica() {
        existeUsuario(Rol.CLIENTE);
        when(categorias.findAllById(List.of(CATEGORIA_A))).thenReturn(List.of(categoria(CATEGORIA_A)));
        escritura(1, 1);

        assertThat(servicio.actualizar(USUARIO, List.of(CATEGORIA_A.toUpperCase(Locale.ROOT), CATEGORIA_A))
                .categoriasFavoritas()).containsExactly(CATEGORIA_A);
        verify(categorias).findAllById(List.of(CATEGORIA_A));
    }

    @Test
    void cpFav02_unaCategoriaNoExiste_rechazaTodaLaSeleccionYConservaLaAnterior() {
        Usuario usuario = existeUsuario(Rol.CLIENTE);
        usuario.actualizarCategoriasFavoritas(List.of(CATEGORIA_A));
        when(categorias.findAllById(List.of(CATEGORIA_A, CATEGORIA_B))).thenReturn(List.of(categoria(CATEGORIA_A)));

        assertThatThrownBy(() -> servicio.actualizar(USUARIO, List.of(CATEGORIA_A, CATEGORIA_B)))
                .isInstanceOfSatisfying(DatosInvalidosException.class, error -> assertThat(error.getErrores())
                        .containsEntry("categoriasFavoritas", Set.of(CodigoError.CATEGORIA_INEXISTENTE)));
        assertThat(usuario.getCategoriasFavoritas()).containsExactly(CATEGORIA_A);
        verifyNoInteractions(mongo);
        verify(usuarios, never()).save(any(Usuario.class));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"abc", "64b7f0c2a1b2c3d4e5f6071Z", "64b7f0c2a1b2c3d4e5f607180", "{\"$ne\":null}"})
    void cpFav02_cualquierIdMalformado_seRechazaAntesDeConsultar(String id) {
        assertThatThrownBy(() -> servicio.actualizar(USUARIO, java.util.Arrays.asList(CATEGORIA_A, id)))
                .isInstanceOf(DatosInvalidosException.class);
        verifyNoInteractions(usuarios, categorias, mongo);
    }

    @Test
    void cpFav02_listaNula_seRechazaSinConsultarNiEscribir() {
        assertThatThrownBy(() -> servicio.actualizar(USUARIO, null)).isInstanceOf(DatosInvalidosException.class);
        verifyNoInteractions(usuarios, categorias, mongo);
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = {"VENDEDOR", "ADMIN"})
    void cpFav02_unUsuarioQueNoEsCliente_noPuedeConsultarNiModificar(Rol rol) {
        existeUsuario(rol);

        assertThatThrownBy(() -> servicio.obtener(USUARIO)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> servicio.actualizar(USUARIO, List.of(CATEGORIA_A)))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(categorias, mongo);
    }

    @Test
    void cpFav02_elUsuarioDesapareceAntesDeGuardar_noDevuelveUnExitoFalso() {
        existeUsuario(Rol.CLIENTE);
        escritura(0, 0);

        assertThatThrownBy(() -> servicio.actualizar(USUARIO, List.of())).isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void cpFav05_falloAlConsultarCategorias_noEscribeNiCambiaLaSeleccionAnterior() {
        Usuario usuario = existeUsuario(Rol.CLIENTE);
        usuario.actualizarCategoriasFavoritas(List.of(CATEGORIA_A));
        DataAccessResourceFailureException fallo = new DataAccessResourceFailureException("MongoDB no disponible");
        when(categorias.findAllById(List.of(CATEGORIA_B))).thenThrow(fallo);

        assertThatThrownBy(() -> servicio.actualizar(USUARIO, List.of(CATEGORIA_B))).isSameAs(fallo);

        assertThat(usuario.getCategoriasFavoritas()).containsExactly(CATEGORIA_A);
        verifyNoInteractions(mongo);
        verify(usuarios, never()).save(any(Usuario.class));
    }

    @Test
    void cpFav05_falloAlPersistir_noDevuelveExitoNiCambiaElUsuarioCargado() {
        Usuario usuario = existeUsuario(Rol.PREMIUM);
        usuario.actualizarCategoriasFavoritas(List.of(CATEGORIA_A));
        when(categorias.findAllById(List.of(CATEGORIA_B))).thenReturn(List.of(categoria(CATEGORIA_B)));
        DataAccessResourceFailureException fallo = new DataAccessResourceFailureException("MongoDB no disponible");
        when(mongo.updateFirst(any(Query.class), any(Update.class), eq(Usuario.class))).thenThrow(fallo);

        assertThatThrownBy(() -> servicio.actualizar(USUARIO, List.of(CATEGORIA_B))).isSameAs(fallo);

        assertThat(usuario.getCategoriasFavoritas()).containsExactly(CATEGORIA_A);
        verify(usuarios, never()).save(any(Usuario.class));
    }
}
