package com.esibuy.esibuy_backend.repositorio;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Repository;
import com.esibuy.esibuy_backend.servicio.NormalizadorBusqueda;

/**
 * HU-19: preferencias agrupadas y ranking en MongoDB; nunca carga colecciones
 * completas en Java.
 * Una contribucion por señal: favorito 50, lista 40, categoria favorita 30,
 * busqueda 25,
 * categoria de favorito 20, categoria de lista 15, categoria comprada 10.
 * Desempate por _id.
 */
@Repository
public class RepositorioRecomendaciones {

    private static final String ETAPA_FILTRAR = "$match";
    private static final String CAMPO_ID_CLIENTE = "idCliente";
    private static final String ETAPA_DESPLEGAR = "$unwind";
    private static final String ETAPA_PROYECTAR = "$project";
    private static final String SI_ES_NULO = "$ifNull";
    private static final String REF_ID_CATEGORIAS = "$idCategorias";
    private final MongoTemplate mongo;


    public RepositorioRecomendaciones(MongoTemplate mongo) {
        this.mongo = mongo;
    }


    public List<String> seleccionar(String cliente, boolean premium, Instant ahora) {
        List<ObjectId> favoritos = new ArrayList<>();
        List<ObjectId> listas = List.of();
        List<ObjectId> categorias = List.of();
        List<ObjectId> compras = List.of();
        List<String> busquedas = new ArrayList<>();
        if (cliente != null) {
            ObjectId usuario = new ObjectId(cliente);
            var perfil = mongo.getCollection("usuarios").find(new Document("_id", usuario))
                    .projection(new Document("categoriasFavoritas", 1)).first();
            if (perfil != null)
                categorias = ids(perfil, "categoriasFavoritas");
            favoritos.addAll(productosLista(usuario, true));
            favoritos.addAll(agrupar("favoritos", List.of(new Document(ETAPA_FILTRAR, new Document(CAMPO_ID_CLIENTE, usuario))),
                    "$idProducto"));
            listas = productosLista(usuario, false);
            compras = agrupar("pedidos", List.of(new Document(ETAPA_FILTRAR, new Document(CAMPO_ID_CLIENTE, usuario)
                    .append("estado",
                            new Document("$in",
                                    List.of("PAGADO", "EN_PREPARACION", "ENVIADO", "EN_REPARTO", "ENTREGADO",
                                            "FINALIZADO")))),
                    new Document(ETAPA_DESPLEGAR, "$lineas")), "$lineas.idProducto");
            // Ventana estricta independiente del retardo de borrado TTL. Ultimas 20
            // consultas distintas.
            mongo.getCollection("busquedasCliente").find(new Document(CAMPO_ID_CLIENTE, usuario)
                    .append("fecha",
                            new Document("$gt", Date.from(ahora.minusSeconds(172800))).append("$lte",
                                    Date.from(ahora))))
                    .sort(new Document("fecha", -1).append("_id", -1)).limit(20)
                    .projection(new Document("terminos", 1)).forEach(d -> {
                        String termino = NormalizadorBusqueda.normalizar(d.getString("terminos"));
                        if (!termino.isEmpty())
                            busquedas.add(termino);
                    });
        }
        Document filtro = new Document("visible", true);
        if (!premium)
            filtro.append("soloPremium", new Document("$ne", true));
        List<Document> pasos = new ArrayList<>();
        pasos.add(new Document(ETAPA_FILTRAR, filtro));
        List<Object> puntos = new ArrayList<>();
        puntos.add(puntos(new Document("$in", List.of("$_id", favoritos)), 50));
        puntos.add(puntos(new Document("$in", List.of("$_id", listas)), 40));
        puntos.add(puntos(coincideCategoria(categorias), 30));
        puntos.add(puntos(coincideCategoria(categoriasDe(favoritos)), 20));
        puntos.add(puntos(coincideCategoria(categoriasDe(listas)), 15));
        puntos.add(puntos(coincideCategoria(categoriasDe(compras)), 10));
        if (!busquedas.isEmpty()) {
            pasos.add(new Document("$lookup", new Document("from", "usuarios").append("localField", "idVendedor")
                    .append("foreignField", "_id")
                    .append("pipeline", List.of(new Document(ETAPA_PROYECTAR, new Document("perfil.nombreComercial", 1))))
                    .append("as", "tienda")));
            pasos.add(new Document("$lookup", new Document("from", "categorias")
                    .append("localField", "idCategorias").append("foreignField", "_id")
                    .append("pipeline", List.of(new Document(ETAPA_PROYECTAR, new Document("nombre", 1))))
                    .append("as", "categoriasBusqueda")));
            List<Document> coincidencias = new ArrayList<>();
            for (String termino : busquedas) {
                String patron = NormalizadorBusqueda.patron(termino);
                coincidencias.add(regex(new Document(SI_ES_NULO, List.of("$nombre", "")), patron));
                coincidencias.add(new Document("$anyElementTrue", List.of(new Document("$map",
                        new Document("input", "$categoriasBusqueda").append("as", "categoria")
                                .append("in", regex(new Document(SI_ES_NULO, List.of("$$categoria.nombre", "")), patron))))));
                coincidencias.add(regex(
                        new Document(SI_ES_NULO, List
                                .of(new Document("$arrayElemAt", List.of("$tienda.perfil.nombreComercial", 0)), "")),
                        patron));
            }
            puntos.add(puntos(new Document("$or", coincidencias), 25));
        }
        pasos.add(new Document("$set", new Document("puntuacion", new Document("$add", puntos))));
        // Puntuacion cero es el relleno reciente; un solo pipeline evita duplicados
        // entre ambas selecciones.
        pasos.add(new Document("$sort", new Document("puntuacion", -1).append("_id", -1)));
        pasos.add(new Document("$limit", 5));
        pasos.add(new Document(ETAPA_PROYECTAR, new Document("_id", 1)));
        List<String> resultado = new ArrayList<>();
        mongo.getCollection("productos").aggregate(pasos)
                .forEach(d -> resultado.add(d.getObjectId("_id").toHexString()));
        return resultado;
    }


    private List<ObjectId> productosLista(ObjectId cliente, boolean favorita) {
        return agrupar("listas", List.of(new Document(ETAPA_FILTRAR, new Document("idUsuario", cliente)
                .append("porDefecto", marcaPorDefecto(favorita))),
                new Document(ETAPA_DESPLEGAR, "$idProductos")), "$idProductos");
    }


    // La lista de favoritos es la marcada por defecto; el resto son las demas
    private static Object marcaPorDefecto(boolean favorita) {
        if (favorita) {
            return true;
        }
        return new Document("$ne", true);
    }


    private List<ObjectId> categoriasDe(List<ObjectId> productos) {
        if (productos.isEmpty())
            return List.of();
        return agrupar("productos", List.of(new Document(ETAPA_FILTRAR, new Document("_id", new Document("$in", productos))),
                new Document(ETAPA_DESPLEGAR, REF_ID_CATEGORIAS)), REF_ID_CATEGORIAS);
    }


    private List<ObjectId> agrupar(String coleccion, List<Document> prefijo, String campo) {
        List<Document> pasos = new ArrayList<>(prefijo);
        pasos.add(new Document("$group", new Document("_id", null).append("ids", new Document("$addToSet", campo))));
        Document resultado = mongo.getCollection(coleccion).aggregate(pasos).first();
        return resultado == null ? List.of() : ids(resultado, "ids");
    }


    private static List<ObjectId> ids(Document documento, String campo) {
        Object valor = documento.get(campo);
        if (!(valor instanceof List<?> lista))
            return List.of();
        return lista.stream().filter(ObjectId.class::isInstance).map(ObjectId.class::cast).toList();
    }


    private static Document coincideCategoria(List<ObjectId> categorias) {
        return new Document("$gt", List.of(new Document("$size", new Document("$setIntersection", List.of(
                new Document(SI_ES_NULO, List.of(REF_ID_CATEGORIAS, List.of())), categorias))), 0));
    }


    private static Document puntos(Object condicion, int valor) {
        return new Document("$cond", List.of(condicion, valor, 0));
    }


    private static Document regex(Object campo, String patron) {
        return new Document("$regexMatch", new Document("input", campo).append("regex", patron).append("options", "i"));
    }
}
