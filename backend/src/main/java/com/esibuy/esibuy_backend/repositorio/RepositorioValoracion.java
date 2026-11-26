package com.esibuy.esibuy_backend.repositorio;

import java.util.List;

import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.repository.Aggregation;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import com.esibuy.esibuy_backend.modelo.Valoracion;

public interface RepositorioValoracion extends MongoRepository<Valoracion, String> {

    String AGRUPAR_POR_PRODUCTO = "{ '$group': { '_id': '$idProducto', 'media': { '$avg': '$puntos' }, "
            + "'sumaPuntos': { '$sum': '$puntos' }, 'numeroValoraciones': { '$sum': 1 } } }";
    String UNIR_CATALOGO = "{ '$lookup': { 'from': 'productos', 'localField': '_id', "
            + "'foreignField': '_id', 'as': 'producto' } }";
    String EXTRAER_PRODUCTO = "{ '$unwind': '$producto' }";
    String FILTRAR_VENDEDOR = "{ '$match': { 'producto.idVendedor': ?0 } }";
    String PROYECTAR_PRODUCTO = "{ '$project': { '_id': 0, 'identificador': { '$toString': '$_id' }, "
            + "'nombre': '$producto.nombre', 'media': 1, 'numeroValoraciones': 1 } }";

    @Query("{ 'idCliente': ?0 }")
    List<Valoracion> buscarPorCliente(ObjectId idCliente);

    @Query(value = "{ 'idCliente': ?0, 'idPedido': ?1, 'idProducto': ?2 }", exists = true)
    boolean existe(ObjectId idCliente, ObjectId idPedido, ObjectId idProducto);

    @Query("{ 'idProducto': { '$in': ?0 } }")
    List<Valoracion> buscarPorProductos(List<ObjectId> ids);

    // HU-21: valoraciones de un producto, para su media en la ficha
    @Query("{ 'idProducto': ?0 }")
    List<Valoracion> buscarPorProducto(ObjectId idProducto);

    @Aggregation(pipeline = {
            AGRUPAR_POR_PRODUCTO, UNIR_CATALOGO, EXTRAER_PRODUCTO, FILTRAR_VENDEDOR, PROYECTAR_PRODUCTO
    })
    List<ValoracionProducto> resumirPorVendedor(ObjectId idVendedor);

    @Aggregation(pipeline = {
            AGRUPAR_POR_PRODUCTO, UNIR_CATALOGO, EXTRAER_PRODUCTO, FILTRAR_VENDEDOR,
            "{ '$facet': { "
                    + "'mejorValorados': [{ '$sort': { 'media': -1 } }, { '$limit': 10 }, " + PROYECTAR_PRODUCTO + "], "
                    + "'peorValorados': [{ '$sort': { 'media': 1 } }, { '$limit': 10 }, " + PROYECTAR_PRODUCTO + "], "
                    + "'totales': [{ '$group': { '_id': null, 'sumaPuntos': { '$sum': '$sumaPuntos' }, "
                    + "'totalValoraciones': { '$sum': '$numeroValoraciones' }, "
                    + "'productosValorados': { '$sum': 1 } } }] } }"
    })
    ClasificacionValoraciones clasificarPorVendedor(ObjectId idVendedor);

    @Aggregation(pipeline = {
            AGRUPAR_POR_PRODUCTO, UNIR_CATALOGO, EXTRAER_PRODUCTO,
            "{ '$sort': { 'media': -1 } }", "{ '$limit': 10 }", PROYECTAR_PRODUCTO
    })
    List<ValoracionProducto> clasificarProductosGlobal();

    @Aggregation(pipeline = {
            AGRUPAR_POR_PRODUCTO, UNIR_CATALOGO, EXTRAER_PRODUCTO,
            "{ '$group': { '_id': '$producto.idVendedor', 'puntos': { '$sum': '$sumaPuntos' }, "
                    + "'valoraciones': { '$sum': '$numeroValoraciones' } } }",
            "{ '$lookup': { 'from': 'usuarios', 'localField': '_id', 'foreignField': '_id', 'as': 'vendedor' } }",
            "{ '$unwind': '$vendedor' }",
            "{ '$match': { 'vendedor.rol': 'VENDEDOR' } }",
            "{ '$project': { '_id': 0, 'idVendedor': { '$toString': '$_id' }, "
                    + "'nombre': { '$cond': [{ '$eq': [{ '$ifNull': ['$vendedor.perfil.nombreComercial', ''] }, ''] }, "
                    + "'Vendedor', '$vendedor.perfil.nombreComercial'] }, "
                    + "'media': { '$divide': ['$puntos', '$valoraciones'] } } }",
            "{ '$sort': { 'media': -1 } }", "{ '$limit': 10 }"
    })
    List<VendedorValorado> clasificarVendedoresGlobal();

    record VendedorValorado(String idVendedor, String nombre, double media) {
    }

    record ValoracionProducto(@Field("identificador") String idProducto, String nombre, double media,
                              long numeroValoraciones) {
    }

    record ClasificacionValoraciones(List<ValoracionProducto> mejorValorados, List<ValoracionProducto> peorValorados,
                                      List<TotalesValoraciones> totales) {
    }

    record TotalesValoraciones(long sumaPuntos, long totalValoraciones, long productosValorados) {
    }
}
