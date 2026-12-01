package com.esibuy.esibuy_backend.integracion;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.esibuy.esibuy_backend.modelo.EstadoUsuario;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.repositorio.RepositorioUsuario;
import com.esibuy.esibuy_backend.servicio.BajadaPrecioProducto;
import com.esibuy.esibuy_backend.servicio.ServicioDestinatariosBajadaPrecio;
import com.esibuy.esibuy_backend.servicio.ServicioDestinatariosBajadaPrecio.Destinatario;
import com.mongodb.client.model.Filters;

@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class DestinatariosBajadaPrecioMongoTest extends IntegracionLoginBase {
    private final ObjectId producto = new ObjectId();
    private final List<ObjectId> cuentas = new ArrayList<>();
    @Autowired private MongoTemplate mongo;
    @Autowired private ServicioDestinatariosBajadaPrecio servicio;
    @Autowired private RepositorioUsuario usuarios;

    private ObjectId cuenta(Rol rol, EstadoUsuario estado) {
        ObjectId id = new ObjectId();
        cuentas.add(id);
        mongo.getCollection("usuarios").insertOne(new Document("_id", id)
                .append("email", "cp-hu6-not02-" + UUID.randomUUID() + "@ejemplo.es")
                .append("password", "hash-de-prueba").append("rol", List.of(rol.name()))
                .append("estado", estado.name())
                .append("perfil", new Document("nombre", "Ana").append("apellidos", "Garcia")));
        return id;
    }

    private void lista(ObjectId cliente, boolean porDefecto, ObjectId idProducto) {
        mongo.getCollection("listas").insertOne(new Document("idUsuario", cliente)
                .append("nombre", porDefecto ? "Favoritos" : "Regalos").append("porDefecto", porDefecto)
                .append("idProductos", List.of(idProducto)));
    }

    private void antiguo(ObjectId cliente) {
        mongo.getCollection("favoritos").insertOne(new Document("idCliente", cliente)
                .append("idProducto", producto).append("anadidoEn", new Date(0)));
    }

    private BajadaPrecioProducto cambio(boolean exclusivo) {
        return new BajadaPrecioProducto(producto.toHexString(), "Reloj", 100, 80, 90, 70, true, exclusivo);
    }

    @AfterEach
    void limpiar() {
        mongo.getCollection("listas").deleteMany(Filters.in("idUsuario", cuentas));
        mongo.getCollection("favoritos").deleteMany(Filters.in("idCliente", cuentas));
        mongo.getCollection("usuarios").deleteMany(Filters.in("_id", cuentas));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void cpNot02_filtraFavoritosRolesEstadosYAccesoPremiumEnMongo(boolean exclusivo) {
        ObjectId cliente = cuenta(Rol.CLIENTE, EstadoUsuario.ACTIVO);
        ObjectId premium = cuenta(Rol.PREMIUM, EstadoUsuario.ACTIVO);
        lista(cliente, true, producto);
        lista(premium, true, producto);
        cuenta(Rol.CLIENTE, EstadoUsuario.ACTIVO);
        lista(cuenta(Rol.CLIENTE, EstadoUsuario.ACTIVO), false, producto);
        lista(cuenta(Rol.CLIENTE, EstadoUsuario.ACTIVO), true, new ObjectId());
        lista(cuenta(Rol.ADMIN, EstadoUsuario.ACTIVO), true, producto);
        lista(cuenta(Rol.VENDEDOR, EstadoUsuario.ACTIVO), true, producto);
        for (EstadoUsuario estado : EstadoUsuario.values()) {
            if (estado != EstadoUsuario.ACTIVO) lista(cuenta(Rol.CLIENTE, estado), true, producto);
        }

        var resultado = servicio.obtener(cambio(exclusivo));
        if (exclusivo) {
            assertThat(resultado).containsExactly(new Destinatario(premium.toHexString(), 90, 70));
        } else {
            assertThat(resultado).containsExactlyInAnyOrder(
                    new Destinatario(cliente.toHexString(), 100, 80), new Destinatario(premium.toHexString(), 90, 70));
        }
    }

    @Test
    void cpNot02_deduplicaFavoritosAntiguosYActualesSinMigrarlosNiCrearAlertas() {
        ObjectId cliente = cuenta(Rol.CLIENTE, EstadoUsuario.ACTIVO);
        ObjectId antiguo = cuenta(Rol.PREMIUM, EstadoUsuario.ACTIVO);
        lista(cliente, true, producto);
        antiguo(cliente);
        antiguo(cliente);
        antiguo(antiguo);
        var documentosAntes = mongo.getCollection("favoritos").find(Filters.in("idCliente", cuentas))
                .sort(new Document("_id", 1)).into(new ArrayList<>());
        var esperado = List.of(new Destinatario(cliente.toHexString(), 100, 80),
                new Destinatario(antiguo.toHexString(), 90, 70));

        assertThat(servicio.obtener(cambio(false))).containsExactlyInAnyOrderElementsOf(esperado);
        assertThat(servicio.obtener(cambio(false))).containsExactlyInAnyOrderElementsOf(esperado);
        assertThat(mongo.getCollection("favoritos").find(Filters.in("idCliente", cuentas))
                .sort(new Document("_id", 1)).into(new ArrayList<>())).isEqualTo(documentosAntes);
        assertThat(mongo.getCollection("alertas").countDocuments(Filters.eq("idProducto", producto))).isZero();
    }

    @Test
    void cpNot02_consultaUsuariosSinCargarCorreoContrasenaNiPerfil() {
        ObjectId cliente = cuenta(Rol.CLIENTE, EstadoUsuario.ACTIVO);
        ObjectId vendedor = cuenta(Rol.VENDEDOR, EstadoUsuario.ACTIVO);
        ObjectId bloqueado = cuenta(Rol.PREMIUM, EstadoUsuario.BLOQUEADO);
        var resultado = usuarios.buscarClientesActivosPorIds(List.of(cliente, vendedor, bloqueado));
        assertThat(resultado).hasSize(1);
        assertThat(resultado.getFirst().getId()).isEqualTo(cliente.toHexString());
        assertThat(resultado.getFirst().getRoles()).containsExactly(Rol.CLIENTE);
        assertThat(resultado.getFirst().getEstado()).isEqualTo(EstadoUsuario.ACTIVO);
        assertThat(resultado.getFirst().getEmail()).isNull();
        assertThat(resultado.getFirst().getPasswordHash()).isNull();
        assertThat(resultado.getFirst().getPerfil()).isNull();
    }
}
