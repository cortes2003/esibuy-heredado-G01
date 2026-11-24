package com.esibuy.esibuy_backend.servicio;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.time.Instant;
import java.util.Optional;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import com.esibuy.esibuy_backend.modelo.*;
import com.esibuy.esibuy_backend.repositorio.RepositorioPago;
import com.esibuy.esibuy_backend.excepcion.RecursoNoEncontradoException;
/** CP-PAG-09: historial sin contactos completos ni acceso a terceros. */
class ServicioJustificantePagoTest {
    @Test void cpPag09_historialPropioYAjeno() {
        var repo = mock(RepositorioPago.class);
        var servicio = new ServicioJustificantePago(repo);
        var cliente = new ObjectId(); var pedido = new ObjectId();
        when(repo.buscarDelCliente(pedido, cliente)).thenReturn(Optional.of(
                new Pago(pedido.toHexString(), cliente.toHexString(), "4242", 10, Instant.EPOCH)));
        var dto = servicio.consultar(cliente.toHexString(), pedido.toHexString());
        assertThat(dto.tipo()).isEqualTo(TipoMetodoPago.TARJETA);
        assertThat(dto.descripcion()).isEqualTo("**** **** **** 4242");
        assertThat(dto.idMetodoPago()).isNull();
        assertThatThrownBy(() -> servicio.consultar(new ObjectId().toHexString(), pedido.toHexString()))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> servicio.consultar(cliente.toHexString(), "invalido"))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }
}
