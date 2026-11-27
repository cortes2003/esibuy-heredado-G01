package com.esibuy.esibuy_backend.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import com.esibuy.esibuy_backend.excepcion.RecursoNoEncontradoException;
import com.esibuy.esibuy_backend.modelo.Alerta;
import com.esibuy.esibuy_backend.modelo.PerfilUsuario;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.modelo.TipoAlerta;
import com.esibuy.esibuy_backend.modelo.Usuario;
import com.esibuy.esibuy_backend.repositorio.RepositorioAlerta;
import com.esibuy.esibuy_backend.repositorio.RepositorioUsuario;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ServicioAlertasTest {
    private static final String CLIENTE = "64b7f0c2a1b2c3d4e5f60001";
    @Mock private RepositorioAlerta alertas;
    @Mock private RepositorioUsuario usuarios;
    @InjectMocks private ServicioAlertas servicio;

    private void usuario(Rol rol) {
        when(usuarios.findById(CLIENTE)).thenReturn(Optional.of(new Usuario("ana@ejemplo.es", "hash", rol,
                PerfilUsuario.builder().nombre("Ana").apellidos("Garcia").build())));
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = {"CLIENTE", "PREMIUM"})
    void cpNot02_consultaPorIdentidadYDevuelveUnaListaInmutable(Rol rol) {
        usuario(rol);
        when(alertas.buscarPorCliente(new ObjectId(CLIENTE))).thenReturn(List.of(new Alerta(CLIENTE,
                "64b7f0c2a1b2c3d4e5f60718", TipoAlerta.DISPONIBILIDAD, "Disponible", Instant.EPOCH)));
        var respuesta = servicio.consultar(CLIENTE);
        assertThat(respuesta.noLeidas()).isEqualTo(1);
        assertThat(respuesta.alertas()).hasSize(1);
        assertThatThrownBy(() -> respuesta.alertas().clear()).isInstanceOf(UnsupportedOperationException.class);
        verify(alertas).buscarPorCliente(new ObjectId(CLIENTE));
    }

    @Test
    void cpNot05_listaDevuelveLosImportesHistoricosDeLaBajada() {
        usuario(Rol.CLIENTE);
        String idProducto = "64b7f0c2a1b2c3d4e5f60718";
        Alerta bajada = Alerta.bajadaPrecio(CLIENTE, idProducto,
                "El producto Auriculares ha bajado de precio", Instant.EPOCH,
                "123e4567-e89b-12d3-a456-426614174000", 79.99, 59.99);
        when(alertas.buscarPorCliente(new ObjectId(CLIENTE))).thenReturn(List.of(bajada));

        var dto = servicio.consultar(CLIENTE).alertas().getFirst();

        assertThat(dto.idProducto()).isEqualTo(idProducto);
        assertThat(dto.tipo()).isEqualTo(TipoAlerta.BAJADA_PRECIO);
        assertThat(dto.precioAnterior()).isEqualTo(79.99);
        assertThat(dto.precioNuevo()).isEqualTo(59.99);
        assertThat(dto.fecha()).isEqualTo(Instant.EPOCH);
        assertThat(dto.leida()).isFalse();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"invalido"})
    void cpNot02_identidadInvalidaNoConsultaLaBase(String id) {
        assertThatThrownBy(() -> servicio.consultar(id)).isInstanceOf(RecursoNoEncontradoException.class);
        verifyNoInteractions(usuarios, alertas);
    }

    @Test
    void cpNot02_usuarioInexistenteNoConsultaAlertas() {
        when(usuarios.findById(CLIENTE)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> servicio.consultar(CLIENTE)).isInstanceOf(RecursoNoEncontradoException.class);
        verifyNoInteractions(alertas);
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = {"VENDEDOR", "ADMIN"})
    void cpNot02_otrosRolesNoConsultanAlertas(Rol rol) {
        usuario(rol);
        assertThatThrownBy(() -> servicio.consultar(CLIENTE)).isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(alertas);
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = {"CLIENTE", "PREMIUM"})
    void cpNot06_buscaUnaAlertaPorIdYPropietarioEnLaMismaConsulta(Rol rol) {
        usuario(rol);
        ObjectId id = new ObjectId();
        Alerta alerta = new Alerta(CLIENTE, "64b7f0c2a1b2c3d4e5f60718", TipoAlerta.DISPONIBILIDAD,
                "Disponible", Instant.EPOCH);
        when(alertas.buscarPropia(id, new ObjectId(CLIENTE))).thenReturn(Optional.of(alerta));
        var respuesta = servicio.consultarPropia(CLIENTE, id.toHexString());
        assertThat(respuesta.mensaje()).isEqualTo("Disponible");
        verify(alertas).buscarPropia(id, new ObjectId(CLIENTE));
    }

    @Test
    void cpNot06_alertaAjenaOInexistenteDevuelveElMismoError() {
        usuario(Rol.CLIENTE);
        ObjectId id = new ObjectId();
        when(alertas.buscarPropia(id, new ObjectId(CLIENTE))).thenReturn(Optional.empty());
        assertThatThrownBy(() -> servicio.consultarPropia(CLIENTE, id.toHexString()))
                .isInstanceOf(RecursoNoEncontradoException.class).hasMessage("La alerta no existe");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"invalido"})
    void cpNot06_idAlertaInvalidoNoConsultaAlertas(String id) {
        usuario(Rol.CLIENTE);
        assertThatThrownBy(() -> servicio.consultarPropia(CLIENTE, id))
                .isInstanceOf(RecursoNoEncontradoException.class).hasMessage("La alerta no existe");
        verifyNoInteractions(alertas);
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = {"VENDEDOR", "ADMIN"})
    void cpNot06_otrosRolesNoConsultanUnaAlerta(Rol rol) {
        usuario(rol);
        assertThatThrownBy(() -> servicio.consultarPropia(CLIENTE, new ObjectId().toHexString()))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(alertas);
    }


    @Test
    void cpAle13_eliminaUnaAlertaPropia() {
        usuario(Rol.CLIENTE);

        ObjectId idAlerta = new ObjectId();
        ObjectId idCliente = new ObjectId(CLIENTE);

        when(alertas.eliminarPropia(idAlerta, idCliente))
                .thenReturn(1L);

        servicio.eliminarPropia(CLIENTE, idAlerta.toHexString());

        verify(alertas).eliminarPropia(idAlerta, idCliente);
    }

    @Test
    void cpAle14_alertaAjenaDevuelve404() {
        usuario(Rol.CLIENTE);

        ObjectId idAlerta = new ObjectId();
        ObjectId idCliente = new ObjectId(CLIENTE);

        when(alertas.eliminarPropia(idAlerta, idCliente))
                .thenReturn(0L);

        assertThatThrownBy(() ->
                servicio.eliminarPropia(CLIENTE, idAlerta.toHexString()))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage("La alerta no existe");

        verify(alertas).eliminarPropia(idAlerta, idCliente);
    }

    @Test
    void cpAle13_eliminaSoloLasAlertasLeidasDelCliente() {
        usuario(Rol.CLIENTE);

        ObjectId idCliente = new ObjectId(CLIENTE);

        servicio.eliminarLeidas(CLIENTE);

        verify(alertas).eliminarLeidas(idCliente);
    }

    @Test
    void cpAle17_idAlertaInvalidoNoBorraNada() {
        usuario(Rol.CLIENTE);

        assertThatThrownBy(() ->
                servicio.eliminarPropia(CLIENTE, "id-invalido"))
                .isInstanceOf(RecursoNoEncontradoException.class);

        verifyNoInteractions(alertas);
    }

}
