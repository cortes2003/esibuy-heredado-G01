package com.esibuy.esibuy_backend.repositorio;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Repository;
import com.mongodb.client.model.UpdateOptions;

/** Upsert atomico por cliente/terminos; maximo una renovacion cada cinco minutos por busqueda. */
@Repository
public class RepositorioBusquedaCliente {
    private final MongoTemplate mongo;

    public RepositorioBusquedaCliente(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    public void registrar(String cliente, String terminos, Instant ahora) {
        String id;
        try {
            id = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest((cliente + ":" + terminos).getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException("Hash no disponible"); }
        Date fecha = Date.from(ahora);
        Document renovar = new Document("$lte", List.of(new Document("$ifNull", List.of("$fecha", new Date(0))),
                Date.from(ahora.minusSeconds(300))));
        Document campos = new Document("idCliente", new ObjectId(cliente)).append("terminos", terminos)
                .append("fecha", new Document("$cond", List.of(renovar, fecha, "$fecha")));
        mongo.getCollection("busquedasCliente").updateOne(new Document("_id", id),
                List.of(new Document("$set", campos)), new UpdateOptions().upsert(true));
    }
}
