package com.esibuy.esibuy_backend.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.seguridad.EstablecedorSesion;
import com.esibuy.esibuy_backend.servicio.ResultadoAutenticacion;
import com.mongodb.client.model.Filters;

/**
 * HU-15 T15.4 y T15.5 (CP-DIR-33 a CP-DIR-36 y CP-DIR-41 a CP-DIR-45). /api/cliente/direcciones de punta a punta con MongoDB real: una direccion
 * valida se guarda recortada, una invalida devuelve 400 con los errores por campo y no toca la base, y editar una
 * direccion existente aplica las mismas reglas sin perder la direccion anterior.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class DireccionesApiIntegracionMongoTest extends IntegracionLoginBase {

    private static final String RUTA = "/api/cliente/direcciones";
    private final List<ObjectId> cuentas = new ArrayList<>();

    @Autowired private MockMvc mvc;
    @Autowired private MongoTemplate mongo;
    @Autowired private EstablecedorSesion establecedor;

    private record Cuenta(ObjectId id, MockHttpSession sesion) { }

    private Cuenta cuenta(Rol rol) {
        ObjectId id = new ObjectId();
        String email = "cp-dir-" + UUID.randomUUID() + "@ejemplo.es";
        cuentas.add(id);
        mongo.getCollection("usuarios").insertOne(new Document("_id", id).append("email", email)
                .append("password", "hash-de-prueba").append("rol", List.of(rol.name())).append("estado", "ACTIVO")
                .append("perfil", new Document("nombre", "Ana").append("apellidos", "Garcia")));
        MockHttpServletRequest peticion = new MockHttpServletRequest();
        establecedor.establecer(peticion, new ResultadoAutenticacion(id.toHexString(), email, "Ana", rol, null));
        return new Cuenta(id, (MockHttpSession) peticion.getSession(false));
    }

    private static String cuerpo(String destinatario, String calle, String numero, String pisoPuerta, String cp,
                                 String ciudad, String provincia) {
        return new Document("destinatario", destinatario).append("calle", calle).append("numero", numero)
                .append("pisoPuerta", pisoPuerta).append("codigoPostal", cp).append("ciudad", ciudad)
                .append("provincia", provincia).append("predeterminada", false).toJson();
    }

    private static String valido() {
        return cuerpo("  Ana López ", " Calle 2 de Mayo ", " 5 ", "2ºB", "13001", " Ciudad Real ", "Ciudad Real");
    }

    private long contar(Cuenta cuenta) {
        return mongo.getCollection("direcciones").countDocuments(Filters.eq("idUsuario", cuenta.id()));
    }

    @AfterEach
    void limpiar() {
        mongo.getCollection("direcciones").deleteMany(Filters.in("idUsuario", cuentas));
        mongo.getCollection("usuarios").deleteMany(Filters.in("_id", cuentas));
        SecurityContextHolder.clearContext();
    }

    @Test
    void CP_DIR_33_direccionValida_seGuardaRecortadaYDevuelve201() throws Exception {
        Cuenta cliente = cuenta(Rol.CLIENTE);

        mvc.perform(post(RUTA).session(cliente.sesion()).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(valido()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.calle").value("Calle 2 de Mayo"))
                .andExpect(jsonPath("$.numero").value("5"));

        Document guardada = mongo.getCollection("direcciones").find(Filters.eq("idUsuario", cliente.id())).first();
        assertThat(guardada).isNotNull();
        assertThat(guardada.getString("destinatario")).isEqualTo("Ana López");
        assertThat(guardada.getString("calle")).isEqualTo("Calle 2 de Mayo");
        assertThat(guardada.getString("numero")).isEqualTo("5");
        assertThat(guardada.getString("ciudad")).isEqualTo("Ciudad Real");
    }

    @Test
    void CP_DIR_34_direccionInvalida_devuelve400PorCampoYNoGuardaNada() throws Exception {
        Cuenta cliente = cuenta(Rol.PREMIUM);

        mvc.perform(post(RUTA).session(cliente.sesion()).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo("Ana", "223", "mm", "<b>", "13001", "232333", "Madrid")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.calle[0]").value("SIN_LETRAS"))
                .andExpect(jsonPath("$.errores.numero[0]").value("SOLO_NUMEROS"))
                .andExpect(jsonPath("$.errores.pisoPuerta[0]").value("FORMATO_INVALIDO"))
                .andExpect(jsonPath("$.errores.ciudad[0]").value("SIN_LETRAS"))
                .andExpect(jsonPath("$.errores.destinatario").doesNotExist())
                .andExpect(content().string(Matchers.not(Matchers.containsString("232333"))));

        assertThat(contar(cliente)).isZero();
    }

    @Test
    void CP_DIR_35_editarUnaDireccionExistente_validaYConservaLaAnteriorSiFalla() throws Exception {
        Cuenta cliente = cuenta(Rol.CLIENTE);
        String creada = mvc.perform(post(RUTA).session(cliente.sesion()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(valido()))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String id = Document.parse(creada).getString("id");

        mvc.perform(put(RUTA + "/" + id).session(cliente.sesion()).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo("Ana", "Calle Mayor", "12B", null, "13001", "Madrid", "Madrid")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.numero[0]").value("SOLO_NUMEROS"));
        Document intacta = mongo.getCollection("direcciones").find(Filters.eq("_id", new ObjectId(id))).first();
        assertThat(intacta.getString("calle")).isEqualTo("Calle 2 de Mayo");
        assertThat(intacta.getString("numero")).isEqualTo("5");

        mvc.perform(put(RUTA + "/" + id).session(cliente.sesion()).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo("Ana", "Calle Mayor", "12", null, "28001", "Madrid", "Madrid")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.numero").value("12"));
        Document editada = mongo.getCollection("direcciones").find(Filters.eq("_id", new ObjectId(id))).first();
        assertThat(editada.getString("calle")).isEqualTo("Calle Mayor");
        assertThat(editada.getString("numero")).isEqualTo("12");
        assertThat(editada.getString("codigoPostal")).isEqualTo("28001");
    }

    @Test
    void CP_DIR_36_camposAusentesONulos_sonObligatoriosYNoProvocanUn500() throws Exception {
        Cuenta cliente = cuenta(Rol.CLIENTE);

        mvc.perform(post(RUTA).session(cliente.sesion()).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"predeterminada\":false}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.destinatario[0]").value("OBLIGATORIO"))
                .andExpect(jsonPath("$.errores.calle[0]").value("OBLIGATORIO"))
                .andExpect(jsonPath("$.errores.numero[0]").value("OBLIGATORIO"))
                .andExpect(jsonPath("$.errores.codigoPostal[0]").value("OBLIGATORIO"))
                .andExpect(jsonPath("$.errores.ciudad[0]").value("OBLIGATORIO"))
                .andExpect(jsonPath("$.errores.provincia[0]").value("OBLIGATORIO"));
        assertThat(contar(cliente)).isZero();
    }

    // ---------- HU-15 T15.5: seguridad en el servidor (CP-DIR-41 a CP-DIR-45) ----------

    @Test
    void CP_DIR_41_editarUnaDireccionAjena_devuelve404YNoLaModifica() throws Exception {
        Cuenta duena = cuenta(Rol.CLIENTE);
        Cuenta intrusa = cuenta(Rol.CLIENTE);
        String creada = mvc.perform(post(RUTA).session(duena.sesion()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(valido()))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String id = Document.parse(creada).getString("id");

        mvc.perform(put(RUTA + "/" + id).session(intrusa.sesion()).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo("Eva", "Calle Falsa", "1", null, "13001", "Madrid", "Madrid")))
                .andExpect(status().isNotFound());
        assertThat(mongo.getCollection("direcciones").find(Filters.eq("_id", new ObjectId(id))).first()
                .getString("calle")).isEqualTo("Calle 2 de Mayo");
    }

    @Test
    void CP_DIR_42_sinTokenCsrf_laPeticionSeRechazaYNoSeGuardaNada() throws Exception {
        Cuenta cliente = cuenta(Rol.CLIENTE);

        mvc.perform(post(RUTA).session(cliente.sesion()).contentType(MediaType.APPLICATION_JSON).content(valido()))
                .andExpect(status().isForbidden());
        assertThat(contar(cliente)).isZero();
    }

    @Test
    void CP_DIR_43_soloClientesYPremiumPuedenGuardarDirecciones_yHaceFaltaSesion() throws Exception {
        for (Rol rol : List.of(Rol.VENDEDOR, Rol.ADMIN)) {
            mvc.perform(post(RUTA).session(cuenta(rol).sesion()).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                            .content(valido()))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(post(RUTA).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(valido()))
                .andExpect(status().isUnauthorized());
        assertThat(mongo.getCollection("direcciones").countDocuments(Filters.in("idUsuario", cuentas))).isZero();
    }

    @Test
    void CP_DIR_44_elUsuarioSaleSiempreDeLaSesion_yUnaPropiedadExtraSeRechaza() throws Exception {
        Cuenta cliente = cuenta(Rol.CLIENTE);
        Cuenta otra = cuenta(Rol.CLIENTE);
        String conOtroUsuario = Document.parse(valido()).append("idUsuario", otra.id().toHexString()).toJson();

        mvc.perform(post(RUTA).session(cliente.sesion()).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(conOtroUsuario))
                .andExpect(status().isBadRequest());
        assertThat(contar(cliente)).isZero();
        assertThat(contar(otra)).isZero();

        mvc.perform(post(RUTA).session(cliente.sesion()).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(valido()))
                .andExpect(status().isCreated());
        assertThat(contar(cliente)).isEqualTo(1);
        assertThat(contar(otra)).isZero();
    }

    @Test
    void CP_DIR_45_operadoresNoSqlYTiposInesperadosEnLosCampos_seRechazanSinGuardar() throws Exception {
        Cuenta cliente = cuenta(Rol.CLIENTE);
        String[] cuerpos = {
            "{\"destinatario\":\"Ana\",\"calle\":{\"$ne\":\"\"},\"numero\":\"5\",\"codigoPostal\":\"13001\","
                    + "\"ciudad\":\"Madrid\",\"provincia\":\"Madrid\",\"predeterminada\":false}",
            cuerpo("Ana", "{\"$gt\":\"\"}", "5", null, "13001", "Madrid", "Madrid"),
            cuerpo("Ana", "Calle Mayor", "5", null, "13001", "Madrid\u0000", "Madrid"),
        };
        for (String cuerpo : cuerpos) {
            mvc.perform(post(RUTA).session(cliente.sesion()).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                            .content(cuerpo))
                    .andExpect(status().isBadRequest());
        }
        assertThat(contar(cliente)).isZero();
    }
}
