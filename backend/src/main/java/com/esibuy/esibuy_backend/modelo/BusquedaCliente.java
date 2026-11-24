package com.esibuy.esibuy_backend.modelo;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/** HU-19: ultima busqueda equivalente; TTL gestionado por migracion, no al arrancar. */
@Document("busquedasCliente")
public class BusquedaCliente {
    @Id
    private String id;
    @Field(targetType = FieldType.OBJECT_ID)
    private String idCliente;
    private String terminos;
    private Instant fecha;

    public String getId() {
        return id;
    }

    public String getIdCliente() {
        return idCliente;
    }

    public String getTerminos() {
        return terminos;
    }

    public Instant getFecha() {
        return fecha;
    }
    @Override
    public String toString() {
        return "BusquedaCliente[datos=OCULTOS]";
    }
}
