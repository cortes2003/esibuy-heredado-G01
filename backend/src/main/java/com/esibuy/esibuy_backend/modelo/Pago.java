package com.esibuy.esibuy_backend.modelo;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * Justificante del pago de un pedido (coleccion "pagos", HU-23). El pago es ficticio: solo se anota con que tarjeta
 * (idMetodoPago estable y terminacion para presentar el historico) y cuanto se pago. Nunca numero ni CVV.
 * En justificantes heredados idMetodoPago puede ser null: no se deduce por la terminacion.
 */
@Document(collection = "pagos")
public class Pago {

    @Field(name = "idMetodoPago", targetType = FieldType.OBJECT_ID)
    private String idMetodoPago;

    private TipoMetodoPago tipo;
    private String descripcion;
    public TipoMetodoPago getTipo() { return tipo == null ? TipoMetodoPago.TARJETA : tipo; }
    public String getDescripcion() { return descripcion == null ? "**** **** **** " + ultimosDigitos : descripcion; }

    @Id
    private String id;
    @Field(name = "idPedido", targetType = FieldType.OBJECT_ID)
    private String idPedido;
    @Field(name = "idCliente", targetType = FieldType.OBJECT_ID)
    private String idCliente;
    @Field("ultimosDigitos")
    private String ultimosDigitos;
    @Field("importe")
    private double importe;
    @Field("fecha")
    private Instant fecha;

    /** Usado por Spring Data al leer de MongoDB. */
    protected Pago() {
    }

    public Pago(String idPedido, String idCliente, String ultimosDigitos, double importe, Instant fecha) {
        this.idPedido = idPedido;
        this.idCliente = idCliente;
        this.ultimosDigitos = ultimosDigitos;
        this.importe = importe;
        this.fecha = fecha;
    }

    public Pago(String idPedido, String idCliente, String idMetodoPago, String ultimosDigitos, double importe, Instant fecha) {
        this(idPedido, idCliente, ultimosDigitos, importe, fecha);
        this.idMetodoPago = idMetodoPago;
    }

    public Pago(String idPedido, String idCliente, MetodoPago metodo, double importe, Instant fecha) {
        this(idPedido, idCliente, metodo.getId(), metodo.getUltimosDigitos(), importe, fecha);
        this.tipo = metodo.getTipo();
        this.descripcion = metodo.getDescripcion();
    }

    public String getIdMetodoPago() { return idMetodoPago; }

    public String getId() {
        return id;
    }

    public String getIdPedido() {
        return idPedido;
    }

    public String getIdCliente() {
        return idCliente;
    }

    public String getUltimosDigitos() {
        return ultimosDigitos;
    }

    public double getImporte() {
        return importe;
    }

    public Instant getFecha() {
        return fecha;
    }

    @Override
    public String toString() {
        return "Pago[id=" + id + ", idPedido=" + idPedido + ", ultimosDigitos=" + ultimosDigitos + "]";
    }
}