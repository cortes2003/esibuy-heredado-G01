package com.esibuy.esibuy_backend.integracion;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Base64;
import java.util.List;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.mongodb.MongoDBContainer;

import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.seguridad.EstablecedorSesion;
import com.esibuy.esibuy_backend.servicio.ResultadoAutenticacion;
import com.esibuy.esibuy_backend.util.ConstructorSolicitudCliente;

@SpringBootTest
@AutoConfigureMockMvc
@EnabledIf("mongoDisponible")
class EstadisticasVendedorApiIntegracionMongoTest {

    private static final String RUTA = "/api/vendedor/estadisticas/productos-vendidos";
    private static final String RUTA_VALORACIONES = "/api/vendedor/estadisticas/valoraciones";
    private static final String CONTRASENA = ConstructorSolicitudCliente.CONTRASENA_VALIDA;

    private static MongoDBContainer contenedor;

    static boolean mongoDisponible() {
        return Integer.getInteger("esibuy.test.mongo.localPort") != null
                || DockerClientFactory.instance().isDockerAvailable();
    }

    @DynamicPropertySource
    static void configurarMongo(DynamicPropertyRegistry registro) {
        String baseDatos = "estadisticas_api_" + new ObjectId().toHexString();
        Integer puertoLocal = Integer.getInteger("esibuy.test.mongo.localPort");
        if (puertoLocal == null) {
            contenedor = new MongoDBContainer("mongo:7.0");
            contenedor.start();
            registro.add("spring.mongodb.uri", () -> contenedor.getReplicaSetUrl(baseDatos));
        } else {
            registro.add("spring.mongodb.uri",
                    () -> "mongodb://127.0.0.1:" + puertoLocal + "/" + baseDatos + "?serverSelectionTimeoutMS=5000");
        }
        registro.add("esibuy.seguridad.pepper", () -> "pepper-de-integracion");
        registro.add("esibuy.dni.clave", () -> Base64.getEncoder().encodeToString(new byte[32]));
    }

    @AfterAll
    static void cerrarMongo() {
        if (contenedor != null) {
            contenedor.stop();
        }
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

    @Test
    void cpEst15AislaRankingsYTotalesDeValoracionesPorSesion() throws Exception {
        String correoA = "valoraciones-a@ejemplo.es";
        String correoB = "valoraciones-b@ejemplo.es";
        ObjectId vendedorA = guardarVendedor(correoA);
        ObjectId vendedorB = guardarVendedor(correoB);
        ObjectId a1 = guardarProducto(vendedorA, "Valorado A1");
        ObjectId a2 = guardarProducto(vendedorA, "Valorado A2");
        ObjectId b1 = guardarProducto(vendedorB, "Valorado B1");
        ObjectId b2 = guardarProducto(vendedorB, "Valorado B2");

        guardarValoraciones(a1, 5, 4);
        guardarValoraciones(a2, 3);
        guardarValoraciones(b1, 2, 2, 1);
        guardarValoraciones(b2, 1);

        comprobarValoraciones(iniciarSesion(vendedorA, correoA), vendedorB,
                filaValorada(a1, "Valorado A1", 4.5, 2), filaValorada(a2, "Valorado A2", 3, 1), 4, 3);
        comprobarValoraciones(iniciarSesion(vendedorB, correoB), vendedorA,
                filaValorada(b1, "Valorado B1", 5.0 / 3, 3), filaValorada(b2, "Valorado B2", 1, 1), 1.5, 4);
    }

    @Test
    void cpEst20AplicaLosRolesDeLaSesionEnLaApiAdministrativa() throws Exception {
        String rutaAdmin = "/api/admin/estadisticas";
        mockMvc.perform(get(rutaAdmin)).andExpect(status().isUnauthorized());
        for (Rol rol : List.of(Rol.VENDEDOR, Rol.CLIENTE, Rol.PREMIUM)) {
            String correo = "acceso-" + rol.name().toLowerCase(java.util.Locale.ROOT) + "@ejemplo.es";
            mockMvc.perform(get(rutaAdmin).session(iniciarSesion(guardarUsuario(correo, rol), correo, rol)))
                    .andExpect(status().isForbidden());
        }

        String correoAdmin = "acceso-admin@ejemplo.es";
        var admin = iniciarSesion(guardarUsuario(correoAdmin, Rol.ADMIN), correoAdmin, Rol.ADMIN);
        mockMvc.perform(get(rutaAdmin).session(admin)).andExpect(status().isOk());
        mockMvc.perform(get(RUTA).session(admin)).andExpect(status().isForbidden());
        mockMvc.perform(get(RUTA_VALORACIONES).session(admin)).andExpect(status().isForbidden());
    }

    private void comprobarValoraciones(MockHttpSession sesion, ObjectId ajeno, String mejor, String peor,
                                       double media, int total) throws Exception {
        String esperado = """
                {"mejorValorados":[%s,%s],"peorValorados":[%s,%s],"mediaGlobal":%s,
                 "totalValoraciones":%d,"productosValorados":2}
                """.formatted(mejor, peor, peor, mejor, media, total);

        mockMvc.perform(get(RUTA_VALORACIONES).session(sesion)).andExpect(status().isOk())
                .andExpect(content().json(esperado, JsonCompareMode.STRICT));
        mockMvc.perform(get(RUTA_VALORACIONES).session(sesion).param("vendedorId", ajeno.toHexString()))
                .andExpect(status().isOk()).andExpect(content().json(esperado, JsonCompareMode.STRICT));
    }

    private String filaValorada(ObjectId producto, String nombre, double media, int recuento) {
        return """
                {"idProducto":"%s","nombre":"%s","media":%s,"numeroValoraciones":%d}
                """.formatted(producto.toHexString(), nombre, media, recuento);
    }

    private void guardarValoraciones(ObjectId producto, int... puntuaciones) {
        for (int puntos : puntuaciones) {
            mongo.getCollection("valoraciones").insertOne(new Document("idProducto", producto)
                    .append("idCliente", new ObjectId()).append("idPedido", new ObjectId()).append("puntos", puntos));
        }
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
        return iniciarSesion(id, correo, Rol.VENDEDOR);
    }

    private MockHttpSession iniciarSesion(ObjectId id, String correo, Rol rol) {
        MockHttpServletRequest peticion = new MockHttpServletRequest();
        establecedorSesion.establecer(peticion,
                new ResultadoAutenticacion(id.toHexString(), correo, "Usuario de prueba", rol));
        return (MockHttpSession) peticion.getSession(false);
    }

    private ObjectId guardarVendedor(String correo) {
        return guardarUsuario(correo, Rol.VENDEDOR);
    }

    private ObjectId guardarUsuario(String correo, Rol rol) {
        ObjectId id = new ObjectId();
        mongo.getCollection("usuarios").insertOne(new Document("_id", id).append("email", correo)
                .append("password", codificador.encode(CONTRASENA))
                .append("estado", "ACTIVO").append("rol", List.of(rol.name()))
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
