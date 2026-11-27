package com.esibuy.esibuy_backend.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import com.mongodb.client.result.UpdateResult;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import com.esibuy.esibuy_backend.dto.AlertasDTO;
import com.esibuy.esibuy_backend.excepcion.RecursoNoEncontradoException;
import com.esibuy.esibuy_backend.modelo.PerfilUsuario;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.modelo.Usuario;
import com.esibuy.esibuy_backend.modelo.Alerta;
import com.esibuy.esibuy_backend.repositorio.RepositorioAlerta;
import com.esibuy.esibuy_backend.repositorio.RepositorioUsuario;

@ExtendWith(MockitoExtension.class)
class ServicioAlertasMarcadoTest {

    private static final String ID_CLIENTE = "64b7f0c2a1b2c3d4e5f70001";
    private static final String ID_ALERTA = "64b7f0c2a1b2c3d4e5f70101";

    @Mock private RepositorioAlerta alertas;
    @Mock private RepositorioUsuario usuarios;
    @Mock private MongoTemplate mongo;

    private ServicioAlertas servicio;
    private UpdateResult resultado;

    @BeforeEach
    void preparar() {
        servicio = new ServicioAlertas(alertas, usuarios, mongo);
        resultado = mock(UpdateResult.class);
        when(usuarios.findById(ID_CLIENTE)).thenReturn(Optional.of(new Usuario(
                "cliente@ejemplo.es", "hash", Rol.CLIENTE,
                PerfilUsuario.builder().nombre("Ana").apellidos("Garcia").build())));
    }

    @Test
    void cpNot08_marcarPropiaActualizaLeidaYFiltraPorIdYPropietario() {
        when(mongo.updateFirst(any(Query.class), any(Update.class), eq(Alerta.class))).thenReturn(resultado);
        when(resultado.getMatchedCount()).thenReturn(1L);
        when(alertas.buscarPorCliente(new ObjectId(ID_CLIENTE))).thenReturn(List.of());

        AlertasDTO respuesta = servicio.marcarPropiaComoLeida(ID_CLIENTE, ID_ALERTA);

        ArgumentCaptor<Query> consulta = ArgumentCaptor.forClass(Query.class);
        ArgumentCaptor<Update> actualizacion = ArgumentCaptor.forClass(Update.class);
        verify(mongo).updateFirst(consulta.capture(), actualizacion.capture(), eq(Alerta.class));
        Document filtro = consulta.getValue().getQueryObject();
        assertThat(filtro.getObjectId("_id")).isEqualTo(new ObjectId(ID_ALERTA));
        assertThat(filtro.getObjectId("idCliente")).isEqualTo(new ObjectId(ID_CLIENTE));
        assertThat(actualizacion.getValue().getUpdateObject().get("$set", Document.class))
                .containsEntry("leida", true);
        assertThat(respuesta.alertas()).isEmpty();
        assertThat(respuesta.noLeidas()).isZero();
    }

    @Test
    void cpNot10_alertaAjenaOInexistenteDevuelve404() {
        when(mongo.updateFirst(any(Query.class), any(Update.class), eq(Alerta.class))).thenReturn(resultado);
        when(resultado.getMatchedCount()).thenReturn(0L);

        assertThatThrownBy(() -> servicio.marcarPropiaComoLeida(ID_CLIENTE, ID_ALERTA))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage("La alerta no existe");
    }

    @Test
    void cpNot09_marcarTodasActualizaSoloDocumentosDelCliente() {
        when(mongo.updateMulti(any(Query.class), any(Update.class), eq(Alerta.class))).thenReturn(resultado);
        when(alertas.buscarPorCliente(new ObjectId(ID_CLIENTE))).thenReturn(List.of());

        AlertasDTO respuesta = servicio.marcarTodasComoLeidas(ID_CLIENTE);

        ArgumentCaptor<Query> consulta = ArgumentCaptor.forClass(Query.class);
        ArgumentCaptor<Update> actualizacion = ArgumentCaptor.forClass(Update.class);
        verify(mongo).updateMulti(consulta.capture(), actualizacion.capture(), eq(Alerta.class));
        Document filtro = consulta.getValue().getQueryObject();
        assertThat(filtro).containsOnlyKeys("idCliente");
        assertThat(filtro.getObjectId("idCliente")).isEqualTo(new ObjectId(ID_CLIENTE));
        assertThat(actualizacion.getValue().getUpdateObject().get("$set", Document.class))
                .containsEntry("leida", true);
        assertThat(respuesta.alertas()).isEmpty();
        assertThat(respuesta.noLeidas()).isZero();
    }
}
