package com.esibuy.esibuy_backend.integracion;
import static org.assertj.core.api.Assertions.assertThat;
import java.time.Instant;
import java.nio.file.Path;
import java.util.Date;
import java.util.List;
import java.util.ArrayList;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;
import org.testcontainers.utility.MountableFile;
import org.springframework.data.mongodb.core.MongoTemplate;
import com.mongodb.client.MongoClients;
import com.esibuy.esibuy_backend.repositorio.RepositorioRecomendaciones;
import com.esibuy.esibuy_backend.repositorio.RepositorioBusquedaCliente;
/** CP-RCM-03/10: Mongo real, unicamente bases aisladas por prueba. */
@Testcontainers(disabledWithoutDocker=true)
class RecomendacionesMongoTest {
    @Container static MongoDBContainer mongo = new MongoDBContainer("mongo:7.0")
        .withCopyFileToContainer(MountableFile.forHostPath(Path.of("scripts_auxiliares/migracion-recomendaciones.js")), "/tmp/hu19.js");
    static final Instant AHORA = Instant.parse("2026-11-24T12:00:00Z");
    Document producto(ObjectId id, ObjectId categoria, String nombre) {
        return new Document("_id", id).append("nombre", nombre).append("idCategorias", List.of(categoria))
                .append("visible", true).append("stock", 0);
    }
    @Test void cpRcm03_cadaFuenteMejoraRankingSinDuplicadosNiLecturasAjenas() {
        try (var cliente = MongoClients.create(mongo.getReplicaSetUrl())) {
            for (String fuente : List.of("categoria", "favorito", "lista", "compra", "busqueda", "busquedaCategoria", "antiguo")) {
                var plantilla = new MongoTemplate(cliente, "rcm_" + fuente);
                var bd = plantilla.getDb(); var usuario = new ObjectId(); var cat = new ObjectId();
                var relevante = new ObjectId("600000000000000000000001");
                bd.getCollection("productos").insertOne(producto(relevante, cat, "Lámpara salón"));
                List<String> recientes = new ArrayList<>();
                for (int i=2; i<=7; i++) {
                    var id = new ObjectId(String.format("7000000000000000000000%02d", i));
                    bd.getCollection("productos").insertOne(producto(id, new ObjectId(), "Otro")); recientes.addFirst(id.toHexString());
                }
                if (fuente.equals("categoria")) bd.getCollection("usuarios").insertOne(new Document("_id", usuario).append("categoriasFavoritas", List.of(cat)));
                if (fuente.equals("favorito") || fuente.equals("lista")) bd.getCollection("listas").insertOne(new Document("idUsuario", usuario)
                    .append("porDefecto", fuente.equals("favorito")).append("idProductos", List.of(relevante, relevante)));
                if (fuente.equals("antiguo")) bd.getCollection("favoritos").insertOne(new Document("idCliente", usuario).append("idProducto", relevante));
                if (fuente.equals("compra")) bd.getCollection("pedidos").insertOne(new Document("idCliente", usuario).append("estado", "PAGADO")
                    .append("lineas", List.of(new Document("idProducto", relevante))));
                if (fuente.equals("busqueda")) new RepositorioBusquedaCliente(plantilla).registrar(usuario.toHexString(), "lampara", AHORA);
                if (fuente.equals("busquedaCategoria")) {
                    bd.getCollection("categorias").insertOne(new Document("_id", cat).append("nombre", "Iluminación"));
                    new RepositorioBusquedaCliente(plantilla).registrar(usuario.toHexString(), "iluminacion", AHORA);
                }
                var repo = new RepositorioRecomendaciones(plantilla);
                var propios = repo.seleccionar(usuario.toHexString(), false, AHORA);
                assertThat(propios).hasSize(5).doesNotHaveDuplicates();
                assertThat(propios.getFirst()).isEqualTo(relevante.toHexString());
                assertThat(repo.seleccionar(usuario.toHexString(), false, AHORA)).isEqualTo(propios);
                assertThat(repo.seleccionar(new ObjectId().toHexString(), false, AHORA)).containsExactlyElementsOf(recientes.subList(0,5));
                assertThat(repo.seleccionar(null, false, AHORA)).containsExactlyElementsOf(recientes.subList(0,5));
                if (fuente.equals("antiguo")) assertThat(bd.getCollection("favoritos").countDocuments()).isEqualTo(1);
            }
        }
    }
    @Test void cpRcm04_filtraInactivosYPremiumPeroNoStock() {
        try (var cliente = MongoClients.create(mongo.getReplicaSetUrl())) {
            var plantilla = new MongoTemplate(cliente, "rcm_filtros"); var productos = plantilla.getCollection("productos");
            var normal = new ObjectId(); var premium = new ObjectId(); var inactivo = new ObjectId(); var sinVisible = new ObjectId();
            productos.insertMany(List.of(producto(normal,new ObjectId(),"Sin stock"),
                producto(premium,new ObjectId(),"Premium").append("soloPremium",true),
                producto(inactivo,new ObjectId(),"Oculto").append("visible",false), new Document("_id",sinVisible)));
            var repo = new RepositorioRecomendaciones(plantilla);
            assertThat(repo.seleccionar(null,false,AHORA)).containsExactly(normal.toHexString());
            assertThat(repo.seleccionar(new ObjectId().toHexString(),true,AHORA)).containsExactlyInAnyOrder(normal.toHexString(),premium.toHexString());
        }
    }
    @Test void cpRcm05_limite48HorasYDeduplicacion() {
        try (var cliente = MongoClients.create(mongo.getReplicaSetUrl())) {
            var plantilla = new MongoTemplate(cliente, "rcm_tiempo"); var usuario = new ObjectId();
            var viejo = new ObjectId("600000000000000000000001"); var nuevo = new ObjectId("700000000000000000000001");
            plantilla.getCollection("productos").insertMany(List.of(producto(viejo,new ObjectId(),"Lampara"),producto(nuevo,new ObjectId(),"Otro")));
            var busquedas = new RepositorioBusquedaCliente(plantilla);
            busquedas.registrar(usuario.toHexString(), "lampara", AHORA.minusSeconds(172800));
            var repo = new RepositorioRecomendaciones(plantilla);
            assertThat(repo.seleccionar(usuario.toHexString(), false, AHORA).getFirst()).isEqualTo(nuevo.toHexString());
            busquedas.registrar(usuario.toHexString(), "lampara", AHORA);
            busquedas.registrar(usuario.toHexString(), "lampara", AHORA.plusSeconds(1));
            assertThat(plantilla.getCollection("busquedasCliente").countDocuments()).isEqualTo(1);
            assertThat(plantilla.getCollection("busquedasCliente").find().first().getDate("fecha")).isEqualTo(Date.from(AHORA));
            assertThat(repo.seleccionar(usuario.toHexString(), false, AHORA).getFirst()).isEqualTo(viejo.toHexString());
        }
    }
    @Test void cpRcm06_migracionSimulacionTtlEIdempotencia() throws Exception {
        var simulacion = mongo.execInContainer("mongosh", "mongodb://localhost:27017/rcm_indices", "--quiet", "--file", "/tmp/hu19.js");
        assertThat(simulacion.getExitCode()).isZero();
        try (var cliente = MongoClients.create(mongo.getReplicaSetUrl())) {
            var bd = cliente.getDatabase("rcm_indices");
            assertThat(bd.listCollectionNames().into(new ArrayList<>())).doesNotContain("busquedasCliente");
            for (int i=0;i<2;i++) {
                var aplicar = mongo.execInContainer("mongosh","mongodb://localhost:27017/rcm_indices","--quiet", "--eval","globalThis.HU19_APLICAR=true","--file","/tmp/hu19.js");
                assertThat(aplicar.getExitCode()).isZero();
            }
            var indices = bd.getCollection("busquedasCliente").listIndexes().into(new ArrayList<>());
            assertThat(indices).hasSize(3);
            var ttl = indices.stream().filter(d -> "busquedas_ttl_48h".equals(d.getString("name"))).findFirst().orElseThrow();
            assertThat(((Number)ttl.get("expireAfterSeconds")).longValue()).isEqualTo(172800);
            assertThat(ttl.get("key", Document.class)).isEqualTo(new Document("fecha", 1));
        }
    }
}
