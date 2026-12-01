package com.esibuy.esibuy_backend.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.esibuy.esibuy_backend.modelo.Alerta;
import com.esibuy.esibuy_backend.modelo.ListaProductos;
import com.esibuy.esibuy_backend.modelo.Producto;
import com.esibuy.esibuy_backend.modelo.TipoAlerta;
import com.esibuy.esibuy_backend.repositorio.RepositorioAlerta;
import com.esibuy.esibuy_backend.repositorio.RepositorioListaProductos;

@ExtendWith(MockitoExtension.class)
class ServicioAlertasDisponibilidadTest {

    private static final String ID_PRODUCTO = "64b7f0c2a1b2c3d4e5f60101";
    private static final String ID_CLIENTE_A = "64b7f0c2a1b2c3d4e5f70001";
    private static final String ID_CLIENTE_B = "64b7f0c2a1b2c3d4e5f70002";

    @Mock private RepositorioAlerta repositorioAlerta;
    @Mock private RepositorioListaProductos repositorioListas;

    private final Clock reloj = Clock.fixed(Instant.parse("2026-11-25T10:00:00Z"), ZoneOffset.UTC);

    @Test
    @SuppressWarnings("unchecked")
    void cpAle04_reposicionAvisaUnaVezAClientesQueLoTienenEnFavoritos() {
        Producto producto = producto(3, true);
        ListaProductos favoritosA = ListaProductos.favoritos(ID_CLIENTE_A);
        favoritosA.anadirProducto(ID_PRODUCTO);
        ListaProductos favoritosB = ListaProductos.favoritos(ID_CLIENTE_B);
        favoritosB.anadirProducto(ID_PRODUCTO);

        when(repositorioListas.buscarFavoritosPorProducto(new ObjectId(ID_PRODUCTO)))
                .thenReturn(List.of(favoritosA, favoritosB));

        ServicioAlertasDisponibilidad servicio = new ServicioAlertasDisponibilidad(
                repositorioAlerta, repositorioListas, reloj);
        servicio.generar(producto);

        ArgumentCaptor<List<Alerta>> captor = ArgumentCaptor.forClass(List.class);
        verify(repositorioAlerta).saveAll(captor.capture());
        assertThat(captor.getValue()).hasSize(2);
        assertThat(captor.getValue()).extracting(Alerta::getIdCliente)
                .containsExactlyInAnyOrder(ID_CLIENTE_A, ID_CLIENTE_B);
        assertThat(captor.getValue()).allSatisfy(alerta -> {
            assertThat(alerta.getIdProducto()).isEqualTo(ID_PRODUCTO);
            assertThat(alerta.getTipo()).isEqualTo(TipoAlerta.DISPONIBILIDAD);
            assertThat(alerta.getMensaje()).isEqualTo("El producto Lampara vuelve a estar disponible");
            assertThat(alerta.getFecha()).isEqualTo(reloj.instant());
            assertThat(alerta.isLeida()).isFalse();
        });
    }

    @Test
    void cpAle05_reactivacionSoloGeneraAlertaCuandoQuedaVisibleYDisponible() {
        ServicioAlertasDisponibilidad servicio = new ServicioAlertasDisponibilidad(
                repositorioAlerta, repositorioListas, reloj);
        servicio.generar(producto(1, false));

        verify(repositorioListas, never()).buscarFavoritosPorProducto(org.mockito.ArgumentMatchers.any());
        verify(repositorioAlerta, never()).saveAll(org.mockito.ArgumentMatchers.any());
    }

    private Producto producto(int stock, boolean visible) {
        return Producto.builder()
                .id(ID_PRODUCTO)
                .nombre("Lampara")
                .stock(stock)
                .visible(visible)
                .build();
    }
}
