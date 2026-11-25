package com.esibuy.esibuy_backend.integracion;

import static org.assertj.core.api.Assertions.assertThat;

import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.repository.support.MongoRepositoryFactory;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;

import com.esibuy.esibuy_backend.dto.RespuestaRankingValoracionesDTO.ProductoValorado;
import com.esibuy.esibuy_backend.modelo.Producto;
import com.esibuy.esibuy_backend.modelo.Valoracion;
import com.esibuy.esibuy_backend.repositorio.RepositorioValoracion;
import com.esibuy.esibuy_backend.repositorio.RepositorioValoracion.ValoracionProducto;
import com.esibuy.esibuy_backend.servicio.ServicioEstadisticasValoraciones;
import com.mongodb.client.MongoClients;

@Testcontainers(disabledWithoutDocker = true)
class RepositorioValoracionMongoTest {

    @Container
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:7.0");

    @Test
    void cpEst09ResumeSoloLosProductosValoradosDeCadaVendedor() {
        String baseDatos = "valoraciones_estadisticas";
        try (var cliente = MongoClients.create(MONGO.getReplicaSetUrl(baseDatos))) {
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
        String baseDatos = "valoraciones_ranking";
        try (var cliente = MongoClients.create(MONGO.getReplicaSetUrl(baseDatos))) {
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
            String ajeno = guardarProducto(mongo, new ObjectId(), "Ajeno");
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

            var vacia = servicio.consultar(new ObjectId().toHexString());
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
