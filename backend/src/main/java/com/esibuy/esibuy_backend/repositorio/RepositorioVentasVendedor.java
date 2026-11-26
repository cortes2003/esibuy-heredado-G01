package com.esibuy.esibuy_backend.repositorio;

import static org.springframework.data.mongodb.core.aggregation.Aggregation.limit;
import static org.springframework.data.mongodb.core.aggregation.Aggregation.lookup;
import static org.springframework.data.mongodb.core.aggregation.Aggregation.match;
import static org.springframework.data.mongodb.core.aggregation.Aggregation.newAggregation;
import static org.springframework.data.mongodb.core.aggregation.Aggregation.sort;
import static org.springframework.data.mongodb.core.aggregation.Aggregation.unwind;

import java.util.ArrayList;
import java.util.List;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationOperation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.stereotype.Repository;

import com.esibuy.esibuy_backend.modelo.EstadoPedido;
import com.esibuy.esibuy_backend.modelo.Pedido;
import com.esibuy.esibuy_backend.modelo.Producto;
import com.esibuy.esibuy_backend.modelo.Usuario;

@Repository
public class RepositorioVentasVendedor {

    private final MongoTemplate mongo;

    public RepositorioVentasVendedor(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    public List<VentaProducto> clasificar(ObjectId idVendedor, Sort.Direction orden, int maximo) {
        String catalogo = mongo.getCollectionName(Producto.class);
        var etapas = new ArrayList<AggregationOperation>();
        etapas.add(match(pedidosNoCancelados().and("idVendedor").is(idVendedor)));
        etapas.addAll(agruparVentas("$lineas.idProducto", "_id"));
        etapas.addAll(List.<AggregationOperation>of(
                match(Criteria.where("producto.idVendedor").is(idVendedor)),
                match(Criteria.where("unidadesVendidas").gt(0)),
                contexto -> new Document("$project", new Document("_id", 0)
                        .append("idProducto", new Document("$toString", "$_id"))
                        .append("nombre", "$producto.nombre")
                        .append("unidadesVendidas", 1))));

        if (orden == Sort.Direction.ASC) {
            // El catalogo aporta una fila con cero por producto. Sumarla conserva las ventas reales.
            etapas.add(contexto -> new Document("$unionWith", new Document("coll", catalogo)
                    .append("pipeline", List.of(
                            new Document("$match", new Document("idVendedor", idVendedor)),
                            new Document("$project", new Document("_id", 0)
                                    .append("idProducto", new Document("$toString", "$_id"))
                                    .append("nombre", 1)
                                    .append("unidadesVendidas", new Document("$literal", 0L)))))));
            etapas.add(contexto -> new Document("$group", new Document("_id", "$idProducto")
                    .append("idProducto", new Document("$first", "$idProducto"))
                    .append("nombre", new Document("$first", "$nombre"))
                    .append("unidadesVendidas", new Document("$sum", "$unidadesVendidas"))));
        }

        etapas.add(sort(orden, "unidadesVendidas"));
        etapas.add(limit(maximo));
        Aggregation consulta = newAggregation(etapas);

        return mongo.aggregate(consulta, mongo.getCollectionName(Pedido.class), VentaProducto.class).getMappedResults();
    }

    public List<VentaGlobal> clasificarGlobal() {
        var etapas = new ArrayList<AggregationOperation>();
        etapas.add(match(pedidosNoCancelados()));
        etapas.addAll(agruparVentas(
                new Document("producto", "$lineas.idProducto").append("vendedor", "$idVendedor"),
                "_id.producto"));
        etapas.addAll(List.<AggregationOperation>of(
                contexto -> new Document("$match", new Document("$expr",
                        new Document("$eq", List.of("$_id.vendedor", "$producto.idVendedor")))),
                match(Criteria.where("unidadesVendidas").gt(0)),
                sort(Sort.Direction.DESC, "unidadesVendidas"),
                limit(10),
                lookup(mongo.getCollectionName(Usuario.class), "_id.vendedor", "_id", "vendedor"),
                unwind("vendedor", true),
                contexto -> new Document("$project", new Document("_id", 0)
                        .append("idProducto", new Document("$toString", "$_id.producto"))
                        .append("nombre", "$producto.nombre")
                        .append("nombreVendedor", new Document("$ifNull", List.of(
                                new Document("$cond", List.of(
                                        new Document("$eq", List.of("$vendedor.perfil.nombreComercial", "")),
                                        "Vendedor", "$vendedor.perfil.nombreComercial")), "Vendedor")))
                        .append("unidadesVendidas", 1))));
        return mongo.aggregate(newAggregation(etapas), mongo.getCollectionName(Pedido.class), VentaGlobal.class)
                .getMappedResults();
    }

    private Criteria pedidosNoCancelados() {
        return Criteria.where("estado").ne(EstadoPedido.CANCELADO.name());
    }

    private List<AggregationOperation> agruparVentas(Object claveProducto, String referenciaProducto) {
        return List.of(
                unwind("lineas"),
                contexto -> new Document("$group", new Document("_id", claveProducto)
                        .append("unidadesVendidas", new Document("$sum", new Document("$toLong", "$lineas.cantidad")))),
                lookup(mongo.getCollectionName(Producto.class), referenciaProducto, "_id", "producto"),
                unwind("producto"));
    }

    public record VentaGlobal(String idProducto, String nombre, String nombreVendedor, long unidadesVendidas) {
    }

    public record VentaProducto(String idProducto, String nombre, long unidadesVendidas) {
    }
}
