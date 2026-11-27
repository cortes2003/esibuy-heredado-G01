package com.esibuy.esibuy_backend.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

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
import com.esibuy.esibuy_backend.modelo.TipoAlerta;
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

    @ParameterizedTest
    @EnumSource(TipoAlerta.class)
    void cpNot05_conservaElTipoYElMensajeParaSuVisualizacion(TipoAlerta tipo) throws Exception {
        Cuenta propia = cuenta(Rol.CLIENTE);
        String mensaje = "Oferta: café, móvil y envío 📦 <producto> & accesorios";
        Document aviso = alerta(propia, new ObjectId(), 2000, false)
                .append("tipo", tipo.name()).append("mensaje", mensaje);
        mongo.getCollection("alertas").insertOne(aviso);

        mvc.perform(get(RUTA).session(propia.sesion())).andExpect(status().isOk())
                .andExpect(jsonPath("$.alertas.length()").value(1))
                .andExpect(jsonPath("$.alertas[0].tipo").value(tipo.name()))
                .andExpect(jsonPath("$.alertas[0].mensaje").value(mensaje))
                .andExpect(jsonPath("$.alertas[0].idProducto").value(aviso.getObjectId("idProducto").toHexString()))
                .andExpect(jsonPath("$.alertas[0].fecha").value("1970-01-01T00:00:02Z"))
                .andExpect(jsonPath("$.noLeidas").value(1));
    }

    @Test
    void cpNot05_todasLeidasSeConservanEnLaListaConContadorCero() throws Exception {
        Cuenta propia = cuenta(Rol.CLIENTE);
        mongo.getCollection("alertas").insertMany(List.of(
                alerta(propia, new ObjectId(), 1000, true),
                alerta(propia, new ObjectId(), 2000, true)));

        mvc.perform(get(RUTA).session(propia.sesion())).andExpect(status().isOk())
                .andExpect(jsonPath("$.alertas.length()").value(2))
                .andExpect(jsonPath("$.alertas[0].leida").value(true))
                .andExpect(jsonPath("$.alertas[1].leida").value(true))
                .andExpect(jsonPath("$.noLeidas").value(0));
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = {"CLIENTE", "PREMIUM"})
    void cpNot06_consultaIndividualSoloParaElPropietario(Rol rol) throws Exception {
        Cuenta propia = cuenta(rol);
        Cuenta ajena = cuenta(Rol.CLIENTE);
        ObjectId id = new ObjectId();
        Document aviso = alerta(propia, id, 2000, false);
        mongo.getCollection("alertas").insertOne(aviso);

        mvc.perform(get(RUTA + "/" + id).session(propia.sesion()).param("idCliente", ajena.id().toHexString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toHexString()))
                .andExpect(jsonPath("$.idProducto").value(aviso.getObjectId("idProducto").toHexString()))
                .andExpect(jsonPath("$.mensaje").value("Nuevo producto"))
                .andExpect(jsonPath("$.leida").value(false))
                .andExpect(jsonPath("$.idCliente").doesNotExist());

        var respuestaAjena = mvc.perform(get(RUTA + "/" + id).session(ajena.sesion())
                        .param("idCliente", propia.id().toHexString()))
                .andExpect(status().isNotFound()).andReturn().getResponse();
        var respuestaInexistente = mvc.perform(get(RUTA + "/" + new ObjectId()).session(ajena.sesion()))
                .andExpect(status().isNotFound()).andReturn().getResponse();
        assertThat(respuestaAjena.getContentAsString()).isEqualTo(respuestaInexistente.getContentAsString());
        assertThat(mongo.getCollection("alertas").find(Filters.eq("_id", id)).first()).isEqualTo(aviso);
    }

    @Test
    void cpNot06_identificadorInvalidoDevuelve404() throws Exception {
        mvc.perform(get(RUTA + "/invalido").session(cuenta(Rol.CLIENTE).sesion()))
                .andExpect(status().isNotFound());
    }

    @Test
    void cpNot06_consultaIndividualSinSesionRecibe401() throws Exception {
        mvc.perform(get(RUTA + "/" + new ObjectId())).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = {"VENDEDOR", "ADMIN"})
    void cpNot06_consultaIndividualOtrosRolesReciben403(Rol rol) throws Exception {
        mvc.perform(get(RUTA + "/" + new ObjectId()).session(cuenta(rol).sesion()))
                .andExpect(status().isForbidden());
    }

    @Test
    void cpNot07_respuestasPrivadasNoSeGuardanEnCache() throws Exception {
        Cuenta propia = cuenta(Rol.CLIENTE);
        ObjectId id = new ObjectId();
        mongo.getCollection("alertas").insertOne(alerta(propia, id, 2000, false));
        for (String ruta : List.of(RUTA, RUTA + "/" + id)) {
            mvc.perform(get(ruta).session(propia.sesion())).andExpect(status().isOk())
                    .andExpect(header().string("Cache-Control", containsString("no-store")))
                    .andExpect(header().string("X-Content-Type-Options", "nosniff"));
        }
    }

    @Test
    void cpNot07_errorDeAlertaAjenaNoExponeDatosYNoSeGuardaEnCache() throws Exception {
        Cuenta propia = cuenta(Rol.CLIENTE);
        Cuenta ajena = cuenta(Rol.PREMIUM);
        ObjectId id = new ObjectId();
        mongo.getCollection("alertas").insertOne(alerta(ajena, id, 2000, false)
                .append("mensaje", "Mensaje privado de otra cuenta"));
        var respuesta = mvc.perform(get(RUTA + "/" + id).session(propia.sesion()))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andReturn().getResponse().getContentAsString();
        assertThat(respuesta).doesNotContain("Mensaje privado", ajena.id().toHexString(), id.toHexString());
    }

    @Test
<<<<<<< HEAD
    void cpNot08_marcarPropiaComoLeidaPersisteEsIdempotenteYActualizaElContador() throws Exception {
        Cuenta propia = cuenta(Rol.CLIENTE);
        ObjectId id = new ObjectId();
        mongo.getCollection("alertas").insertOne(alerta(propia, id, 2000, false));

        mvc.perform(patch(RUTA + "/" + id + "/leida").session(propia.sesion()))
                .andExpect(status().isForbidden());
        assertThat(mongo.getCollection("alertas").find(Filters.eq("_id", id)).first().getBoolean("leida"))
                .isFalse();

        mvc.perform(patch(RUTA + "/" + id + "/leida").session(propia.sesion()).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alertas.length()").value(1))
                .andExpect(jsonPath("$.alertas[0].id").value(id.toHexString()))
                .andExpect(jsonPath("$.alertas[0].leida").value(true))
                .andExpect(jsonPath("$.noLeidas").value(0));

        mvc.perform(patch(RUTA + "/" + id + "/leida").session(propia.sesion()).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alertas[0].leida").value(true))
                .andExpect(jsonPath("$.noLeidas").value(0));
        assertThat(mongo.getCollection("alertas").find(Filters.eq("_id", id)).first().getBoolean("leida"))
                .isTrue();
    }

    @Test
    void cpNot09_marcarTodasSoloActualizaAlertasPropiasYLasConserva() throws Exception {
        Cuenta propia = cuenta(Rol.PREMIUM);
        Cuenta ajena = cuenta(Rol.CLIENTE);
        ObjectId propiaUna = new ObjectId();
        ObjectId propiaDos = new ObjectId();
        ObjectId propiaLeida = new ObjectId();
        ObjectId ajenaId = new ObjectId();
        mongo.getCollection("alertas").insertMany(List.of(
                alerta(propia, propiaUna, 1000, false),
                alerta(propia, propiaDos, 2000, false),
                alerta(propia, propiaLeida, 3000, true),
                alerta(ajena, ajenaId, 4000, false)));

        mvc.perform(patch(RUTA + "/leidas").session(propia.sesion()).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alertas.length()").value(3))
                .andExpect(jsonPath("$.noLeidas").value(0))
                .andExpect(jsonPath("$.alertas[0].leida").value(true))
                .andExpect(jsonPath("$.alertas[1].leida").value(true))
                .andExpect(jsonPath("$.alertas[2].leida").value(true));

        assertThat(mongo.getCollection("alertas").find(Filters.eq("_id", propiaUna)).first().getBoolean("leida"))
                .isTrue();
        assertThat(mongo.getCollection("alertas").find(Filters.eq("_id", propiaDos)).first().getBoolean("leida"))
                .isTrue();
        assertThat(mongo.getCollection("alertas").find(Filters.eq("_id", ajenaId)).first().getBoolean("leida"))
                .isFalse();
        assertThat(mongo.getCollection("alertas").countDocuments(Filters.in("_id", propiaUna, propiaDos,
                propiaLeida, ajenaId))).isEqualTo(4);
    }

    @Test
    void cpNot10_marcarAlertaAjenaInexistenteOInvalidaDevuelve404() throws Exception {
        Cuenta propia = cuenta(Rol.CLIENTE);
        Cuenta ajena = cuenta(Rol.CLIENTE);
        ObjectId ajenaId = new ObjectId();
        mongo.getCollection("alertas").insertOne(alerta(ajena, ajenaId, 2000, false));

        var ajenaRespuesta = mvc.perform(patch(RUTA + "/" + ajenaId + "/leida")
                        .session(propia.sesion()).with(csrf()))
                .andExpect(status().isNotFound()).andReturn().getResponse().getContentAsString();
        var inexistenteRespuesta = mvc.perform(patch(RUTA + "/" + new ObjectId() + "/leida")
                        .session(propia.sesion()).with(csrf()))
                .andExpect(status().isNotFound()).andReturn().getResponse().getContentAsString();
        mvc.perform(patch(RUTA + "/invalido/leida").session(propia.sesion()).with(csrf()))
                .andExpect(status().isNotFound());

        assertThat(ajenaRespuesta).isEqualTo(inexistenteRespuesta);
        assertThat(mongo.getCollection("alertas").find(Filters.eq("_id", ajenaId)).first().getBoolean("leida"))
                .isFalse();
=======
    void cpAle13_eliminarUnaAlertaPropiaDevuelve204() throws Exception {
        Cuenta cliente = cuenta(Rol.CLIENTE);
        ObjectId id = new ObjectId();

        mongo.getCollection("alertas")
                .insertOne(alerta(cliente, id, 1000, false));

        mvc.perform(delete(RUTA + "/" + id)
                        .session(cliente.sesion())
                        .with(csrf()))
                .andExpect(status().isNoContent());

        assertThat(mongo.getCollection("alertas")
                .find(Filters.eq("_id", id)).first())
                .isNull();
    }

    @Test
    void cpAle14_noPermiteEliminarAlertaAjena() throws Exception {
        Cuenta clienteA = cuenta(Rol.CLIENTE);
        Cuenta clienteB = cuenta(Rol.CLIENTE);

        ObjectId id = new ObjectId();
        Document aviso = alerta(clienteA, id, 1000, false);

        mongo.getCollection("alertas").insertOne(aviso);

        mvc.perform(delete(RUTA + "/" + id)
                        .session(clienteB.sesion())
                        .with(csrf()))
                .andExpect(status().isNotFound());

        assertThat(mongo.getCollection("alertas")
                .find(Filters.eq("_id", id)).first())
                .isEqualTo(aviso);
    }

    @Test
    void cpAle13_eliminarLeidasConservaLasNoLeidasYLasAjenas()
            throws Exception {
        Cuenta clienteA = cuenta(Rol.CLIENTE);
        Cuenta clienteB = cuenta(Rol.CLIENTE);

        ObjectId leidaA = new ObjectId();
        ObjectId nuevaA = new ObjectId();
        ObjectId leidaB = new ObjectId();

        mongo.getCollection("alertas").insertMany(List.of(
                alerta(clienteA, leidaA, 1000, true),
                alerta(clienteA, nuevaA, 2000, false),
                alerta(clienteB, leidaB, 3000, true)
        ));

        mvc.perform(delete(RUTA + "/leidas")
                        .session(clienteA.sesion())
                        .with(csrf()))
                .andExpect(status().isNoContent());

        assertThat(mongo.getCollection("alertas")
                .find(Filters.eq("_id", leidaA)).first())
                .isNull();

        assertThat(mongo.getCollection("alertas")
                .find(Filters.eq("_id", nuevaA)).first())
                .isNotNull();

        assertThat(mongo.getCollection("alertas")
                .find(Filters.eq("_id", leidaB)).first())
                .isNotNull();
    }

    @Test
    void cpAle17_deleteSinCsrfDevuelve403YNoBorra()
            throws Exception {
        Cuenta cliente = cuenta(Rol.CLIENTE);
        ObjectId id = new ObjectId();
        Document aviso = alerta(cliente, id, 1000, false);

        mongo.getCollection("alertas").insertOne(aviso);

        mvc.perform(delete(RUTA + "/" + id)
                        .session(cliente.sesion()))
                .andExpect(status().isForbidden());

        assertThat(mongo.getCollection("alertas")
                .find(Filters.eq("_id", id)).first())
                .isEqualTo(aviso);

        mvc.perform(delete(RUTA + "/leidas")
                        .session(cliente.sesion()))
                .andExpect(status().isForbidden());

        assertThat(mongo.getCollection("alertas")
                .find(Filters.eq("_id", id)).first())
                .isEqualTo(aviso);
>>>>>>> 3dc97549b7a1b66402d751990cdefad6bc2d4cd0
    }
}
