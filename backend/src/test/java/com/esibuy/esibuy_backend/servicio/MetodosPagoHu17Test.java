package com.esibuy.esibuy_backend.servicio;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.any;
import java.time.*;
import java.util.*;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import com.esibuy.esibuy_backend.dto.*;
import com.esibuy.esibuy_backend.modelo.*;
import com.esibuy.esibuy_backend.repositorio.*;
import com.esibuy.esibuy_backend.seguridad.*;
import com.esibuy.esibuy_backend.excepcion.*;

/** HU-17 CP-PAG: contactos sinteticos, nunca proveedores reales. */
class MetodosPagoHu17Test {
    final String cliente = new ObjectId().toHexString();
    final RepositorioMetodoPago repo = mock(RepositorioMetodoPago.class);
    final CifradorContactosPago cifrador = new CifradorContactosPago(Base64.getEncoder().encodeToString(new byte[32]));
    final ServicioMetodoPago servicio = new ServicioMetodoPago(repo, Clock.systemUTC(),
            new CifradorTarjetas(Base64.getEncoder().encodeToString(new byte[32])), cifrador);

    MetodoPagoAltaDTO alta(TipoMetodoPago tipo, String dato) {
        return new MetodoPagoAltaDTO(null, null, null, null, tipo,
                tipo == TipoMetodoPago.PAYPAL ? dato : null, tipo == TipoMetodoPago.BIZUM ? dato : null);
    }

    @Test void cpPag01_registraContactosCifradosYListaTresTipos() {
        List<MetodoPago> guardados = new ArrayList<>();
        when(repo.save(any())).thenAnswer(i -> { MetodoPago m = i.getArgument(0); guardados.add(m); return m; });
        var paypal = servicio.anadir(cliente, alta(TipoMetodoPago.PAYPAL, "prueba@example.test"));
        var bizum = servicio.anadir(cliente, alta(TipoMetodoPago.BIZUM, "+34 612 345 678"));
        var tarjeta = servicio.anadir(cliente, new MetodoPagoAltaDTO("Prueba", "4242424242424242", "12/99", "123"));
        assertThat(paypal.descripcion()).isEqualTo("PayPal p***@e***");
        assertThat(bizum.descripcion()).isEqualTo("Bizum *** *** 678");
        assertThat(paypal.id()).isNotEqualTo(bizum.id()).isNotEqualTo(tarjeta.id());
        assertThat(cifrador.descifrar(guardados.get(1).getContactoCifrado(), "BIZUM:" + bizum.id())).isEqualTo("612345678");
        assertThat(guardados.get(1).getContactoCifrado()).doesNotContain("612345678");
        String json = new tools.jackson.databind.json.JsonMapper().writeValueAsString(guardados);
        assertThat(json).doesNotContain("prueba@example.test", "612345678", "contactoCifrado", "numeroCifrado");
        when(repo.buscarPorCliente(new ObjectId(cliente))).thenReturn(guardados);
        assertThat(servicio.listar(cliente)).extracting(MetodoPagoDTO::tipo)
                .containsExactly(TipoMetodoPago.PAYPAL, TipoMetodoPago.BIZUM, TipoMetodoPago.TARJETA);
        assertThat(new tools.jackson.databind.json.JsonMapper().writeValueAsString(alta(TipoMetodoPago.BIZUM, "612345678")))
                .doesNotContain("612345678");
    }

    @ParameterizedTest @ValueSource(strings={"", "sin-arroba", "a@", "a@dominio", "a..b@example.test", ".a@example.test", "@example.test",
            "a.@example.test", "a@-dominio.test", "a@dominio-.test", "a@dominio.test.", "a@.test", "a@b@example.test", "a b@example.test",
            "a@dom_inio.test"})
    void cpPag02_rechazaCorreoSinPersistir(String dato) {
        assertThatThrownBy(() -> servicio.anadir(cliente, alta(TipoMetodoPago.PAYPAL, dato))).isInstanceOf(MetodoPagoInvalidoException.class);
        verifyNoInteractions(repo);
    }
    @Test void cpPag11_aceptaCorreosConSubdominiosYRechazaLosDemasiadoLargos() {
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));
        assertThat(servicio.anadir(cliente, alta(TipoMetodoPago.PAYPAL, "a+b.c@mi-tienda.sub.example.test")).descripcion())
                .isEqualTo("PayPal a***@m***");
        String largo = "a@" + "b.".repeat(126) + "test";
        assertThatThrownBy(() -> servicio.anadir(cliente, alta(TipoMetodoPago.PAYPAL, largo)))
                .isInstanceOf(MetodoPagoInvalidoException.class);
    }
    @ParameterizedTest @ValueSource(strings={"", "912345678", "+33612345678", "61234567", "6123456789", "612-345-678"})
    void cpPag03_rechazaTelefonoSinPersistir(String dato) {
        assertThatThrownBy(() -> servicio.anadir(cliente, alta(TipoMetodoPago.BIZUM, dato))).isInstanceOf(MetodoPagoInvalidoException.class);
        verifyNoInteractions(repo);
    }
    @Test void cpPag04_contactoCifradoAutenticadoConNonceAleatorio() {
        String uno = cifrador.cifrar("612345678", "BIZUM:id");
        assertThat(cifrador.cifrar("612345678", "BIZUM:id")).isNotEqualTo(uno);
        assertThatThrownBy(() -> cifrador.descifrar(uno, "PAYPAL:id")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new CifradorContactosPago("").cifrar("612345678", "id")).isInstanceOf(IllegalStateException.class);
    }
    @Test void cpPag05_pagaPorIdConAmbosContactosYConservaHistoricos() {
        for (TipoMetodoPago tipo : List.of(TipoMetodoPago.PAYPAL, TipoMetodoPago.BIZUM)) {
            String id = new ObjectId().toHexString();
            MetodoPago metodo = MetodoPago.contacto(id, cliente, tipo, "cifrado", "descripcion segura", Instant.EPOCH);
            when(repo.buscarDelCliente(new ObjectId(id), new ObjectId(cliente))).thenReturn(Optional.of(metodo));
            var pedidos = mock(ServicioPedido.class);
            var pagos = mock(RepositorioPago.class);
            PedidoDTO pedido = new PedidoDTO(new ObjectId().toHexString(), EstadoPedido.PAGADO, Instant.EPOCH, 10, null, List.of());
            when(pedidos.realizar(cliente, false, null, null)).thenReturn(pedido);
            var resultado = new ServicioPago(pedidos, repo, pagos, Clock.systemUTC()).pagar(cliente, false, new PagarDTO(id, null));
            assertThat(resultado.idMetodoPago()).isEqualTo(id);
            assertThat(resultado.tipo()).isEqualTo(tipo);
            var captor = org.mockito.ArgumentCaptor.forClass(Pago.class);
            verify(pagos).save(captor.capture());
            assertThat(captor.getValue().getIdPedido()).isEqualTo(pedido.id());
            assertThat(captor.getValue().getTipo()).isEqualTo(tipo);
            assertThat(captor.getValue().getIdMetodoPago()).isEqualTo(id);
            assertThat(new PagoSuscripcion(cliente, metodo, 4.99, Instant.EPOCH).getTipo()).isEqualTo(tipo);
        }
        assertThat(new Pago("pedido", cliente, "4242", 1, Instant.EPOCH).getTipo()).isEqualTo(TipoMetodoPago.TARJETA);
        assertThat(new MetodoPago(cliente, "Prueba", "4242", "12/99", Instant.EPOCH).isPendienteRegistro()).isTrue();
    }
}
