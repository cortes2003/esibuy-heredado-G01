package com.esibuy.esibuy_backend.servicio;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

import com.esibuy.esibuy_backend.configuracion.FiltroCorrelacionId;
import com.esibuy.esibuy_backend.util.CapturadorLogs;

import ch.qos.logback.classic.Level;

/**
 * HU-13, T13.7, CP-LOG-44: evento de auditoria del acceso de una cuenta EN_REVISION con la contrasena correcta.
 * LOGIN_CUENTA_EN_REVISION (INFO): una linea con ip, userAgent saneado, correlationId, el correo siempre enmascarado y el
 * identificador del usuario. No es un login correcto ni uno fallido, y nunca incluye la contrasena ni el correo completo.
 */
class AuditoriaSeguridadCuentaEnRevisionTest {

    private static final String ID_CORRELACION = "corr-revision-123";
    private static final String EMAIL = "ana@ejemplo.es";
    private static final String ID_USUARIO = "665f1c2e9b1e8a3d4c5b6a79";
    private static final ContextoPeticion CONTEXTO = new ContextoPeticion("203.0.113.7", "Mozilla/5.0 (JUnit)");

    private final AuditoriaSeguridad auditoria = new AuditoriaSeguridad();

    @BeforeEach
    void ponerIdDeCorrelacion() {
        MDC.put(FiltroCorrelacionId.CLAVE_MDC, ID_CORRELACION);
    }

    @AfterEach
    void quitarIdDeCorrelacion() {
        MDC.remove(FiltroCorrelacionId.CLAVE_MDC);
    }

    @Test
    void registrarLoginCuentaEnRevision_emiteUnEventoInformativoConElCorreoEnmascarado() { // CP-LOG-44
        try (CapturadorLogs logs = CapturadorLogs.iniciar()) {
            auditoria.registrarLoginCuentaEnRevision(CONTEXTO, EMAIL, ID_USUARIO);

            assertThat(logs.eventos().stream().filter(e -> e.getFormattedMessage().contains("LOGIN_"))).singleElement()
                    .satisfies(evento -> {
                        assertThat(evento.getLevel()).isEqualTo(Level.INFO);
                        assertThat(evento.getFormattedMessage()).contains("LOGIN_CUENTA_EN_REVISION",
                                "userId=" + ID_USUARIO, "ip=203.0.113.7", "userAgent=Mozilla/5.0 (JUnit)",
                                "correlationId=" + ID_CORRELACION, "email=" + EnmascaradorDatosLog.correo(EMAIL))
                                .doesNotContain(EMAIL, "LOGIN_CORRECTO", "LOGIN_FALLIDO", "contrasena");
                    });
        }
    }
}
