package com.esibuy.esibuy_backend.servicio;
import org.springframework.stereotype.Service;
import org.bson.types.ObjectId;
import com.esibuy.esibuy_backend.repositorio.RepositorioPago;
import com.esibuy.esibuy_backend.dto.JustificantePagoDTO;
import com.esibuy.esibuy_backend.excepcion.RecursoNoEncontradoException;
/** HU-17: consulta de justificantes siempre restringida al propietario. */
@Service
public class ServicioJustificantePago {
    private final RepositorioPago pagos;
    public ServicioJustificantePago(RepositorioPago pagos) { this.pagos = pagos; }
    public JustificantePagoDTO consultar(String cliente, String pedido) {
        if (!ObjectId.isValid(pedido)) throw new RecursoNoEncontradoException("Justificante no disponible");
        var pago = pagos.buscarDelCliente(new ObjectId(pedido), new ObjectId(cliente))
                .orElseThrow(() -> new RecursoNoEncontradoException("Justificante no disponible"));
        return new JustificantePagoDTO(pago.getIdPedido(), pago.getIdMetodoPago(), pago.getTipo(),
                pago.getDescripcion(), pago.getImporte(), pago.getFecha());
    }
}
