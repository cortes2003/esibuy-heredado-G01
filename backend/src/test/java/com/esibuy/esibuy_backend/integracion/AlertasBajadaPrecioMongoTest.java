package com.esibuy.esibuy_backend.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.mongodb.BulkOperationException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.esibuy.esibuy_backend.dto.ProductoAltaDTO;
import com.esibuy.esibuy_backend.excepcion.ConflictoNegocioException;
import com.esibuy.esibuy_backend.modelo.Alerta;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.modelo.Producto;
import com.esibuy.esibuy_backend.modelo.TipoAlerta;
import com.esibuy.esibuy_backend.repositorio.RepositorioAlerta;
import com.esibuy.esibuy_backend.servicio.BajadaPrecioProducto;
import com.esibuy.esibuy_backend.servicio.ServicioAlertasBajadaPrecio;
import com.esibuy.esibuy_backend.servicio.ServicioProducto;
import com.esibuy.esibuy_backend.servicio.PersistenciaModificacionProducto;
import com.mongodb.MongoWriteException;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Updates;

@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class AlertasBajadaPrecioMongoTest extends IntegracionLoginBase {
    private final ObjectId producto = new ObjectId();
    private final ObjectId categoria = new ObjectId();
    private final List<ObjectId> cuentas = new ArrayList<>();
    @Autowired private MongoTemplate mongo;
    @Autowired private ServicioAlertasBajadaPrecio servicio;
    @Autowired private ServicioProducto productos;
    @Autowired private ApplicationEventPublisher eventos;
    @Autowired private RepositorioAlerta alertas;
    @Autowired private PersistenciaModificacionProducto persistencia;

    private ObjectId cliente(Rol rol) {
        ObjectId id = new ObjectId();
        cuentas.add(id);
        mongo.getCollection("usuarios").insertOne(new Document("_id", id)
                .append("email", "cp-hu6-not03-" + UUID.randomUUID() + "@ejemplo.es")
                .append("password", "hash-de-prueba").append("rol", List.of(rol.name())).append("estado", "ACTIVO")
                .append("perfil", new Document("nombre", "Ana").append("apellidos", "Garcia")));
        mongo.getCollection("listas").insertOne(new Document("idUsuario", id).append("nombre", "Favoritos")
                .append("porDefecto", true).append("idProductos", List.of(producto)));
        return id;
    }

    private BajadaPrecioProducto cambio(double anterior, double nuevo) {
        return new BajadaPrecioProducto(producto.toHexString(), "Reloj", anterior, nuevo,
                anterior - 10, nuevo - 10, true, false);
    }

    private List<Document> documentos() {
        return mongo.getCollection("alertas").find(Filters.eq("idProducto", producto))
                .sort(new Document("_id", 1)).into(new ArrayList<>());
    }

    private ObjectId crearProducto() {
        ObjectId vendedor = new ObjectId();
        mongo.getCollection("categorias").insertOne(new Document("_id", categoria)
                .append("nombre", "Categoria " + categoria.toHexString()).append("descripcion", "Categoria de prueba."));
        mongo.getCollection("productos").insertOne(new Document("_id", producto).append("idVendedor", vendedor)
                .append("idCategorias", List.of(categoria)).append("nombre", "Reloj").append("descripcion", "Reloj de prueba.")
                .append("precio", new Document("base", 100.0)).append("stock", 4).append("visible", true));
        return vendedor;
    }

    @AfterEach
    void limpiar() {
        mongo.getCollection("alertas").deleteMany(Filters.eq("idProducto", producto));
        mongo.getCollection("listas").deleteMany(Filters.in("idUsuario", cuentas));
        mongo.getCollection("usuarios").deleteMany(Filters.in("_id", cuentas));
        mongo.getCollection("productos").deleteOne(Filters.eq("_id", producto));
        mongo.getCollection("categorias").deleteOne(Filters.eq("_id", categoria));
    }

    @Test
    void cpNot03_eventoGeneraUnaPorClienteConPreciosHistoricosYReintentoConservaLaLectura() {
        ObjectId normal = cliente(Rol.CLIENTE);
        ObjectId premium = cliente(Rol.PREMIUM);
        BajadaPrecioProducto cambio = cambio(100, 80);
        eventos.publishEvent(cambio);
        assertThat(documentos()).hasSize(2);
        Document avisoNormal = mongo.getCollection("alertas").find(Filters.and(
                Filters.eq("idProducto", producto), Filters.eq("idCliente", normal))).first();
        assertThat(avisoNormal).containsEntry("precioAnterior", 100.0).containsEntry("precioNuevo", 80.0)
                .containsEntry("idCambioPrecio", cambio.idCambioPrecio()).containsEntry("leida", false)
                .containsEntry("fecha", Date.from(cambio.fecha()));
        Document avisoPremium = mongo.getCollection("alertas").find(Filters.and(
                Filters.eq("idProducto", producto), Filters.eq("idCliente", premium))).first();
        assertThat(avisoPremium).containsEntry("precioAnterior", 90.0).containsEntry("precioNuevo", 70.0);
        Alerta recuperada = alertas.findById(avisoNormal.getObjectId("_id").toHexString()).orElseThrow();
        assertThat(recuperada.getIdCambioPrecio()).isEqualTo(cambio.idCambioPrecio());
        assertThat(recuperada.getPrecioAnterior()).isEqualTo(100);
        assertThat(recuperada.getPrecioNuevo()).isEqualTo(80);
        mongo.getCollection("alertas").updateOne(Filters.eq("_id", avisoNormal.getObjectId("_id")), Updates.set("leida", true));
        var antes = documentos();
        servicio.generar(new BajadaPrecioProducto(cambio.idCambioPrecio(), cambio.fecha(), producto.toHexString(),
                "Reloj", 100, 80, 90, 70, true, false));
        assertThat(documentos()).isEqualTo(antes);
    }

    @Test
    void cpNot03_dosBajadasDistintasConservanCadaHistorico() {
        cliente(Rol.CLIENTE);
        BajadaPrecioProducto primera = cambio(100, 90);
        BajadaPrecioProducto segunda = cambio(90, 80);
        servicio.generar(primera);
        servicio.generar(segunda);
        servicio.generar(primera);
        assertThat(documentos()).hasSize(2).anySatisfy(aviso ->
                assertThat(aviso).containsEntry("precioAnterior", 100.0).containsEntry("precioNuevo", 90.0))
                .anySatisfy(aviso -> assertThat(aviso).containsEntry("precioAnterior", 90.0).containsEntry("precioNuevo", 80.0));
    }

    @Test
    void cpNot03_indiceUnicoImpideDuplicadosYPermiteAlertasAntiguasSinIdentificador() {
        ObjectId cliente = cliente(Rol.CLIENTE);
        servicio.generar(cambio(100, 80));
        Document duplicado = new Document(documentos().getFirst());
        duplicado.remove("_id");
        MongoWriteException error = assertThrows(MongoWriteException.class,
                () -> mongo.getCollection("alertas").insertOne(duplicado));
        assertThat(error.getCode()).isEqualTo(11000);
        for (TipoAlerta tipo : TipoAlerta.values()) {
            alertas.save(new Alerta(cliente.toHexString(), producto.toHexString(), tipo, "Aviso antiguo", Instant.now()));
            alertas.save(new Alerta(cliente.toHexString(), producto.toHexString(), tipo, "Otro aviso antiguo", Instant.now()));
        }
        assertThat(documentos()).hasSize(7);
    }

    @Test
    void cpNot03_elMismoEventoConcurrenteNoDuplicaAlertas() throws Exception {
        cliente(Rol.CLIENTE);
        cliente(Rol.PREMIUM);
        BajadaPrecioProducto cambio = cambio(100, 80);
        CountDownLatch inicio = new CountDownLatch(1);
        try (var ejecutor = Executors.newFixedThreadPool(4)) {
            var tareas = new ArrayList<java.util.concurrent.Future<?>>();
            for (int i = 0; i < 4; i++) tareas.add(ejecutor.submit(() -> {
                try {
                    inicio.await();
                    servicio.generar(cambio);
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(error);
                }
            }));
            inicio.countDown();
            for (var tarea : tareas) tarea.get(30, TimeUnit.SECONDS);
        }
        assertThat(documentos()).hasSize(2);
    }

    @Test
    void cpNot03_modificarElProductoConectaLaDeteccionConLaGeneracion() {
        ObjectId normal = cliente(Rol.CLIENTE);
        ObjectId vendedor = crearProducto();
        productos.modificarProducto(vendedor.toHexString(), producto.toHexString(),
                new ProductoAltaDTO("Reloj", "Reloj de prueba.", 80.0, List.of(categoria.toHexString()),
                        4, null, true, null, null, false), null);
        assertThat(documentos()).hasSize(1);
        assertThat(documentos().getFirst()).containsEntry("idCliente", normal)
                .containsEntry("precioAnterior", 100.0).containsEntry("precioNuevo", 80.0);
        productos.modificarProducto(vendedor.toHexString(), producto.toHexString(),
                new ProductoAltaDTO("Reloj", "Otra descripcion.", 80.0, List.of(categoria.toHexString()),
                        4, null, true, null, null, false), null);
        assertThat(documentos()).hasSize(1);
    }

    @Test
    void cpNot03_dosGuardadosDelMismoPrecioAnteriorSoloConfirmanUnCambio() throws Exception {
        cliente(Rol.CLIENTE);
        crearProducto();
        Producto primera = mongo.findById(producto, Producto.class);
        Producto segunda = mongo.findById(producto, Producto.class);
        CountDownLatch inicio = new CountDownLatch(1);
        try (var ejecutor = Executors.newFixedThreadPool(2)) {
            var resultados = new ArrayList<java.util.concurrent.Future<Boolean>>();
            for (Producto editable : List.of(primera, segunda)) {
                var precioOriginal = editable.getPrecio();
                editable.modificarDatos("Reloj", "Reloj de prueba.", List.of(categoria.toHexString()), null, 80.0, null);
                resultados.add(ejecutor.submit(() -> {
                    inicio.await();
                    try {
                        persistencia.guardar(editable, precioOriginal, 4);
                        eventos.publishEvent(cambio(100, 80));
                        return true;
                    } catch (ConflictoNegocioException error) {
                        assertThat(error.getCodigo()).isEqualTo("PRODUCTO_MODIFICADO");
                        return false;
                    }
                }));
            }
            inicio.countDown();
            var confirmados = List.of(resultados.getFirst().get(30, TimeUnit.SECONDS),
                    resultados.getLast().get(30, TimeUnit.SECONDS));
            assertThat(confirmados).containsExactlyInAnyOrder(true, false);
        }
        assertThat(documentos()).hasSize(1);
        assertThat(mongo.findById(producto, Producto.class).getPrecio().precioFinal(false)).isEqualTo(80);
    }

    @Test
    void cpNot03_reintentoTrasFalloParcialCompletaElLoteSinDuplicarLoYaGuardado() {
        ObjectId normal = cliente(Rol.CLIENTE);
        ObjectId premium = cliente(Rol.PREMIUM);
        BajadaPrecioProducto cambio = cambio(100, 80);
        Document original = mongo.getDb().listCollections().filter(new Document("name", "alertas")).first()
                .get("options", Document.class).get("validator", Document.class);
        mongo.getDb().runCommand(new Document("collMod", "alertas").append("validator",
                new Document("$and", List.of(original, new Document("idCliente", new Document("$ne", premium))))));
        try {
            assertThrows(BulkOperationException.class, () -> servicio.generar(cambio));
            assertThat(documentos()).hasSize(1);
            assertThat(documentos().getFirst()).containsEntry("idCliente", normal);
        } finally {
            mongo.getDb().runCommand(new Document("collMod", "alertas").append("validator", original));
        }
        servicio.generar(cambio);
        assertThat(documentos()).hasSize(2);
    }
}
