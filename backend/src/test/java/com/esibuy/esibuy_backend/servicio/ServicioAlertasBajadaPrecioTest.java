package com.esibuy.esibuy_backend.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;

import org.bson.BsonDocument;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.data.mongodb.BulkOperationException;
import org.springframework.data.mongodb.core.BulkOperations;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import com.esibuy.esibuy_backend.modelo.Alerta;
import com.esibuy.esibuy_backend.servicio.ServicioDestinatariosBajadaPrecio.Destinatario;
import com.mongodb.bulk.BulkWriteError;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.ListIndexesIterable;
import com.mongodb.client.model.IndexOptions;
import org.bson.conversions.Bson;

@ExtendWith(MockitoExtension.class)
class ServicioAlertasBajadaPrecioTest {
    private static final String PRODUCTO = "64b700000000000000000001";
    private static final String CLIENTE = "64b700000000000000000002";
    private static final String PREMIUM = "64b700000000000000000003";
    @Mock private ServicioDestinatariosBajadaPrecio destinatarios;
    @Mock private MongoTemplate mongo;
    @Mock private MongoCollection<Document> coleccion;
    @Mock private ListIndexesIterable<Document> indices;
    @Mock private BulkOperations lote;
    @InjectMocks private ServicioAlertasBajadaPrecio servicio;

    private BajadaPrecioProducto cambio() {
        return new BajadaPrecioProducto(PRODUCTO, "Reloj", 100, 80, 90, 70, true, false);
    }

    private void preparar(BajadaPrecioProducto cambio) {
        preparar(cambio, List.of());
    }

    private void preparar(BajadaPrecioProducto cambio, List<Document> documentos) {
        when(destinatarios.obtener(cambio)).thenReturn(List.of(new Destinatario(CLIENTE, 100, 80)));
        when(mongo.getCollection("alertas")).thenReturn(coleccion);
        when(coleccion.listIndexes()).thenReturn(indices);
        devolverIndices(documentos);
        when(mongo.bulkOps(BulkOperations.BulkMode.UNORDERED, Alerta.class)).thenReturn(lote);
    }

    private void devolverIndices(List<Document> documentos) {
        doAnswer(invocacion -> {
            java.util.Collection<Document> destino = invocacion.getArgument(0);
            destino.addAll(documentos);
            return destino;
        }).when(indices).into(any());
    }

    @Test
    void cpNot03_enviaUnLoteConLaClaveIdempotenteYLosPreciosHistoricos() {
        BajadaPrecioProducto cambio = cambio();
        preparar(cambio);
        when(destinatarios.obtener(cambio)).thenReturn(List.of(
                new Destinatario(CLIENTE, 100, 80), new Destinatario(PREMIUM, 90, 70)));
        servicio.generar(cambio);
        ArgumentCaptor<Query> claves = ArgumentCaptor.forClass(Query.class);
        ArgumentCaptor<Update> altas = ArgumentCaptor.forClass(Update.class);
        verify(lote, times(2)).upsert(claves.capture(), altas.capture());
        verify(lote).execute();
        assertThat(claves.getAllValues().getFirst().getQueryObject())
                .containsEntry("idCliente", new ObjectId(CLIENTE)).containsEntry("idProducto", new ObjectId(PRODUCTO))
                .containsEntry("idCambioPrecio", cambio.idCambioPrecio());
        Document primera = altas.getAllValues().getFirst().getUpdateObject().get("$setOnInsert", Document.class);
        assertThat(primera).containsEntry("tipo", "BAJADA_PRECIO")
                .containsEntry("mensaje", "El producto Reloj ha bajado de precio")
                .containsEntry("precioAnterior", 100.0)
                .containsEntry("precioNuevo", 80.0).containsEntry("leida", false).containsEntry("fecha", cambio.fecha());
        Document premium = altas.getAllValues().getLast().getUpdateObject().get("$setOnInsert", Document.class);
        assertThat(premium).containsEntry("precioAnterior", 90.0).containsEntry("precioNuevo", 70.0);
        assertThat(altas.getAllValues()).allSatisfy(alta ->
                assertThat(alta.getUpdateObject().keySet()).containsExactly("$setOnInsert"));
    }

    @Test
    void cpNot03_sinDestinatariosNoEscribeNiModificaIndices() {
        servicio.generar(cambio());
        verifyNoInteractions(mongo);
    }

    @Test
    void cpNot03_errorDeConexionSePropaga() {
        BajadaPrecioProducto cambio = cambio();
        preparar(cambio);
        when(lote.execute()).thenThrow(new DataAccessResourceFailureException("Sin conexion"));
        assertThatThrownBy(() -> servicio.generar(cambio)).isInstanceOf(DataAccessResourceFailureException.class);
    }

    @Test
    void cpNot03_errorDeValidacionNoSeConfundeConUnDuplicado() {
        BajadaPrecioProducto cambio = cambio();
        preparar(cambio);
        BulkOperationException error = mock(BulkOperationException.class);
        when(error.getErrors()).thenReturn(List.of(new BulkWriteError(121, "Validacion", new BsonDocument(), 0)));
        when(lote.execute()).thenThrow(error);
        assertThatThrownBy(() -> servicio.generar(cambio)).isSameAs(error);
        verify(lote).execute();
    }

    @Test
    void cpNot03_colisionConcurrenteReintentaElMismoLote() {
        BajadaPrecioProducto cambio = cambio();
        preparar(cambio);
        BulkOperationException error = mock(BulkOperationException.class);
        when(error.getErrors()).thenReturn(List.of(new BulkWriteError(11000, "Duplicado", new BsonDocument(), 0)));
        when(lote.execute()).thenThrow(error).thenReturn(null);
        servicio.generar(cambio);
        verify(lote, times(2)).execute();
        verify(lote, times(2)).upsert(any(Query.class), any(Update.class));
    }

    @Test
    void cpNot03_duplicadoPersistenteEnOtroIndiceNoSeOculta() {
        BajadaPrecioProducto cambio = cambio();
        preparar(cambio);
        BulkOperationException error = mock(BulkOperationException.class);
        when(error.getErrors()).thenReturn(List.of(new BulkWriteError(11000, "Otro indice", new BsonDocument(), 0)));
        when(lote.execute()).thenThrow(error);
        assertThatThrownBy(() -> servicio.generar(cambio)).isSameAs(error);
        verify(lote, times(2)).execute();
    }

    @Test
    void cpNot03_reconstruirElEventoConservaSuIdentidadYDosCambiosSonDistintos() {
        BajadaPrecioProducto primero = cambio();
        BajadaPrecioProducto reconstruido = new BajadaPrecioProducto(primero.idCambioPrecio(), primero.fecha(),
                PRODUCTO, "Reloj", 100, 80, 90, 70, true, false);
        assertThat(reconstruido).isEqualTo(primero);
        assertThat(cambio().idCambioPrecio()).isNotEqualTo(primero.idCambioPrecio());
        assertThat(primero.fecha()).isBeforeOrEqualTo(Instant.now());
    }

    @Test
    void cpNot03_conservaUnIndiceCompatibleConOtroNombre() {
        BajadaPrecioProducto cambio = cambio();
        preparar(cambio, List.of(new Document("name", "indice_anterior")
                .append("key", new Document("idCliente", 1).append("idProducto", 1).append("idCambioPrecio", 1))
                .append("unique", true)
                .append("partialFilterExpression", new Document("idCambioPrecio", new Document("$type", "string")))));
        servicio.generar(cambio);
        verify(coleccion, never()).createIndex(any(Bson.class), any(IndexOptions.class));
        verify(lote).execute();
    }

    @Test
    void cpNot03_noEscribeConUnIndiceIncompatible() {
        BajadaPrecioProducto cambio = cambio();
        when(destinatarios.obtener(cambio)).thenReturn(List.of(new Destinatario(CLIENTE, 100, 80)));
        when(mongo.getCollection("alertas")).thenReturn(coleccion);
        when(coleccion.listIndexes()).thenReturn(indices);
        devolverIndices(List.of(new Document("key",
                new Document("idCliente", 1).append("idProducto", 1).append("idCambioPrecio", 1))));
        assertThatThrownBy(() -> servicio.generar(cambio)).isInstanceOf(InvalidDataAccessApiUsageException.class);
        verify(mongo, never()).bulkOps(any(BulkOperations.BulkMode.class), any(Class.class));
        verify(coleccion, never()).createIndex(any(Bson.class), any(IndexOptions.class));
    }
}
