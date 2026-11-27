package com.esibuy.esibuy_backend.modelo;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

@Document(collection = "alertas")
public class Alerta {

    public static final int MAX_LONGITUD_MENSAJE = 500;

    @Id
    private String id;
    @Field(name = "idCliente", targetType = FieldType.OBJECT_ID)
    private String idCliente;
    @Field(name = "idProducto", targetType = FieldType.OBJECT_ID)
    private String idProducto;
    @Field("tipo")
    private TipoAlerta tipo;
    @Field("mensaje")
    private String mensaje;
    @Field("fecha")
    private Instant fecha;
    @Field("leida")
    private boolean leida;
    private String idCambioPrecio;
    private Double precioAnterior;
    private Double precioNuevo;

    protected Alerta() {
    }

    public Alerta(String idCliente, String idProducto, TipoAlerta tipo, String mensaje, Instant fecha) {
        this.idCliente = validarId(idCliente);
        this.idProducto = validarId(idProducto);
        this.tipo = Objects.requireNonNull(tipo, "tipo");
        if (mensaje == null || mensaje.isBlank()
                || mensaje.codePointCount(0, mensaje.length()) > MAX_LONGITUD_MENSAJE) {
            throw new IllegalArgumentException("El mensaje debe tener entre 1 y 500 caracteres y no estar en blanco");
        }
        this.mensaje = mensaje;
        this.fecha = Objects.requireNonNull(fecha, "fecha");
        this.leida = false;
    }

    private static String validarId(String id) {
        if (id == null || !ObjectId.isValid(id)) {
            throw new IllegalArgumentException("El identificador debe ser un ObjectId valido");
        }
        return new ObjectId(id).toHexString();
    }

    public static Alerta bajadaPrecio(String idCliente, String idProducto, String mensaje, Instant fecha,
                                     String idCambioPrecio, double precioAnterior, double precioNuevo) {
        UUID.fromString(Objects.requireNonNull(idCambioPrecio, "idCambioPrecio"));
        if (!Double.isFinite(precioAnterior) || !Double.isFinite(precioNuevo)
                || precioNuevo < 0 || precioAnterior <= precioNuevo) {
            throw new IllegalArgumentException("La alerta debe contener una bajada real de precio");
        }
        Alerta alerta = new Alerta(idCliente, idProducto, TipoAlerta.BAJADA_PRECIO, mensaje, fecha);
        alerta.idCambioPrecio = idCambioPrecio;
        alerta.precioAnterior = precioAnterior;
        alerta.precioNuevo = precioNuevo;
        return alerta;
    }

    public String getIdCambioPrecio() { return idCambioPrecio; }
    public Double getPrecioAnterior() { return precioAnterior; }
    public Double getPrecioNuevo() { return precioNuevo; }

    public String getId() {
        return id;
    }

    public String getIdCliente() {
        return idCliente;
    }

    public String getIdProducto() {
        return idProducto;
    }

    public TipoAlerta getTipo() {
        return tipo;
    }

    public String getMensaje() {
        return mensaje;
    }

    public Instant getFecha() {
        return fecha;
    }

    public boolean isLeida() {
        return leida;
    }
}
