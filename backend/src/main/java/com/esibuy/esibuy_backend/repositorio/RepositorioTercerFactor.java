package com.esibuy.esibuy_backend.repositorio;

import java.time.Instant;
import java.util.Date;

import org.bson.Document;
import org.bson.conversions.Bson;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Repository;

import com.esibuy.esibuy_backend.modelo.Usuario;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Updates;

/**
 * Operaciones atomicas sobre el subdocumento tercerFactor de usuarios (HU-14). Como RepositorioDosFactores, usa el driver
 * porque cada cambio lleva su condicion (activar solo si estaba inactivo, desactivar solo si estaba activo) y asi dos peticiones
 * simultaneas no se pisan. No guarda ningun secreto: el 3FA es un codigo efimero que viaja por correo. Tests:
 * RepositorioTercerFactorIntegracionMongoTest (CP-3FA-91 a CP-3FA-95).
 */
@Repository
public class RepositorioTercerFactor {

    private static final String TERCER_FACTOR = "tercerFactor";
    private static final String ACTIVO = TERCER_FACTOR + ".activo";

    private final MongoTemplate mongo;

    public RepositorioTercerFactor(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    /** Activa el 3FA si la cuenta no lo tenia activo. @return false si no existe o ya estaba activo. */
    public boolean activar(String idUsuario, Instant ahora) {
        ObjectId id = exigirObjectId(idUsuario);
        if (ahora == null) {
            throw new IllegalArgumentException("ahora es obligatorio");
        }
        Bson condicion = Filters.and(Filters.eq("_id", id), Filters.ne(ACTIVO, true));
        Bson cambio = Updates.set(TERCER_FACTOR, new Document("activo", true).append("activadoEn", Date.from(ahora)));
        return usuarios().updateOne(condicion, cambio).getMatchedCount() > 0;
    }

    /** Desactiva el 3FA (elimina el subdocumento) si estaba activo. @return false si no existe o no estaba activo. */
    public boolean desactivar(String idUsuario) {
        ObjectId id = exigirObjectId(idUsuario);
        Bson condicion = Filters.and(Filters.eq("_id", id), Filters.eq(ACTIVO, true));
        return usuarios().updateOne(condicion, Updates.unset(TERCER_FACTOR)).getMatchedCount() > 0;
    }

    private MongoCollection<Document> usuarios() {
        return mongo.getCollection(mongo.getCollectionName(Usuario.class));
    }

    private static ObjectId exigirObjectId(String id) {
        // ObjectId.isValid solo admite 24 caracteres hexadecimales: un texto con operadores no llega a la consulta
        if (id == null || !ObjectId.isValid(id)) {
            throw new IllegalArgumentException("El identificador de usuario no es valido");
        }
        return new ObjectId(id);
    }
}
