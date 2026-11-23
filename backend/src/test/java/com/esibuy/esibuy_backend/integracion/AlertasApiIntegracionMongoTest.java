package com.esibuy.esibuy_backend.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Testcontainers;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.seguridad.EstablecedorSesion;
import com.esibuy.esibuy_backend.servicio.ResultadoAutenticacion;
import com.mongodb.client.model.Filters;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class AlertasApiIntegracionMongoTest extends IntegracionLoginBase {
    private static final String RUTA = "/api/cliente/alertas";
    private final List<ObjectId> cuentas = new ArrayList<>();
    @Autowired private MockMvc mvc;
    @Autowired private MongoTemplate mongo;
    @Autowired private EstablecedorSesion establecedor;

    private record Cuenta(ObjectId id, MockHttpSession sesion) { }

    private Cuenta cuenta(Rol rol) {
        ObjectId id = new ObjectId();
        String email = "cp-not02-" + UUID.randomUUID() + "@ejemplo.es";
        cuentas.add(id);
        mongo.getCollection("usuarios").insertOne(new Document("_id", id).append("email", email)
                .append("password", "hash-de-prueba").append("rol", List.of(rol.name())).append("estado", "ACTIVO")
                .append("perfil", new Document("nombre", "Ana").append("apellidos", "Garcia")));
        MockHttpServletRequest peticion = new MockHttpServletRequest();
        establecedor.establecer(peticion, new ResultadoAutenticacion(id.toHexString(), email, "Ana", rol, null));
        return new Cuenta(id, (MockHttpSession) peticion.getSession(false));
    }

    private Document alerta(Cuenta cuenta, ObjectId id, long fecha, boolean leida) {
        return new Document("_id", id).append("idCliente", cuenta.id()).append("idProducto", new ObjectId())
                .append("tipo", "NUEVO_PRODUCTO").append("mensaje", "Nuevo producto")
                .append("fecha", new Date(fecha)).append("leida", leida);
    }

    @AfterEach
    void limpiar() {
        mongo.getCollection("alertas").deleteMany(Filters.in("idCliente", cuentas));
        mongo.getCollection("usuarios").deleteMany(Filters.in("_id", cuentas));
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = {"CLIENTE", "PREMIUM"})
    void cpNot02_listaSoloLasPropiasOrdenadasYCuentaNoLeidas_sinModificarDatos(Rol rol) throws Exception {
        Cuenta propia = cuenta(rol);
        Cuenta ajena = cuenta(Rol.CLIENTE);
        ObjectId antigua = new ObjectId("64b700000000000000000001");
        ObjectId empate = new ObjectId("64b700000000000000000002");
        ObjectId nueva = new ObjectId("64b700000000000000000003");
        List<Document> documentos = List.of(alerta(propia, antigua, 1000, true), alerta(propia, empate, 1000, false),
                alerta(propia, nueva, 2000, false), alerta(ajena, new ObjectId(), 3000, false));
        mongo.getCollection("alertas").insertMany(documentos);
        List<Document> antes = mongo.getCollection("alertas").find(Filters.in("idCliente", cuentas))
                .sort(new Document("_id", 1)).into(new ArrayList<>());

        mvc.perform(get(RUTA).session(propia.sesion()).param("idCliente", ajena.id().toHexString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.alertas.length()").value(3))
                .andExpect(jsonPath("$.noLeidas").value(2))
                .andExpect(jsonPath("$.alertas[0].id").value(nueva.toHexString()))
                .andExpect(jsonPath("$.alertas[1].id").value(empate.toHexString()))
                .andExpect(jsonPath("$.alertas[2].id").value(antigua.toHexString()))
                .andExpect(jsonPath("$.alertas[0].idProducto").value(documentos.get(2).getObjectId("idProducto").toHexString()))
                .andExpect(jsonPath("$.alertas[0].tipo").value("NUEVO_PRODUCTO"))
                .andExpect(jsonPath("$.alertas[0].mensaje").value("Nuevo producto"))
                .andExpect(jsonPath("$.alertas[0].fecha").value("1970-01-01T00:00:02Z"))
                .andExpect(jsonPath("$.alertas[0].leida").value(false))
                .andExpect(jsonPath("$.alertas[2].leida").value(true))
                .andExpect(jsonPath("$.alertas[0].idCliente").doesNotExist())
                .andExpect(jsonPath("$.alertas[0]._class").doesNotExist());

        assertThat(mongo.getCollection("alertas").find(Filters.in("idCliente", cuentas))
                .sort(new Document("_id", 1)).into(new ArrayList<>())).isEqualTo(antes);
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = {"CLIENTE", "PREMIUM"})
    void cpNot02_sinAlertasDevuelveListaVaciaYContadorCero(Rol rol) throws Exception {
        Cuenta propia = cuenta(rol);
        Cuenta ajena = cuenta(Rol.CLIENTE);
        mongo.getCollection("alertas").insertOne(alerta(ajena, new ObjectId(), 1000, false));
        mvc.perform(get(RUTA).session(propia.sesion())).andExpect(status().isOk())
                .andExpect(jsonPath("$.alertas").isEmpty()).andExpect(jsonPath("$.noLeidas").value(0));
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = {"VENDEDOR", "ADMIN"})
    void cpNot02_otrosRolesReciben403(Rol rol) throws Exception {
        mvc.perform(get(RUTA).session(cuenta(rol).sesion())).andExpect(status().isForbidden());
    }

    @Test
    void cpNot02_sinSesionRecibe401() throws Exception {
        mvc.perform(get(RUTA)).andExpect(status().isUnauthorized());
    }
}
