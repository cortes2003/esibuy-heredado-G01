package com.esibuy.esibuy_backend.modelo;

import java.time.Instant;
import com.fasterxml.jackson.annotation.JsonIgnore;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * HU-18: tarjeta de pago simulado con numero cifrado. Nunca almacena CVV.
 * Los documentos sin cifrado se consideran pendientes, incluso antes de migrar.
 */
@Document(collection = "metodosPago")
public class MetodoPago {

    @JsonIgnore
    @Field("numeroCifrado")
    private String numeroCifrado;
    @Field("pendienteRegistro")
    private Boolean pendienteRegistro;

    private TipoMetodoPago tipo;
    @JsonIgnore
    private String contactoCifrado;
    private String descripcion;

    public static MetodoPago contacto(String id, String cliente, TipoMetodoPago tipo, String cifrado,
                                      String descripcion, Instant fecha) {
        MetodoPago metodo = new MetodoPago();
        metodo.id = id;
        metodo.idCliente = cliente;
        metodo.tipo = tipo;
        metodo.contactoCifrado = cifrado;
        metodo.descripcion = descripcion;
        metodo.creadoEn = fecha;
        metodo.pendienteRegistro = false;
        return metodo;
    }

    public TipoMetodoPago getTipo() { return tipo == null ? TipoMetodoPago.TARJETA : tipo; }
    @JsonIgnore
    public String getContactoCifrado() { return contactoCifrado; }
    public String getDescripcion() {
        return getTipo() == TipoMetodoPago.TARJETA ? "**** **** **** " + ultimosDigitos : descripcion;
    }

    @Id
    private String id;
    @Field(name = "idCliente", targetType = FieldType.OBJECT_ID)
    private String idCliente;
    @Field("titular")
    private String titular;
    @Field("ultimosDigitos")
    private String ultimosDigitos;
    @Field("caducidad")
    private String caducidad;
    @Field("creadoEn")
    private Instant creadoEn;

    /** Usado por Spring Data al leer de MongoDB. */
    protected MetodoPago() {
    }

    public MetodoPago(String idCliente, String titular, String ultimosDigitos, String caducidad, Instant creadoEn) {
        this.idCliente = idCliente;
        this.titular = titular;
        this.ultimosDigitos = ultimosDigitos;
        this.caducidad = caducidad;
        this.creadoEn = creadoEn;
    }

    public MetodoPago(String id, String idCliente, String titular, String ultimosDigitos,
                      String caducidad, Instant creadoEn, String numeroCifrado) {
        this(idCliente, titular, ultimosDigitos, caducidad, creadoEn);
        this.id = id;
        this.tipo = TipoMetodoPago.TARJETA;
        this.numeroCifrado = numeroCifrado;
        this.pendienteRegistro = false;
    }

    @JsonIgnore
    public String getNumeroCifrado() { return numeroCifrado; }

    public boolean isPendienteRegistro() {
        String protegido = getTipo() == TipoMetodoPago.TARJETA ? numeroCifrado : contactoCifrado;
        return Boolean.TRUE.equals(pendienteRegistro) || protegido == null || protegido.isBlank();
    }

    public String getId() {
        return id;
    }

    public String getIdCliente() {
        return idCliente;
    }

    public String getTitular() {
        return titular;
    }

    public String getUltimosDigitos() {
        return ultimosDigitos;
    }

    public String getCaducidad() {
        return caducidad;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }

    /** Sin datos del titular: puede acabar en un log. */
    @Override
    public String toString() {
        return "MetodoPago[id=" + id + ", ultimosDigitos=" + ultimosDigitos + "]";
    }
}