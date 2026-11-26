package com.esibuy.esibuy_backend.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.ArrayList;
import java.util.List;

import org.bson.BsonDocument;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.repository.support.MongoRepositoryFactory;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.mongodb.MongoDBContainer;

import com.esibuy.esibuy_backend.dto.RespuestaRankingValoracionesDTO.ProductoValorado;
import com.esibuy.esibuy_backend.modelo.Producto;
import com.esibuy.esibuy_backend.modelo.Valoracion;
import com.esibuy.esibuy_backend.repositorio.RepositorioValoracion;
import com.esibuy.esibuy_backend.repositorio.RepositorioValoracion.ValoracionProducto;
import com.esibuy.esibuy_backend.repositorio.RepositorioVentasVendedor;
import com.esibuy.esibuy_backend.servicio.ServicioEstadisticasAdmin;
import com.esibuy.esibuy_backend.servicio.ServicioEstadisticasValoraciones;
import com.mongodb.ConnectionString;
import com.mongodb.MongoClientSettings;
import com.mongodb.client.MongoClients;
import com.mongodb.event.CommandListener;
import com.mongodb.event.CommandStartedEvent;

class RepositorioValoracionMongoTest {

    private static MongoDBContainer contenedor;
    private static String uriMongo;

    @BeforeAll
    static void prepararMongo() {
        Integer puertoLocal = Integer.getInteger("esibuy.test.mongo.localPort");
        if (puertoLocal != null) {
            uriMongo = "mongodb://127.0.0.1:" + puertoLocal + "/?serverSelectionTimeoutMS=5000";
            return;
        }
        assumeTrue(DockerClientFactory.instance().isDockerAvailable(), "Docker necesario para MongoDB de pruebas");
        contenedor = new MongoDBContainer("mongo:7.0");
        contenedor.start();
        uriMongo = contenedor.getReplicaSetUrl();
    }

    @AfterAll
    static void cerrarMongo() {
        if (contenedor != null) {
            contenedor.stop();
        }
    }

    @Test
    void cpEst16Y22CalculanLosTresTopDiezGlobalesEnMongo() {
        String baseDatos = "estadisticas_admin_" + new ObjectId().toHexString();
        List<BsonDocument> lecturas = new ArrayList<>();
        var opciones = MongoClientSettings.builder()
                .applyConnectionString(new ConnectionString(uriMongo))
                .addCommandListener(new CommandListener() {
                    @Override
                    public void commandStarted(CommandStartedEvent evento) {
                        if (baseDatos.equals(evento.getDatabaseName())
                                && List.of("aggregate", "find", "getMore", "count", "distinct")
                                        .contains(evento.getCommandName())) {
                            lecturas.add(BsonDocument.parse(evento.getCommand().toJson()));
                        }
                    }
                })
                .build();
        try (var cliente = MongoClients.create(opciones)) {
            var mongo = new MongoTemplate(cliente, baseDatos);
            var valoraciones = new MongoRepositoryFactory(mongo).getRepository(RepositorioValoracion.class);
            var servicio = new ServicioEstadisticasAdmin(
                    new RepositorioVentasVendedor(mongo), valoraciones);
            try {
                var vacio = servicio.consultar();
                assertThat(vacio.productosMasVendidos()).isEmpty();
                assertThat(vacio.productosMejorValorados()).isEmpty();
                assertThat(vacio.vendedoresMejorValorados()).isEmpty();

                var vendedorA = guardarVendedor(mongo, "Tienda A");
                var vendedorB = guardarVendedor(mongo, "Tienda B");
                var primero = guardarProducto(mongo, vendedorA, "Producto A1");
                var segundo = guardarProducto(mongo, vendedorA, "Producto A2");
                var otro = guardarProducto(mongo, vendedorB, "Producto B1");
                guardarProducto(mongo, vendedorA, "Sin actividad");

                guardarValoracion(valoraciones, primero, 5);
                for (int i = 0; i < 3; i++) {
                    guardarValoracion(valoraciones, segundo, 3);
                }
                guardarValoracion(valoraciones, otro, 5);
                guardarValoracion(valoraciones, otro, 3);
                guardarValoracion(valoraciones, new ObjectId().toHexString(), 5);
                guardarVenta(mongo, vendedorA, primero, 20, "PAGADO");
                guardarVenta(mongo, vendedorA, primero, 10, "FINALIZADO");
                guardarVenta(mongo, vendedorA, otro, 100, "PAGADO");
                guardarVenta(mongo, vendedorB, otro, 100, "CANCELADO");
                guardarVenta(mongo, vendedorB, otro, 15, "PAGADO");

                var parcial = servicio.consultar();
                assertThat(parcial.productosMejorValorados()).containsExactly(
                        new ValoracionProducto(primero, "Producto A1", 5, 1),
                        new ValoracionProducto(otro, "Producto B1", 4, 2),
                        new ValoracionProducto(segundo, "Producto A2", 3, 3));
                assertThat(parcial.vendedoresMejorValorados()).extracting(fila -> fila.media())
                        .containsExactly(4.0, 3.5);

                for (int i = 0; i < 11; i++) {
                    var vendedor = guardarVendedor(mongo, "Tienda adicional " + i);
                    var producto = guardarProducto(mongo, vendedor, "Producto adicional " + i);
                    guardarValoracion(valoraciones, producto, 2);
                    guardarVenta(mongo, vendedor, producto, 1, "PAGADO");
                }

                lecturas.clear();
                var rankings = servicio.consultar();
                assertThat(lecturas).hasSize(3).allSatisfy(comando -> {
                    assertThat(comando.containsKey("aggregate")).isTrue();
                    var pipeline = comando.getArray("pipeline").stream().map(etapa -> etapa.asDocument()).toList();
                    assertThat(pipeline).anySatisfy(etapa ->
                            assertThat(etapa.containsKey("$group")).isTrue());
                    assertThat(pipeline).anySatisfy(etapa ->
                            assertThat(etapa.containsKey("$sort")).isTrue());
                    assertThat(pipeline.stream().filter(etapa -> etapa.containsKey("$limit"))
                            .map(etapa -> etapa.getNumber("$limit").intValue()).toList()).containsExactly(10);
                });
                assertThat(lecturas).extracting(comando -> comando.getString("aggregate").getValue())
                        .containsExactly("pedidos", "valoraciones", "valoraciones");
                assertThat(rankings.productosMasVendidos()).hasSize(10);
                assertThat(rankings.productosMasVendidos().getFirst().nombreVendedor()).isEqualTo("Tienda A");
                assertThat(rankings.productosMasVendidos().getFirst().unidadesVendidas()).isEqualTo(30);
                assertThat(rankings.productosMasVendidos().get(1).nombreVendedor()).isEqualTo("Tienda B");
                assertThat(rankings.productosMasVendidos().get(1).unidadesVendidas()).isEqualTo(15);
                assertThat(rankings.productosMejorValorados()).hasSize(10);
                assertThat(rankings.productosMejorValorados().getFirst().media()).isEqualTo(5);
                assertThat(rankings.vendedoresMejorValorados()).hasSize(10);
                assertThat(rankings.vendedoresMejorValorados().getFirst().nombre()).isEqualTo("Tienda B");
                assertThat(rankings.vendedoresMejorValorados().getFirst().media()).isEqualTo(4);
                assertThat(rankings.vendedoresMejorValorados().get(1).media()).isEqualTo(3.5);
                assertThat(rankings.productosMasVendidos().subList(2, 10))
                        .allSatisfy(fila -> assertThat(fila.unidadesVendidas()).isEqualTo(1));
                assertThat(rankings.productosMejorValorados().subList(3, 10))
                        .allSatisfy(fila -> assertThat(fila.media()).isEqualTo(2));
                assertThat(rankings.vendedoresMejorValorados().subList(2, 10))
                        .allSatisfy(fila -> assertThat(fila.media()).isEqualTo(2));
            } finally {
                mongo.getDb().drop();
            }
        }
    }

    private ObjectId guardarVendedor(MongoTemplate mongo, String nombre) {
        var id = new ObjectId();
        mongo.getCollection("usuarios").insertOne(new Document("_id", id)
                .append("rol", List.of("VENDEDOR"))
                .append("perfil", new Document("nombreComercial", nombre)));
        return id;
    }

    private void guardarVenta(MongoTemplate mongo, ObjectId vendedor, String producto, int cantidad, String estado) {
        var linea = new Document("idProducto", new ObjectId(producto)).append("cantidad", cantidad);
        mongo.getCollection("pedidos").insertOne(new Document("idVendedor", vendedor)
                .append("estado", estado).append("lineas", List.of(linea)));
    }

    @Test
    void cpEst09ResumeSoloLosProductosValoradosDeCadaVendedor() {
        String baseDatos = "valoraciones_estadisticas_" + new ObjectId().toHexString();
        try (var cliente = MongoClients.create(uriMongo)) {
            var mongo = new MongoTemplate(cliente, baseDatos);
            var repositorio = new MongoRepositoryFactory(mongo).getRepository(RepositorioValoracion.class);
            var vendedorA = new ObjectId();
            var vendedorB = new ObjectId();
            var vendedorSinValoraciones = new ObjectId();
            String primero = guardarProducto(mongo, vendedorA, "Producto A1");
            String segundo = guardarProducto(mongo, vendedorA, "Producto A2");
            guardarProducto(mongo, vendedorA, "Producto A sin valoraciones");
            guardarProducto(mongo, vendedorSinValoraciones, "Producto sin valoraciones");
            String ajeno = guardarProducto(mongo, vendedorB, "Producto B1");

            guardarValoracion(repositorio, primero, 5);
            guardarValoracion(repositorio, segundo, 1);
            guardarValoracion(repositorio, segundo, 2);
            guardarValoracion(repositorio, segundo, 4);
            guardarValoracion(repositorio, ajeno, 3);
            guardarValoracion(repositorio, new ObjectId().toHexString(), 4);

            assertThat(repositorio.resumirPorVendedor(vendedorA)).containsExactlyInAnyOrder(
                    new ValoracionProducto(primero, "Producto A1", 5.0, 1),
                    new ValoracionProducto(segundo, "Producto A2", 7.0 / 3, 3));
            assertThat(repositorio.resumirPorVendedor(vendedorB)).containsExactly(
                    new ValoracionProducto(ajeno, "Producto B1", 3.0, 1));
            assertThat(repositorio.resumirPorVendedor(vendedorSinValoraciones)).isEmpty();
        }
    }

    @Test
    void cpEst10LimitaEmpatesYCalculaLaMediaGlobalConTodasLasValoraciones() {
        String baseDatos = "valoraciones_ranking_" + new ObjectId().toHexString();
        try (var cliente = MongoClients.create(uriMongo)) {
            var mongo = new MongoTemplate(cliente, baseDatos);
            var repositorio = new MongoRepositoryFactory(mongo).getRepository(RepositorioValoracion.class);
            var servicio = new ServicioEstadisticasValoraciones(repositorio);
            var vendedor = new ObjectId();
            String mejor = guardarProducto(mongo, vendedor, "Mejor");
            String peor = guardarProducto(mongo, vendedor, "Peor");
            guardarProducto(mongo, vendedor, "Sin valoraciones");
            guardarValoracion(repositorio, mejor, 5);
            guardarValoracion(repositorio, peor, 1);
            guardarValoracion(repositorio, peor, 2);
            guardarValoracion(repositorio, peor, 4);
            for (int indice = 0; indice < 11; indice++) {
                String empatado = guardarProducto(mongo, vendedor, "Empatado " + indice);
                guardarValoracion(repositorio, empatado, 3);
            }
            var otroVendedor = new ObjectId();
            String ajeno = guardarProducto(mongo, otroVendedor, "Ajeno");
            guardarValoracion(repositorio, ajeno, 1);

            var respuesta = servicio.consultar(vendedor.toHexString());

            assertThat(respuesta.mejorValorados()).hasSize(10).first()
                    .isEqualTo(new ProductoValorado(mejor, "Mejor", 5.0, 1));
            assertThat(respuesta.peorValorados()).hasSize(10).first()
                    .isEqualTo(new ProductoValorado(peor, "Peor", 7.0 / 3, 3));
            assertThat(respuesta.mejorValorados().subList(1, 10)).extracting(ProductoValorado::media)
                    .containsOnly(3.0);
            assertThat(respuesta.peorValorados().subList(1, 10)).extracting(ProductoValorado::media)
                    .containsOnly(3.0);
            assertThat(respuesta.mediaGlobal()).isEqualTo(45.0 / 15);
            assertThat(respuesta.totalValoraciones()).isEqualTo(15);
            assertThat(respuesta.productosValorados()).isEqualTo(13);

            var respuestaAjena = servicio.consultar(otroVendedor.toHexString());
            var filaAjena = new ProductoValorado(ajeno, "Ajeno", 1.0, 1);
            assertThat(respuestaAjena.mejorValorados()).containsExactly(filaAjena);
            assertThat(respuestaAjena.peorValorados()).containsExactly(filaAjena);
            assertThat(respuestaAjena.mediaGlobal()).isEqualTo(1.0);
            assertThat(respuestaAjena.totalValoraciones()).isEqualTo(1);
            assertThat(respuestaAjena.productosValorados()).isEqualTo(1);

            var vendedorSinValoraciones = new ObjectId();
            guardarProducto(mongo, vendedorSinValoraciones, "Catálogo sin valoraciones");
            var vacia = servicio.consultar(vendedorSinValoraciones.toHexString());
            assertThat(vacia.mejorValorados()).isEmpty();
            assertThat(vacia.peorValorados()).isEmpty();
            assertThat(vacia.mediaGlobal()).isNull();
            assertThat(vacia.totalValoraciones()).isZero();
            assertThat(vacia.productosValorados()).isZero();
        }
    }

    private String guardarProducto(MongoTemplate mongo, ObjectId vendedor, String nombre) {
        return mongo.insert(Producto.builder().idVendedor(vendedor.toHexString()).nombre(nombre).build()).getId();
    }

    private void guardarValoracion(RepositorioValoracion repositorio, String producto, int puntos) {
        repositorio.save(new Valoracion(producto, new ObjectId().toHexString(), new ObjectId().toHexString(), puntos));
    }
}
