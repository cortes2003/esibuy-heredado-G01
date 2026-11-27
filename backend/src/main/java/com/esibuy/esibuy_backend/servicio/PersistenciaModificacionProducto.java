package com.esibuy.esibuy_backend.servicio;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.stereotype.Component;

import com.esibuy.esibuy_backend.excepcion.ConflictoNegocioException;
import com.esibuy.esibuy_backend.modelo.PrecioProducto;
import com.esibuy.esibuy_backend.modelo.Producto;
import com.mongodb.client.model.FindOneAndReplaceOptions;
import com.mongodb.client.model.ReturnDocument;

@Component
public class PersistenciaModificacionProducto {
    private final MongoTemplate mongo;

    public PersistenciaModificacionProducto(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    public Producto guardar(Producto producto, PrecioProducto precioAnterior, Integer stockAnterior) {
        Criteria vigente = Criteria.where("_id").is(new ObjectId(producto.getId()))
                .and("idVendedor").is(new ObjectId(producto.getIdVendedor()))
                .and("precio.base").is(precioAnterior.getBase())
                .and("precio.descuento").is(precioAnterior.getDescuento())
                .and("precio.descuentoPremium").is(precioAnterior.getDescuentoPremium())
                .and("stock").is(stockAnterior);
        Document reemplazo = new Document();
        mongo.getConverter().write(producto, reemplazo);
        Document guardado = mongo.execute(Producto.class, coleccion -> coleccion.findOneAndReplace(
                vigente.getCriteriaObject(), reemplazo, new FindOneAndReplaceOptions().returnDocument(ReturnDocument.AFTER)));
        if (guardado == null) {
            throw new ConflictoNegocioException("PRODUCTO_MODIFICADO",
                    "El producto ha cambiado mientras lo editabas. Recarga los datos antes de guardar");
        }
        return mongo.getConverter().read(Producto.class, guardado);
    }
}
