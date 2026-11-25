package com.esibuy.esibuy_backend.integracion;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.mock.web.MockHttpServletRequest;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.seguridad.EstablecedorSesion;
import com.esibuy.esibuy_backend.servicio.ResultadoAutenticacion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;

import com.esibuy.esibuy_backend.util.ConstructorSolicitudCliente;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class EstadisticasVendedorApiIntegracionMongoTest {

    private static final String RUTA = "/api/vendedor/estadisticas/productos-vendidos";
    private static final String CONTRASENA = ConstructorSolicitudCliente.CONTRASENA_VALIDA;

    @Container
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:7.0");

    @DynamicPropertySource
    static void configurarMongo(DynamicPropertyRegistry registro) {
        registro.add("spring.mongodb.uri", () -> MONGO.getReplicaSetUrl("estadisticas_api_prueba"));
        registro.add("esibuy.seguridad.pepper", () -> "pepper-de-integracion");
    }

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private MongoTemplate mongo;
    @Autowired
    private PasswordEncoder codificador;
    @Autowired
    private EstablecedorSesion establecedorSesion;

    @Test
    void devuelveSoloLosProductosDeCadaSesionAunqueSeEnvieElIdAjeno() throws Exception {
        String correoA = "ventas-a@ejemplo.es";
        String correoB = "ventas-b@ejemplo.es";
        ObjectId vendedorA = guardarVendedor(correoA);
        ObjectId vendedorB = guardarVendedor(correoB);
        ObjectId a1 = guardarProducto(vendedorA, "Producto A1");
        ObjectId a2 = guardarProducto(vendedorA, "Producto A2");
        ObjectId b1 = guardarProducto(vendedorB, "Producto B1");
        ObjectId b2 = guardarProducto(vendedorB, "Producto B2");

        guardarPedido(vendedorA, "PAGADO", linea(a1, 12), linea(a2, 3), linea(b1, 99));
        guardarPedido(vendedorB, "FINALIZADO", linea(b1, 8));
        guardarPedido(vendedorB, "CANCELADO", linea(b2, 40));

        MockHttpSession sesionA = iniciarSesion(vendedorA, correoA);
        MockHttpSession sesionB = iniciarSesion(vendedorB, correoB);

        comprobarRespuesta(sesionA, vendedorB, a1, "Producto A1", 12, a2, "Producto A2", 3);
        comprobarRespuesta(sesionB, vendedorA, b1, "Producto B1", 8, b2, "Producto B2", 0);
    }

    private void comprobarRespuesta(MockHttpSession sesion, ObjectId ajeno,
            ObjectId primero, String nombrePrimero, int unidadesPrimero,
            ObjectId segundo, String nombreSegundo, int unidadesSegundo) throws Exception {
        String filaPrimero = fila(primero, nombrePrimero, unidadesPrimero);
        String filaSegundo = fila(segundo, nombreSegundo, unidadesSegundo);
        String mayores = unidadesSegundo > 0 ? filaPrimero + "," + filaSegundo : filaPrimero;
        String esperado = """
                {"masVendidos":[%s],"menosVendidos":[%s,%s]}
                """.formatted(mayores, filaSegundo, filaPrimero);

        mockMvc.perform(get(RUTA).session(sesion)).andExpect(status().isOk())
                .andExpect(content().json(esperado, JsonCompareMode.STRICT));
        mockMvc.perform(get(RUTA).session(sesion).param("vendedorId", ajeno.toHexString()))
                .andExpect(status().isOk()).andExpect(content().json(esperado, JsonCompareMode.STRICT));
    }

    private String fila(ObjectId id, String nombre, int unidades) {
        return """
                {"idProducto":"%s","nombre":"%s","unidadesVendidas":%d}
                """.formatted(id.toHexString(), nombre, unidades);
    }

    // HU-14: un vendedor ya no entra solo con la contrasena (exige 2FA), asi que la sesion se crea con el mismo
    // establecedor que usa el login; lo que se prueba aqui son las estadisticas, no el acceso.
    private MockHttpSession iniciarSesion(ObjectId id, String correo) {
        MockHttpServletRequest peticion = new MockHttpServletRequest();
        establecedorSesion.establecer(peticion,
                new ResultadoAutenticacion(id.toHexString(), correo, "Tienda de prueba", Rol.VENDEDOR));
        return (MockHttpSession) peticion.getSession(false);
    }

    private ObjectId guardarVendedor(String correo) {
        ObjectId id = new ObjectId();
        mongo.getCollection("usuarios").insertOne(new Document("_id", id).append("email", correo)
                .append("password", codificador.encode(CONTRASENA))
                .append("estado", "ACTIVO").append("rol", List.of("VENDEDOR"))
                .append("perfil", new Document("nombre", "Tienda de prueba")));
        return id;
    }

    private ObjectId guardarProducto(ObjectId vendedor, String nombre) {
        ObjectId id = new ObjectId();
        mongo.getCollection("productos").insertOne(new Document("_id", id)
                .append("idVendedor", vendedor).append("nombre", nombre));
        return id;
    }

    private void guardarPedido(ObjectId vendedor, String estado, Document... lineas) {
        mongo.getCollection("pedidos").insertOne(new Document("idVendedor", vendedor)
                .append("estado", estado).append("lineas", List.of(lineas)));
    }

    private Document linea(ObjectId producto, int unidades) {
        return new Document("idProducto", producto).append("cantidad", unidades);
    }
}
