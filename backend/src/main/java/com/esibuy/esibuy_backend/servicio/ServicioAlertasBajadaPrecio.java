package com.esibuy.esibuy_backend.servicio;

import java.util.List;
import java.util.Locale;
import java.util.ArrayList;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.context.event.EventListener;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.data.mongodb.BulkOperationException;
import org.springframework.data.mongodb.core.BulkOperations;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import com.esibuy.esibuy_backend.modelo.Alerta;
import com.mongodb.client.model.IndexOptions;

@Service
public class ServicioAlertasBajadaPrecio {
    public static final String INDICE_UNICO = "alertas_cliente_producto_cambio";
    private final ServicioDestinatariosBajadaPrecio destinatarios;
    private final MongoTemplate mongo;

    public ServicioAlertasBajadaPrecio(ServicioDestinatariosBajadaPrecio destinatarios, MongoTemplate mongo) {
        this.destinatarios = destinatarios;
        this.mongo = mongo;
    }

    @EventListener
    public void generar(BajadaPrecioProducto cambio) {
        List<Alerta> alertas = destinatarios.obtener(cambio).stream().map(destinatario ->
                Alerta.bajadaPrecio(destinatario.idCliente(), cambio.idProducto(),
                        String.format(Locale.of("es", "ES"), "El producto %s ha bajado de %.2f € a %.2f €",
                                cambio.nombreProducto(), destinatario.precioAnterior(), destinatario.precioNuevo()),
                        cambio.fecha(), cambio.idCambioPrecio(), destinatario.precioAnterior(), destinatario.precioNuevo()))
                .toList();
        if (alertas.isEmpty()) return;

        asegurarIndice();
        try {
            guardarLote(alertas);
        } catch (BulkOperationException error) {
            if (error.getErrors().isEmpty() || error.getErrors().stream().anyMatch(fallo -> fallo.getCode() != 11000)) {
                throw error;
            }
            guardarLote(alertas);
        }
    }

    private void asegurarIndice() {
        Document clave = new Document("idCliente", 1).append("idProducto", 1).append("idCambioPrecio", 1);
        Document parcial = new Document("idCambioPrecio", new Document("$type", "string"));
        var coleccion = mongo.getCollection("alertas");
        var existente = coleccion.listIndexes().into(new ArrayList<>()).stream()
                .filter(indice -> clave.equals(indice.get("key"))).findFirst();
        if (existente.isPresent()) {
            Document indice = existente.get();
            if (!indice.getBoolean("unique", false) || indice.getBoolean("sparse", false)
                    || !parcial.equals(indice.get("partialFilterExpression"))) {
                throw new InvalidDataAccessApiUsageException("El indice de cambios de precio es incompatible");
            }
            return;
        }
        coleccion.createIndex(clave, new IndexOptions().name(INDICE_UNICO).unique(true).partialFilterExpression(parcial));
    }

    private void guardarLote(List<Alerta> alertas) {
        BulkOperations lote = mongo.bulkOps(BulkOperations.BulkMode.UNORDERED, Alerta.class);
        for (Alerta alerta : alertas) {
            Query clave = Query.query(Criteria.where("idCliente").is(new ObjectId(alerta.getIdCliente()))
                    .and("idProducto").is(new ObjectId(alerta.getIdProducto()))
                    .and("idCambioPrecio").is(alerta.getIdCambioPrecio()));
            Update alta = new Update()
                    .setOnInsert("idCliente", new ObjectId(alerta.getIdCliente()))
                    .setOnInsert("idProducto", new ObjectId(alerta.getIdProducto()))
                    .setOnInsert("idCambioPrecio", alerta.getIdCambioPrecio())
                    .setOnInsert("tipo", alerta.getTipo().name())
                    .setOnInsert("mensaje", alerta.getMensaje())
                    .setOnInsert("fecha", alerta.getFecha())
                    .setOnInsert("leida", false)
                    .setOnInsert("precioAnterior", alerta.getPrecioAnterior())
                    .setOnInsert("precioNuevo", alerta.getPrecioNuevo());
            lote.upsert(clave, alta);
        }
        lote.execute();
    }
}
