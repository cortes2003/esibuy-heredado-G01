
package com.esibuy.esibuy_backend.configuracion;

import com.esibuy.esibuy_backend.servicio.CifradorDni;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Projections;
import com.mongodb.client.model.Updates;

import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
    name = "esibuy.dni.migrar",
    havingValue = "true"
)
public class MigracionDni implements ApplicationRunner {

    private static final Logger log =
            LoggerFactory.getLogger(MigracionDni.class);

    private final MongoTemplate mongo;
    private final CifradorDni cifrador;
    private final boolean simulacion;

    public MigracionDni(
            MongoTemplate mongo,
            CifradorDni cifrador,
            @Value("${esibuy.dni.simulacion:true}")
            boolean simulacion) {

        this.mongo = mongo;
        this.cifrador = cifrador;
        this.simulacion = simulacion;
    }

    @Override
    public void run(ApplicationArguments args) {

        MongoCollection<Document> usuarios =
                mongo.getCollection("usuarios");

        int pendientes = 0;
        int migrados = 0;
        int omitidos = 0;

        for (Document usuario : usuarios.find()
                .projection(Projections.include(
                        "email", "perfil.dni"))) {

            Document perfil =
                    usuario.get("perfil", Document.class);

            if (perfil == null) {
                omitidos++;
                continue;
            }

            String dni = perfil.getString("dni");
            String email = usuario.getString("email");

            // No volver a cifrar DNI ya protegidos
            if (dni == null || dni.isBlank()
                    || cifrador.estaCifrado(dni)) {
                omitidos++;
                continue;
            }

            if (email == null || email.isBlank()) {
                throw new IllegalStateException(
                        "Usuario sin email: migracion detenida");
            }

            pendientes++;

            // Modo simulacion: no modifica MongoDB
            if (simulacion) {
                continue;
            }

            String dniCifrado =
                    cifrador.cifrar(dni, email);

            // Solo actualiza si el DNI sigue sin cambiar
            long modificados = usuarios.updateOne(
                    Filters.and(
                            Filters.eq("_id",
                                    usuario.get("_id")),
                            Filters.eq("perfil.dni", dni)
                    ),
                    Updates.set(
                            "perfil.dni", dniCifrado)
            ).getModifiedCount();

            migrados += (int) modificados;
        }

        log.info(
                "Migracion DNI: simulacion={}, pendientes={}, migrados={}, omitidos={}",
                simulacion,
                pendientes,
                migrados,
                omitidos
        );
    }
}
