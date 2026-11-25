package com.esibuy.esibuy_backend.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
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
import com.esibuy.esibuy_backend.modelo.Categoria;
import com.esibuy.esibuy_backend.modelo.DosFactores;
import com.esibuy.esibuy_backend.modelo.PerfilUsuario;
import com.esibuy.esibuy_backend.modelo.Producto;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.modelo.Usuario;
import com.esibuy.esibuy_backend.repositorio.RepositorioAlerta;
import com.esibuy.esibuy_backend.repositorio.RepositorioCategoria;
import com.esibuy.esibuy_backend.repositorio.RepositorioUsuario;

@ExtendWith(MockitoExtension.class)
class ServicioAlertasNuevosProductosTest {

    private static final String ID_CLIENTE = "64b7f0c2a1b2c3d4e5f70001";
    private static final String ID_PREMIUM = "64b7f0c2a1b2c3d4e5f70002";
    private static final String ID_HOGAR = "64b7f0c2a1b2c3d4e5f70201";
    private static final String ID_PRODUCTO = "64b7f0c2a1b2c3d4e5f70101";

    @Mock private RepositorioAlerta repositorioAlerta;
    @Mock private RepositorioUsuario repositorioUsuario;
    @Mock private RepositorioCategoria repositorioCategoria;

    private final Clock reloj = Clock.fixed(Instant.parse("2026-11-25T10:00:00Z"), ZoneOffset.UTC);

    @Test
    @SuppressWarnings("unchecked")
    void cpAle01_productoActivo_avisaUnaVezAClientesDeLasCategoriasCoincidentes() {
        Producto producto = producto(false);
        Usuario cliente = usuario(ID_CLIENTE, Rol.CLIENTE);
        cliente.actualizarCategoriasFavoritas(List.of(ID_HOGAR));
        Usuario premium = usuario(ID_PREMIUM, Rol.PREMIUM);
        premium.actualizarCategoriasFavoritas(List.of(ID_HOGAR));

        when(repositorioCategoria.findAllById(List.of(ID_HOGAR)))
                .thenReturn(List.of(new Categoria(ID_HOGAR, "Hogar", "Decoracion")));
        when(repositorioUsuario.buscarClientesPorCategoriasFavoritas(List.of(new ObjectId(ID_HOGAR))))
                .thenReturn(List.of(cliente, premium));

        ServicioAlertasNuevosProductos servicio = new ServicioAlertasNuevosProductos(
                repositorioAlerta, repositorioUsuario, repositorioCategoria, reloj);
        servicio.generar(producto);

        ArgumentCaptor<List<Alerta>> captor = ArgumentCaptor.forClass(List.class);
        verify(repositorioAlerta).saveAll(captor.capture());
        assertThat(captor.getValue()).hasSize(2);
        assertThat(captor.getValue()).allSatisfy(alerta -> {
            assertThat(alerta.getIdProducto()).isEqualTo(ID_PRODUCTO);
            assertThat(alerta.getTipo().name()).isEqualTo("NUEVO_PRODUCTO");
            assertThat(alerta.getMensaje()).isEqualTo("Nuevo producto Lampara en categorias favoritas: Hogar");
            assertThat(alerta.getFecha()).isEqualTo(reloj.instant());
            assertThat(alerta.isLeida()).isFalse();
        });
        assertThat(captor.getValue().stream().map(Alerta::getIdCliente).toList())
                .containsExactlyInAnyOrder(ID_CLIENTE, ID_PREMIUM);
    }

    @Test
    @SuppressWarnings("unchecked")
    void cpAle02_productoSoloPremium_noAvisaAClienteNormalPeroSiAPremium() {
        Producto producto = producto(true);
        Usuario cliente = usuario(ID_CLIENTE, Rol.CLIENTE);
        cliente.actualizarCategoriasFavoritas(List.of(ID_HOGAR));
        Usuario premium = usuario(ID_PREMIUM, Rol.PREMIUM);
        premium.actualizarCategoriasFavoritas(List.of(ID_HOGAR));

        when(repositorioCategoria.findAllById(List.of(ID_HOGAR)))
                .thenReturn(List.of(new Categoria(ID_HOGAR, "Hogar", "Decoracion")));
        when(repositorioUsuario.buscarClientesPorCategoriasFavoritas(List.of(new ObjectId(ID_HOGAR))))
                .thenReturn(List.of(cliente, premium));

        ServicioAlertasNuevosProductos servicio = new ServicioAlertasNuevosProductos(
                repositorioAlerta, repositorioUsuario, repositorioCategoria, reloj);
        servicio.generar(producto);

        ArgumentCaptor<List<Alerta>> captor = ArgumentCaptor.forClass(List.class);
        verify(repositorioAlerta).saveAll(captor.capture());
        assertThat(captor.getValue()).singleElement().satisfies(alerta ->
                assertThat(alerta.getIdCliente()).isEqualTo(ID_PREMIUM));
    }

    @Test
    void cpAle03_productoInactivoNoGeneraAlertas() {
        Producto producto = Producto.builder()
                .id(ID_PRODUCTO)
                .idCategorias(List.of(ID_HOGAR))
                .nombre("Lampara")
                .visible(false)
                .soloPremium(false)
                .build();

        ServicioAlertasNuevosProductos servicio = new ServicioAlertasNuevosProductos(
                repositorioAlerta, repositorioUsuario, repositorioCategoria, reloj);
        servicio.generar(producto);

        verify(repositorioUsuario, never()).buscarClientesPorCategoriasFavoritas(any());
        verify(repositorioAlerta, never()).saveAll(any());
    }

    private Producto producto(boolean soloPremium) {
        return Producto.builder()
                .id(ID_PRODUCTO)
                .idCategorias(List.of(ID_HOGAR))
                .nombre("Lampara")
                .visible(true)
                .soloPremium(soloPremium)
                .build();
    }

    private Usuario usuario(String id, Rol rol) {
        return new Usuario(id, id + "@ejemplo.es", "hash", rol,
                PerfilUsuario.builder().build(), DosFactores.pendiente("1:c2VjcmV0by", Instant.EPOCH));
    }
}
