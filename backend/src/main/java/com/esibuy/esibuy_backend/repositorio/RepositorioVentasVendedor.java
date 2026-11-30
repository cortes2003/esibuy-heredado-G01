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

    private static final String UNIDADES_VENDIDAS = "unidadesVendidas";
    private static final String ETAPA_PROYECTAR = "$project";
    private static final String CAMPO_ID_PRODUCTO = "idProducto";
    private static final String A_TEXTO = "$toString";
    private static final String CAMPO_NOMBRE = "nombre";
    private static final String PRODUCTO = "producto";
    private static final String VENDEDOR = "vendedor";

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
                match(Criteria.where(UNIDADES_VENDIDAS).gt(0)),
                contexto -> new Document(ETAPA_PROYECTAR, new Document("_id", 0)
                        .append(CAMPO_ID_PRODUCTO, new Document(A_TEXTO, "$_id"))
                        .append(CAMPO_NOMBRE, "$producto.nombre")
                        .append(UNIDADES_VENDIDAS, 1))));

        if (orden == Sort.Direction.ASC) {
            // El catalogo aporta una fila con cero por producto. Sumarla conserva las ventas reales.
            etapas.add(contexto -> new Document("$unionWith", new Document("coll", catalogo)
                    .append("pipeline", List.of(
                            new Document("$match", new Document("idVendedor", idVendedor)),
                            new Document(ETAPA_PROYECTAR, new Document("_id", 0)
                                    .append(CAMPO_ID_PRODUCTO, new Document(A_TEXTO, "$_id"))
                                    .append(CAMPO_NOMBRE, 1)
                                    .append(UNIDADES_VENDIDAS, new Document("$literal", 0L)))))));
            etapas.add(contexto -> new Document("$group", new Document("_id", "$idProducto")
                    .append(CAMPO_ID_PRODUCTO, new Document("$first", "$idProducto"))
                    .append(CAMPO_NOMBRE, new Document("$first", "$nombre"))
                    .append(UNIDADES_VENDIDAS, new Document("$sum", "$unidadesVendidas"))));
        }

        etapas.add(sort(orden, UNIDADES_VENDIDAS));
        etapas.add(limit(maximo));
        Aggregation consulta = newAggregation(etapas);

        return mongo.aggregate(consulta, mongo.getCollectionName(Pedido.class), VentaProducto.class).getMappedResults();
    }

    public List<VentaGlobal> clasificarGlobal() {
        var etapas = new ArrayList<AggregationOperation>();
        etapas.add(match(pedidosNoCancelados()));
        etapas.addAll(agruparVentas(
                new Document(PRODUCTO, "$lineas.idProducto").append(VENDEDOR, "$idVendedor"),
                "_id.producto"));
        etapas.addAll(List.<AggregationOperation>of(
                contexto -> new Document("$match", new Document("$expr",
                        new Document("$eq", List.of("$_id.vendedor", "$producto.idVendedor")))),
                match(Criteria.where(UNIDADES_VENDIDAS).gt(0)),
                sort(Sort.Direction.DESC, UNIDADES_VENDIDAS),
                limit(10),
                lookup(mongo.getCollectionName(Usuario.class), "_id.vendedor", "_id", VENDEDOR),
                unwind(VENDEDOR, true),
                contexto -> new Document(ETAPA_PROYECTAR, new Document("_id", 0)
                        .append(CAMPO_ID_PRODUCTO, new Document(A_TEXTO, "$_id.producto"))
                        .append(CAMPO_NOMBRE, "$producto.nombre")
                        .append("nombreVendedor", new Document("$ifNull", List.of(
                                new Document("$cond", List.of(
                                        new Document("$eq", List.of("$vendedor.perfil.nombreComercial", "")),
                                        "Vendedor", "$vendedor.perfil.nombreComercial")), "Vendedor")))
                        .append(UNIDADES_VENDIDAS, 1))));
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
                        .append(UNIDADES_VENDIDAS, new Document("$sum", new Document("$toLong", "$lineas.cantidad")))),
                lookup(mongo.getCollectionName(Producto.class), referenciaProducto, "_id", PRODUCTO),
                unwind(PRODUCTO));
    }

    public record VentaGlobal(String idProducto, String nombre, String nombreVendedor, long unidadesVendidas) {
    }

    public record VentaProducto(String idProducto, String nombre, long unidadesVendidas) {
    }
}
