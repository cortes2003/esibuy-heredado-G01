package com.esibuy.esibuy_backend.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.esibuy.esibuy_backend.dto.RespuestaRegistroDosFactoresDTO;
import com.esibuy.esibuy_backend.dto.SolicitudRegistroVendedorDTO;
import com.esibuy.esibuy_backend.excepcion.CodigoError;
import com.esibuy.esibuy_backend.excepcion.DatosRegistroInvalidosException;
import com.esibuy.esibuy_backend.modelo.DosFactores;
import com.esibuy.esibuy_backend.modelo.Rol;
import com.esibuy.esibuy_backend.modelo.Usuario;
import com.esibuy.esibuy_backend.seguridad.PendienteRegistroDosFactores;
import com.esibuy.esibuy_backend.util.ConstructorSolicitudCliente;
import com.esibuy.esibuy_backend.util.ConstructorSolicitudVendedor;

/**
 * HU-14, T14.3: el registro segun el rol. Casos CP-REG-54 a CP-REG-62.
 *  - CLIENTE y PREMIUM: el 2FA y el 3FA son opcionales. Sin codigo del 2FA la cuenta nace sin el (y no hace falta ningun secreto
 *    pendiente); con el 3FA comprobado nace con el tercer factor activo.
 *  - VENDEDOR: el 2FA (como hasta ahora) y el 3FA son obligatorios; sin el codigo del correo comprobado no se crea nada.
 */
class ServicioRegistroFactoresPorRolTest extends ServicioRegistroBaseTest {

    private static final ContextoPeticion CONTEXTO = new ContextoPeticion("203.0.113.7", "JUnit");
    private static final String EMAIL_CLIENTE = ConstructorSolicitudCliente.EMAIL_POR_DEFECTO;
    private static final String CODIGO = ConstructorSolicitudCliente.CODIGO_DOS_FACTORES_POR_DEFECTO;
    private static final PendienteRegistroDosFactores PENDIENTE_CLIENTE =
            new PendienteRegistroDosFactores(EMAIL_CLIENTE, "1:" + "A".repeat(64), Instant.parse("2026-10-01T09:59:00Z"), 0);
    private static final PendienteRegistroDosFactores PENDIENTE_VENDEDOR = new PendienteRegistroDosFactores(
            ConstructorSolicitudVendedor.EMAIL_POR_DEFECTO, "1:" + "A".repeat(64), Instant.parse("2026-10-01T09:59:00Z"), 0);
    private static final AltaDosFactores.Verificado VERIFICADO = new AltaDosFactores.Verificado(new byte[20], 7L);
    private static final DosFactores DOS_FACTORES = DosFactores.activo("1:" + "B".repeat(64),
            Instant.parse("2026-10-01T10:00:00Z"), 7L, List.of(DosFactores.CodigoRecuperacion.nuevo("c".repeat(64))));
    private static final AltaDosFactores.DosFactoresNuevos NUEVOS =
            new AltaDosFactores.DosFactoresNuevos(DOS_FACTORES, List.of("ABCD-EFGH-IJKL-MNOP"));

    @BeforeEach
    void prepararElAlta() {
        lenient().when(altaDosFactores.verificar(PENDIENTE_CLIENTE, CODIGO)).thenReturn(VERIFICADO);
        lenient().when(altaDosFactores.verificar(PENDIENTE_VENDEDOR, CODIGO)).thenReturn(VERIFICADO);
        lenient().when(altaDosFactores.crear(eq(VERIFICADO), anyString())).thenReturn(NUEVOS);
    }

    private Usuario usuarioInsertado() {
        verify(repositorioUsuario).insert(usuarioCaptor.capture());
        return usuarioCaptor.getValue();
    }

    @Test
    void registrarCliente_sinNingunFactor_creaLaCuentaSinDosFactoresNiTercerFactor() { // CP-REG-54
        RespuestaRegistroDosFactoresDTO respuesta = servicio.registrarCliente(
                ConstructorSolicitudCliente.unaSolicitudValida().conCodigoDosFactores(null).construir(), null, CONTEXTO);

        Usuario usuario = usuarioInsertado();
        assertThat(usuario.getRoles()).containsExactly(Rol.CLIENTE);
        assertThat(usuario.tieneDosFactoresActivo()).isFalse();
        assertThat(usuario.getDosFactores()).isNull();
        assertThat(usuario.tieneTercerFactorActivo()).isFalse();
        assertThat(respuesta.codigosRecuperacion()).isEmpty();
        verifyNoInteractions(altaDosFactores);
    }

    @Test
    void registrarCliente_conElCodigoDelCorreoComprobado_nacConElTercerFactorActivo() { // CP-REG-55
        servicio.registrarCliente(ConstructorSolicitudCliente.unaSolicitudValida().conCodigoDosFactores(null).construir(),
                null, true, CONTEXTO);

        Usuario usuario = usuarioInsertado();
        assertThat(usuario.tieneTercerFactorActivo()).isTrue();
        assertThat(usuario.getTercerFactor().getActivadoEn()).isNotNull();
        assertThat(usuario.tieneDosFactoresActivo()).isFalse();
    }

    @Test
    void registrarCliente_conLosDosFactores_nacConAmbos() { // CP-REG-56
        RespuestaRegistroDosFactoresDTO respuesta = servicio.registrarCliente(
                ConstructorSolicitudCliente.unaSolicitudValida().construir(), PENDIENTE_CLIENTE, true, CONTEXTO);

        Usuario usuario = usuarioInsertado();
        assertThat(usuario.tieneDosFactoresActivo()).isTrue();
        assertThat(usuario.tieneTercerFactorActivo()).isTrue();
        assertThat(respuesta.codigosRecuperacion()).containsExactly("ABCD-EFGH-IJKL-MNOP");
    }

    @Test
    void registrarCliente_conCodigoDelDosFactoresPeroSinSecretoPendiente_sigueSiendoActivacionNoVigente() { // CP-REG-57
        DatosRegistroInvalidosException e = assertThrows(DatosRegistroInvalidosException.class,
                () -> servicio.registrarCliente(ConstructorSolicitudCliente.unaSolicitudValida().construir(), null, CONTEXTO));

        assertThat(e.getErrores()).isEqualTo(Map.of("codigoDosFactores", Set.of(CodigoError.ACTIVACION_NO_VIGENTE)));
        verify(repositorioUsuario, never()).insert(any(Usuario.class));
    }

    @Test
    void registrarVendedor_sinElCodigoDelCorreoComprobado_esObligatorioYNoSeCreaNada() { // CP-REG-58
        SolicitudRegistroVendedorDTO solicitud = ConstructorSolicitudVendedor.unaSolicitudValida().construir();

        DatosRegistroInvalidosException e = assertThrows(DatosRegistroInvalidosException.class,
                () -> servicio.registrarVendedor(solicitud, PENDIENTE_VENDEDOR, false, CONTEXTO));

        assertThat(e.getErrores()).isEqualTo(Map.of("codigoTercerFactor", Set.of(CodigoError.OBLIGATORIO)));
        verify(repositorioUsuario, never()).insert(any(Usuario.class));
        verify(altaDosFactores, never()).crear(any(), anyString());
    }

    @Test
    void registrarVendedor_conLosDosFactores_nacConAmbosActivos() { // CP-REG-59
        servicio.registrarVendedor(ConstructorSolicitudVendedor.unaSolicitudValida().construir(), PENDIENTE_VENDEDOR, true,
                CONTEXTO);

        Usuario usuario = usuarioInsertado();
        assertThat(usuario.getRoles()).containsExactly(Rol.VENDEDOR);
        assertThat(usuario.tieneDosFactoresActivo()).isTrue();
        assertThat(usuario.tieneTercerFactorActivo()).isTrue();
    }

    @Test
    void registrarVendedor_sinCodigoDelDosFactores_siguesiendoObligatorio() { // CP-REG-60
        DatosRegistroInvalidosException e = assertThrows(DatosRegistroInvalidosException.class,
                () -> servicio.registrarVendedor(
                        ConstructorSolicitudVendedor.unaSolicitudValida().conCodigoDosFactores(null).construir(),
                        PENDIENTE_VENDEDOR, true, CONTEXTO));

        assertThat(e.getErrores()).isEqualTo(Map.of("codigoDosFactores", Set.of(CodigoError.OBLIGATORIO)));
    }

    @Test
    void registrarVendedor_sinNingunFactor_devuelveLosDosErroresAlaVez() { // CP-REG-61
        DatosRegistroInvalidosException e = assertThrows(DatosRegistroInvalidosException.class,
                () -> servicio.registrarVendedor(
                        ConstructorSolicitudVendedor.unaSolicitudValida().conCodigoDosFactores(null).construir(),
                        null, false, CONTEXTO));

        assertThat(e.getErrores()).isEqualTo(Map.of(
                "codigoDosFactores", Set.of(CodigoError.OBLIGATORIO),
                "codigoTercerFactor", Set.of(CodigoError.OBLIGATORIO)));
    }

    @Test
    void laSolicitud_nuncaMuestraLosCodigosEnSuTexto() { // CP-REG-62
        var cliente = new com.esibuy.esibuy_backend.dto.SolicitudRegistroClienteDTO(
                com.esibuy.esibuy_backend.dto.TipoCuenta.CLIENTE, "Ana", "Garcia", java.time.LocalDate.of(1990, 1, 1),
                "12345678Z", EMAIL_CLIENTE, null, null, "x", "x", "908172", "654321");

        assertThat(cliente.toString()).doesNotContain("908172", "654321").contains("codigoTercerFactor=");
        assertThat(cliente.codigoTercerFactor()).isEqualTo("654321");
    }
}
