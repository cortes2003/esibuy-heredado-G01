package com.esibuy.esibuy_backend.dto;
import java.time.Instant;
import com.esibuy.esibuy_backend.modelo.TipoMetodoPago;
/** HU-17: instantanea segura independiente de que el metodo siga existiendo. */
public record JustificantePagoDTO(String idPedido, String idMetodoPago, TipoMetodoPago tipo,
                                 String descripcion, double importe, Instant fecha) {}
