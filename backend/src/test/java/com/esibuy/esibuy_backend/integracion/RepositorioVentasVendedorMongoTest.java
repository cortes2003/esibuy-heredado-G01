package com.esibuy.esibuy_backend.integracion;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.util.List;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;

import com.esibuy.esibuy_backend.dto.EstadisticasProductosVendidosDTO.ProductoVendido;
import com.esibuy.esibuy_backend.modelo.EstadoPedido;
import com.esibuy.esibuy_backend.repositorio.RepositorioVentasVendedor;
import com.esibuy.esibuy_backend.repositorio.RepositorioVentasVendedor.VentaProducto;
import com.esibuy.esibuy_backend.servicio.ServicioEstadisticasVendedor;
import com.mongodb.client.MongoClients;

@Testcontainers(disabledWithoutDocker = true)
class RepositorioVentasVendedorMongoTest {

    @Container
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:7.0");

    @Test
    void sumaLineasPropiasYExcluyeCancelacionesYProductosAjenos() {
        String baseDatos = "ventas_clasificacion";
        try (var cliente = MongoClients.create(MONGO.getReplicaSetUrl(baseDatos))) {
            var mongo = new MongoTemplate(cliente, baseDatos);
            var repositorio = new RepositorioVentasVendedor(mongo);
            var vendedorA = new ObjectId();
            var vendedorB = new ObjectId();
            var primero = guardarProducto(mongo, vendedorA, "Producto A1");
            var segundo = guardarProducto(mongo, vendedorA, "Producto A2");
            var sinVentas = guardarProducto(mongo, vendedorA, "Producto sin ventas");
            var ajeno = guardarProducto(mongo, vendedorB, "Producto B1");

            guardarPedido(mongo, vendedorA, EstadoPedido.PAGADO, linea(primero, Integer.MAX_VALUE));
            guardarPedido(mongo, vendedorA, EstadoPedido.FINALIZADO, linea(primero, 3), linea(segundo, 2),
                    linea(ajeno, 70));
            guardarPedido(mongo, vendedorA, EstadoPedido.CANCELADO, linea(segundo, 100));
            guardarPedido(mongo, vendedorB, EstadoPedido.PAGADO, linea(ajeno, 11));

            var ventaPrimero = new VentaProducto(primero.toHexString(), "Producto A1", (long) Integer.MAX_VALUE + 3);
            var ventaSegundo = new VentaProducto(segundo.toHexString(), "Producto A2", 2);
            assertThat(repositorio.clasificar(vendedorA, Sort.Direction.DESC, 10))
                    .containsExactly(ventaPrimero, ventaSegundo);
            assertThat(repositorio.clasificar(vendedorA, Sort.Direction.ASC, 10))
                    .containsExactly(new VentaProducto(sinVentas.toHexString(), "Producto sin ventas", 0),
                            ventaSegundo, ventaPrimero);
            assertThat(repositorio.clasificar(vendedorA, Sort.Direction.DESC, 1)).containsExactly(ventaPrimero);
            assertThat(repositorio.clasificar(vendedorB, Sort.Direction.DESC, 10))
                    .containsExactly(new VentaProducto(ajeno.toHexString(), "Producto B1", 11));
        }
    }

    @Test
    void devuelveCeroParaProductosSinPedidosValidos() {
        String baseDatos = "ventas_vacias";
        try (var cliente = MongoClients.create(MONGO.getReplicaSetUrl(baseDatos))) {
            var mongo = new MongoTemplate(cliente, baseDatos);
            var repositorio = new RepositorioVentasVendedor(mongo);
            var vendedor = new ObjectId();
            var producto = guardarProducto(mongo, vendedor, "Producto A1");

            assertThat(repositorio.clasificar(vendedor, Sort.Direction.ASC, 10))
                    .containsExactly(new VentaProducto(producto.toHexString(), "Producto A1", 0));
            assertThat(repositorio.clasificar(vendedor, Sort.Direction.DESC, 10)).isEmpty();

            guardarPedido(mongo, vendedor, EstadoPedido.CANCELADO, linea(producto, 4));
            assertThat(repositorio.clasificar(vendedor, Sort.Direction.ASC, 10))
                    .containsExactly(new VentaProducto(producto.toHexString(), "Producto A1", 0));
            assertThat(repositorio.clasificar(vendedor, Sort.Direction.DESC, 10)).isEmpty();
        }
    }

    @Test
    void servicioDevuelveDosTopDiezYColeccionesVaciasComoDto() {
        String baseDatos = "ventas_servicio";
        try (var cliente = MongoClients.create(MONGO.getReplicaSetUrl(baseDatos))) {
            var mongo = new MongoTemplate(cliente, baseDatos);
            var servicio = new ServicioEstadisticasVendedor(new RepositorioVentasVendedor(mongo), Clock.systemUTC());
            var vendedor = new ObjectId();
            String idVendedor = vendedor.toHexString();

            var vacias = servicio.consultar(idVendedor);
            assertThat(vacias.masVendidos()).isEmpty();
            assertThat(vacias.menosVendidos()).isEmpty();

            var primero = guardarProducto(mongo, vendedor, "Producto 1");
            guardarPedido(mongo, vendedor, EstadoPedido.PAGADO, linea(primero, 1));
            var unico = servicio.consultar(idVendedor);
            var fila = new ProductoVendido(primero.toHexString(), "Producto 1", 1);
            assertThat(unico.masVendidos()).containsExactly(fila);
            assertThat(unico.menosVendidos()).containsExactly(fila);

            for (int unidades = 2; unidades <= 11; unidades++) {
                var producto = guardarProducto(mongo, vendedor, "Producto " + unidades);
                guardarPedido(mongo, vendedor, EstadoPedido.PAGADO, linea(producto, unidades));
            }
            var empatado = guardarProducto(mongo, vendedor, "Producto empatado");
            guardarPedido(mongo, vendedor, EstadoPedido.PAGADO, linea(empatado, 10));

            var top = servicio.consultar(idVendedor);
            assertThat(top.masVendidos()).extracting(ProductoVendido::unidadesVendidas)
                    .containsExactly(11L, 10L, 10L, 9L, 8L, 7L, 6L, 5L, 4L, 3L);
            assertThat(top.menosVendidos()).extracting(ProductoVendido::unidadesVendidas)
                    .containsExactly(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 10L);
        }
    }

    @Test
    void servicioSumaPedidosValidosYExcluyeLasUnidadesCanceladas() {
        String baseDatos = "ventas_servicio_cancelaciones";
        try (var cliente = MongoClients.create(MONGO.getReplicaSetUrl(baseDatos))) {
            var mongo = new MongoTemplate(cliente, baseDatos);
            var servicio = new ServicioEstadisticasVendedor(new RepositorioVentasVendedor(mongo), Clock.systemUTC());
            var vendedor = new ObjectId();
            var primero = guardarProducto(mongo, vendedor, "Producto A");
            var segundo = guardarProducto(mongo, vendedor, "Producto B");
            var cancelado = guardarProducto(mongo, vendedor, "Producto C");

            guardarPedido(mongo, vendedor, EstadoPedido.PAGADO, linea(primero, 3), linea(segundo, 2));
            guardarPedido(mongo, vendedor, EstadoPedido.FINALIZADO, linea(primero, 4));
            guardarPedido(mongo, vendedor, EstadoPedido.CANCELADO,
                    linea(primero, 25), linea(segundo, 50), linea(cancelado, 10));

            var top = servicio.consultar(vendedor.toHexString());
            var ventaA = new ProductoVendido(primero.toHexString(), "Producto A", 7);
            var ventaB = new ProductoVendido(segundo.toHexString(), "Producto B", 2);
            var ventaC = new ProductoVendido(cancelado.toHexString(), "Producto C", 0);
            assertThat(top.masVendidos()).containsExactly(ventaA, ventaB);
            assertThat(top.menosVendidos()).containsExactly(ventaC, ventaB, ventaA);
        }
    }

    @Test
    void servicioDistingueEntreCatalogoVacioYProductosSinVentas() {
        String baseDatos = "ventas_servicio_ausencia";
        try (var cliente = MongoClients.create(MONGO.getReplicaSetUrl(baseDatos))) {
            var mongo = new MongoTemplate(cliente, baseDatos);
            var servicio = new ServicioEstadisticasVendedor(new RepositorioVentasVendedor(mongo), Clock.systemUTC());
            var vendedor = new ObjectId();
            String idVendedor = vendedor.toHexString();

            var sinCatalogo = servicio.consultar(idVendedor);
            assertThat(sinCatalogo.masVendidos()).isEmpty();
            assertThat(sinCatalogo.menosVendidos()).isEmpty();

            var producto = guardarProducto(mongo, vendedor, "Producto A");
            var sinVentas = servicio.consultar(idVendedor);
            assertThat(sinVentas.masVendidos()).isEmpty();
            assertThat(sinVentas.menosVendidos())
                    .containsExactly(new ProductoVendido(producto.toHexString(), "Producto A", 0));

            guardarPedido(mongo, vendedor, EstadoPedido.CANCELADO, linea(producto, 9));
            assertThat(servicio.consultar(idVendedor)).isEqualTo(sinVentas);
        }
    }

    private ObjectId guardarProducto(MongoTemplate mongo, ObjectId vendedor, String nombre) {
        var id = new ObjectId();
        mongo.getCollection("productos")
                .insertOne(new Document("_id", id).append("idVendedor", vendedor).append("nombre", nombre));
        return id;
    }

    private void guardarPedido(MongoTemplate mongo, ObjectId vendedor, EstadoPedido estado, Document... lineas) {
        mongo.getCollection("pedidos").insertOne(new Document("idVendedor", vendedor)
                .append("estado", estado.name()).append("lineas", List.of(lineas)));
    }

    private Document linea(ObjectId producto, int cantidad) {
        return new Document("idProducto", producto).append("cantidad", cantidad);
    }
}
