package com.esibuy.esibuy_backend.servicio;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.esibuy.esibuy_backend.dto.SolicitudActivacionDosFactoresDTO;
import com.esibuy.esibuy_backend.dto.SolicitudConfirmacionDosFactoresDTO;
import com.esibuy.esibuy_backend.dto.SolicitudRegistroClienteDTO;
import com.esibuy.esibuy_backend.dto.SolicitudRegistroDosFactoresDTO;
import com.esibuy.esibuy_backend.dto.SolicitudTercerFactorLoginDTO;
import com.esibuy.esibuy_backend.dto.TipoCuenta;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.modelo.TercerFactor;
import com.esibuy.esibuy_backend.seguridad.DesafioConfiguracionFactores;
import com.esibuy.esibuy_backend.seguridad.DesafioTercerFactor;
import com.esibuy.esibuy_backend.seguridad.PendienteRegistroTercerFactor;

/**
 * HU-14, T14.8: proteccion de los secretos y los codigos del tercer factor. Casos CP-SEG-35 a CP-SEG-41. Lo que fijan:
 *  - El codigo del correo solo existe en claro en el cuerpo del correo: lo que se guarda en la sesion es su hash (64 hexadecimales)
 *    y, serializado (como lo persiste el contenedor), no contiene el codigo.
 *  - Ninguna clase que lleve un codigo o una contrasena lo muestra en su toString (que es lo que acaba en un log).
 *  - Ningun metodo de auditoria del tercer factor, del registro con 3FA ni de la configuracion de factores tiene parametro para
 *    un codigo: solo contexto, correo, id y un motivo fijo.
 *  - La cuenta solo guarda si el 3FA esta activo y desde cuando: no hay ningun campo donde pudiera quedar un codigo o un secreto.
 *  - El hash cambia con el pepper (un hash robado de una instalacion no sirve en otra) y no es el SHA-256 del codigo.
 */
class ProteccionDeSecretosTercerFactorTest {

    private static final String CODIGO = "482915";
    private static final ResultadoAutenticacion USUARIO =
            new ResultadoAutenticacion("665f1c2e9b1e8a3d4c5b6a79", "ana@ejemplo.es", "Ana", Rol.ADMIN);

    private final GeneradorCodigoTercerFactor generador = new GeneradorCodigoTercerFactor("pepper-de-prueba");

    private static byte[] serializar(Object objeto) throws Exception {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        try (ObjectOutputStream flujo = new ObjectOutputStream(salida)) {
            flujo.writeObject(objeto);
        }
        return salida.toByteArray();
    }

    @Test
    void elDesafioDelLogin_guardaElHashYSerializadoNoContieneElCodigo() throws Exception { // CP-SEG-35
        String hash = generador.hash(CODIGO);
        DesafioTercerFactor desafio = new DesafioTercerFactor(USUARIO, hash, Instant.now(), 0, 0);

        String serializado = new String(serializar(desafio), StandardCharsets.ISO_8859_1);

        assertThat(hash).matches("[0-9a-f]{64}").doesNotContain(CODIGO);
        assertThat(serializado).doesNotContain(CODIGO).contains(hash);
        assertThat(desafio.toString()).doesNotContain(CODIGO, hash, USUARIO.email());
    }

    @Test
    void elPendienteDelRegistro_guardaElHashYNoMuestraElCorreoNiElCodigo() throws Exception { // CP-SEG-36
        String hash = generador.hash(CODIGO);
        PendienteRegistroTercerFactor pendiente =
                new PendienteRegistroTercerFactor("ana@ejemplo.es", hash, Instant.now(), 0, 0);

        String serializado = new String(serializar(pendiente), StandardCharsets.ISO_8859_1);

        assertThat(serializado).doesNotContain(CODIGO);
        assertThat(pendiente.toString()).doesNotContain(CODIGO, hash, "ana@ejemplo.es");
    }

    @Test
    void laConfiguracionPendiente_noGuardaCodigosNiSecretos() throws Exception { // CP-SEG-37
        DesafioConfiguracionFactores configuracion = new DesafioConfiguracionFactores(USUARIO, true, false, Instant.now());

        // Solo dos marcas de lo superado y quien es: ningun campo para un codigo o un secreto
        assertThat(Arrays.stream(DesafioConfiguracionFactores.class.getRecordComponents()).map(c -> c.getName()))
                .containsExactly("usuario", "segundoFactorSuperado", "tercerFactorSuperado", "creadoEn");
        assertThat(new String(serializar(configuracion), StandardCharsets.ISO_8859_1)).doesNotContain(CODIGO);
    }

    @Test
    void lasSolicitudesConCodigoOContrasena_nuncaLosMuestranEnSuTexto() { // CP-SEG-38
        assertThat(new SolicitudTercerFactorLoginDTO(CODIGO).toString()).doesNotContain(CODIGO);
        assertThat(new SolicitudConfirmacionDosFactoresDTO(CODIGO).toString()).doesNotContain(CODIGO);
        assertThat(new SolicitudActivacionDosFactoresDTO("Tren-Azul-Lluvia-77").toString()).doesNotContain("Tren-Azul-Lluvia-77");
        SolicitudRegistroClienteDTO registro = new SolicitudRegistroClienteDTO(TipoCuenta.CLIENTE, "Ana", "Garcia",
                java.time.LocalDate.of(1990, 1, 1), "12345678Z", "ana@ejemplo.es", null, null, "Tren-Azul-Lluvia-77",
                "Tren-Azul-Lluvia-77", "719304", CODIGO);
        assertThat(registro.toString()).doesNotContain(CODIGO, "719304", "Tren-Azul-Lluvia-77");
        assertThat(new SolicitudRegistroDosFactoresDTO("ana@ejemplo.es").toString()).isNotNull();
    }

    @Test
    void ningunMetodoDeAuditoriaDelTercerFactorTieneParametroParaUnCodigo() { // CP-SEG-39
        List<Method> metodos = Arrays.stream(AuditoriaSeguridad.class.getMethods())
                .filter(m -> m.getName().startsWith("registrarLoginTercerFactor")
                        || m.getName().startsWith("registrarRegistroTercerFactor")
                        || m.getName().startsWith("registrarTercerFactor")
                        || m.getName().startsWith("registrarConfiguracionFactores")
                        || m.getName().startsWith("registrarLoginConfiguracionFactores")
                        || m.getName().equals("registrarDosFactoresDesactivado"))
                .toList();

        assertThat(metodos).hasSizeGreaterThanOrEqualTo(14);
        for (Method metodo : metodos) {
            // Solo contexto de la peticion y textos cortos: correo, id o un motivo fijo
            assertThat(Arrays.asList(metodo.getParameterTypes())).as(metodo.getName())
                    .isSubsetOf(ContextoPeticion.class, String.class);
            assertThat(metodo.getParameterCount()).as(metodo.getName()).isLessThanOrEqualTo(3);
        }
    }

    @Test
    void laCuenta_soloGuardaSiElTercerFactorEstaActivo_sinCampoParaSecretos() { // CP-SEG-40
        assertThat(Arrays.stream(TercerFactor.class.getDeclaredFields()).map(f -> f.getName()))
                .containsExactlyInAnyOrder("activo", "activadoEn");
    }

    @Test
    void elHashDependeDelPepperYNoEsUnSha256Plano() throws Exception { // CP-SEG-41
        String hash = generador.hash(CODIGO);
        String sha256 = java.util.HexFormat.of().formatHex(
                java.security.MessageDigest.getInstance("SHA-256").digest(CODIGO.getBytes(StandardCharsets.UTF_8)));

        assertThat(hash).isNotEqualTo(sha256);
        assertThat(new GeneradorCodigoTercerFactor("otro-pepper").hash(CODIGO)).isNotEqualTo(hash);
        // El de la recuperacion de contrasena (otro uso del mismo pepper) tampoco coincide: el prefijo propio los separa
        assertThat(new GeneradorCodigosRecuperacion("pepper-de-prueba").hash("ABCDEFGHIJKLMNOP")).isNotEqualTo(hash);
    }
}
