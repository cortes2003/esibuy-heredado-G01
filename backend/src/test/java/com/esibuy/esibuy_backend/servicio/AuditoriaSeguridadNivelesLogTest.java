package com.esibuy.esibuy_backend.servicio;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.slf4j.LoggerFactory;

import com.esibuy.esibuy_backend.util.CapturadorLogs;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;

/**
 * Todos los eventos de AuditoriaSeguridad respetan el nivel de log: con el log apagado no escriben nada ni miran sus
 * datos, y con el log activo escriben como mucho una linea sin fallar.
 */
class AuditoriaSeguridadNivelesLogTest {

    private final Logger logger = (Logger) LoggerFactory.getLogger(AuditoriaSeguridad.class);
    private final AuditoriaSeguridad auditoria = new AuditoriaSeguridad();
    private Level nivelAnterior;

    @BeforeEach
    void recordarNivel() {
        nivelAnterior = logger.getLevel();
    }

    @AfterEach
    void restaurarNivel() {
        logger.setLevel(nivelAnterior);
    }

    static Stream<Method> eventos() {
        return Arrays.stream(AuditoriaSeguridad.class.getDeclaredMethods())
                .filter(m -> Modifier.isPublic(m.getModifiers()) && !m.isSynthetic()
                        && m.getReturnType() == void.class);
    }

    private static Object[] argumentos(Method evento) {
        return Arrays.stream(evento.getParameterTypes()).map(AuditoriaSeguridadNivelesLogTest::argumento).toArray();
    }

    private static Object argumento(Class<?> tipo) {
        if (tipo == String.class) {
            return "dato";
        }
        if (tipo == ContextoPeticion.class) {
            return new ContextoPeticion("198.51.100.1", "navegador");
        }
        if (tipo.isEnum()) {
            return tipo.getEnumConstants()[0];
        }
        if (tipo == int.class) {
            return 1;
        }
        if (tipo == long.class) {
            return 1L;
        }
        if (tipo == Throwable.class) {
            return new IllegalStateException();
        }
        if (tipo == java.util.Set.class) {
            return java.util.Set.of();
        }
        throw new IllegalArgumentException("Tipo de parametro sin ejemplo: " + tipo);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("eventos")
    void conElLogApagado_noEscribeNada(Method evento) throws Exception {
        logger.setLevel(Level.OFF);
        try (CapturadorLogs logs = CapturadorLogs.iniciar()) {
            evento.invoke(auditoria, argumentos(evento));

            assertThat(logs.eventos()).filteredOn(e -> e.getLoggerName().equals(AuditoriaSeguridad.class.getName()))
                    .isEmpty();
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("eventos")
    void conElLogActivo_escribeComoMuchoUnaLinea(Method evento) throws Exception {
        logger.setLevel(Level.TRACE);
        try (CapturadorLogs logs = CapturadorLogs.iniciar()) {
            evento.invoke(auditoria, argumentos(evento));

            assertThat(logs.eventos()).filteredOn(e -> e.getLoggerName().equals(AuditoriaSeguridad.class.getName()))
                    .hasSizeLessThanOrEqualTo(1);
        }
    }
}
