# Informe final de análisis de seguridad · ESIBuy

**Proyecto:** ESIBuy (Proyecto Integrado ISO, Equipo 4), carpeta `Proyecto Heredado`
**Versión analizada:** commit `132bfb3` («Tareas definitivas por HU y actualización de CLAUDE.md»)
**Fecha:** 2026-11-23
**Herramienta:** skill `esibuy-security-tutor` v2.0
**Tipo de análisis:** estático. No se ha ejecutado la aplicación, ni las pruebas, ni código del proyecto.

---

## 1. Resumen ejecutivo

Se han modelado tres árboles de ataque (AT), tres casos de mal uso (MU) y tres casos de uso de seguridad (SUC) sobre la API de ESIBuy. Los modelos cubren tres riesgos: acceso a pedidos ajenos por un cliente, toma de cuentas por fuerza bruta en el login y manipulación de pedidos por un vendedor ajeno.

En el código se observan controles concretos para los tres riesgos: filtrado por propietario con respuesta 404 indistinguible, limitador de intentos por IP y usuario, 2FA obligatorio, y CSRF activo. Estos controles son **hallazgos de análisis estático**, no pruebas de su eficacia.

Hay dos hallazgos de higiene de secretos que requieren atención inmediata y no dependen de la ejecución: un archivo con credenciales versionado en Git (O-1) y un pepper de desarrollo en `.vscode/tasks.json` (O-2).

**No se ha confirmado ninguna vulnerabilidad explotable.**

---

## 2. Metodología

1. Descubrimiento del proyecto: estructura, stack, documentación y reglas en `CLAUDE.md`.
2. Identificación de activos, actores, superficie y límites de confianza.
3. Búsqueda de controles de autorización, autenticación y CSRF por patrones (`@PreAuthorize`, `requestMatchers`, filtros).
4. Lectura dirigida de los servicios de pedidos, pagos, autenticación y limitadores.
5. Construcción de AT, MU y SUC según `references/metodologia.md`.
6. Trazabilidad AT → MU → SEC → SUC → ubicación → prueba propuesta → estado de evidencia.

Etiquetas de evidencia usadas: `[OBSERVADO EN CÓDIGO]`, `[OBSERVADO EN DOCUMENTACIÓN]`, `[HIPÓTESIS]`, `[CONTROL PROPUESTO]`, `[PRUEBA AÑADIDA NO EJECUTADA]`, `[PRUEBA EJECUTADA]`, `[NO VERIFICADO]`.

---

## 3. Alcance

**Incluido:** backend Spring Boot (`backend/src/main`), con foco en seguridad, pedidos, pagos, autenticación y 2FA; frontend solo como superficie; configuración de Git y `.vscode/`.

**Excluido:**
- `.env` y `_original/Credenciales.txt`: no leídos en contenido.
- Contenido de los `.zip` de `_original/`.
- Configuración de producción (`application-prod.properties`).
- Análisis de dependencias (CVE).
- Ejecución de la aplicación y de pruebas.

---

## 4. Inventario de fuentes

| Fuente | Uso |
|---|---|
| `backend/src/main/java/.../seguridad/ConfiguracionSeguridad.java` | Reglas de autorización por ruta, CSRF, CORS, 401/403 |
| `backend/src/main/java/.../servicio/ServicioSeguimientoPedido.java` | Filtro por propietario (cliente) |
| `backend/src/main/java/.../servicio/ServicioPedidoVendedor.java` | Filtro por propietario (vendedor) |
| `backend/src/main/java/.../servicio/ServicioPago.java` y `ServicioMetodoPago.java` | Tarjeta del propio cliente y datos persistidos |
| `backend/src/main/java/.../servicio/LimitadorIntentosLogin.java` | Límite de intentos de login |
| `backend/src/main/java/.../controlador/*` | Anotaciones `@PreAuthorize` |
| `CLAUDE.md` | Decisiones de seguridad declaradas por el equipo |
| `.vscode/tasks.json`, `application.properties` | Búsqueda de secretos y configuración |
| `git ls-files` | Estado de versionado de `_original/` y `.vscode/` |

---

## 5. Modelos

### 5.1 Árboles de ataque
- **AT-01:** leer o alterar el seguimiento de pedidos de otro cliente. Detalle en [02-arboles-ataque.md](02-arboles-ataque.md).
- **AT-02:** tomar una cuenta de cliente o vendedor mediante login. Detalle en [02-arboles-ataque.md](02-arboles-ataque.md).
- **AT-03:** modificar un pedido desde una cuenta de vendedor ajena. Detalle en [02-arboles-ataque.md](02-arboles-ataque.md).

### 5.2 Casos de mal uso
- **MU-01:** consultar el seguimiento de un pedido ajeno. Relacionado con AT-01.
- **MU-02:** fuerza bruta sobre el login de una cuenta de vendedor o administrador. Relacionado con AT-02.
- **MU-03:** vendedor que cambia el estado de un pedido de otro vendedor. Relacionado con AT-03.

### 5.3 Casos de uso de seguridad
- **SUC-01 (SEC-01):** aislamiento de pedidos por cliente. Mitiga MU-01 y AT-01.
- **SUC-02 (SEC-02):** límites de autenticación y 2FA. Mitiga MU-02 y AT-02.
- **SUC-03 (SEC-03):** gestión de pedidos acotada al vendedor. Mitiga MU-03 y AT-03.

Los escenarios Given/When/Then están en [04-casos-uso-seguridad.md](04-casos-uso-seguridad.md).

---

## 6. Análisis por caso

| Caso | Control observado | Evidencia | Estado |
|---|---|---|---|
| AT-01 / MU-01 | Filtro `idCliente` en `ServicioSeguimientoPedido.java:49-55` | `[OBSERVADO EN CÓDIGO]` | Mitigado en servicio. Controlador `[NO VERIFICADO]` |
| AT-02 / MU-02 | `LimitadorIntentosLogin.java:24-25` + 2FA TOTP | `[OBSERVADO EN CÓDIGO]` / `[OBSERVADO EN DOCUMENTACIÓN]` | Controles presentes. Parámetros de producción `[NO VERIFICADO]` |
| AT-03 / MU-03 | Filtro `idVendedor` en `ServicioPedidoVendedor.java:167-173` + CSRF | `[OBSERVADO EN CÓDIGO]` | Mitigado en servicio. Transiciones de estado `[NO VERIFICADO]` |

---

## 7. Trazabilidad

La tabla completa está en [05-trazabilidad.csv](05-trazabilidad.csv).

`AT-01 → MU-01 → SEC-01 → SUC-01 → ServicioSeguimientoPedido.java:49-55 → prueba propuesta PR-01 → observado en código`
`AT-02 → MU-02 → SEC-02 → SUC-02 → LimitadorIntentosLogin.java:24-25 → prueba propuesta PR-02 → observado en código`
`AT-03 → MU-03 → SEC-03 → SUC-03 → ServicioPedidoVendedor.java:167-173 → prueba propuesta PR-03 → observado en código`

---

## 8. Controles observados

- Autorización por ruta y por método, con 401 para anónimos y 403 para roles no permitidos.
- Filtrado por propietario en pedidos de cliente y de vendedor, con 404 indistinguible.
- Limitador de intentos de login por IP y por usuario, con modo adaptativo.
- CSRF activo para toda la API.
- Tarjeta: solo se persisten los últimos 4 dígitos, y el pago solo usa una tarjeta del propio cliente.

---

## 9. Pruebas propuestas

Detalle en [06-pruebas.md](06-pruebas.md). **Ninguna ha sido añadida al proyecto ni ejecutada.**

- PR-01: aislamiento de pedidos (positiva, negativa, límite y aislamiento de datos).
- PR-02: límite de intentos de login (bloqueo, ventana, aislamiento entre usuarios).
- PR-03: pedidos del vendedor (positiva, negativa, sin cambios y CSRF).

Antes de implementarlas hay que revisar si ya existen pruebas equivalentes en `backend/src/test`.

---

## 10. Hallazgos y observaciones

| # | Observación | Evidencia | Prioridad sugerida |
|---|---|---|---|
| O-1 | `_original/Credenciales.txt` está versionado en Git, y `CLAUDE.md` dice que contiene credenciales | `[OBSERVADO EN CÓDIGO]` (Git) | **Alta**: revisar contenido, retirar del historial y rotar si son reales |
| O-2 | `.vscode/tasks.json` versiona un `ESIBUY_PEPPER` de desarrollo | `[OBSERVADO EN CÓDIGO]` (valor no reproducido) | **Alta**: sustituir por variable de entorno |
| O-3 | Los `.zip` de release están versionados en `_original/` | `[OBSERVADO EN CÓDIGO]` | Media: valorar si deben estar en Git |
| O-4 | CORS con `localhost:43127` por defecto | `[OBSERVADO EN CÓDIGO]` (`application.properties:6`) | Baja: confirmar sobreescritura en producción |
| O-5 | Transiciones de estado de pedido sin verificar | `[NO VERIFICADO]` | Media: revisar `cambiarEstado` |

---

## 11. Nivel de evidencia

- **Alto (código):** filtros por propietario, CSRF, limitador de login, versionado de secretos (verificado con Git).
- **Medio (documentación + código):** 2FA obligatorio y código no reutilizable.
- **Bajo / pendiente:** eficacia real de los controles en ejecución, parámetros de producción, controladores completos, transiciones de estado.

---

## 12. Conclusiones

1. Los riesgos de acceso a pedidos ajenos y de toma de cuentas tienen controles visibles en el código. La mitigación se ve en el servicio, pero falta comprobarla con pruebas en ejecución.
2. El riesgo más inmediato no es de lógica de negocio sino de **gestión de secretos**: credenciales y pepper de desarrollo en el repositorio.
3. Los modelos son reutilizables para una siguiente iteración sobre pagos y la máquina de estados de pedidos.

---

## 13. Limitaciones

- Análisis estático: no confirma explotabilidad ni eficacia de los controles.
- No se han leído `.env`, `_original/Credenciales.txt` ni los `.zip`.
- Controladores revisados por anotaciones, no línea a línea.
- Sin análisis de producción, dependencias ni frontend en profundidad.
- Las pruebas de `06-pruebas.md` son propuestas.

---

## 14. Recomendaciones educativas

- Practicar la lógica AND/OR: en AT-02 el 2FA convierte una rama OR en AND. Es un buen ejemplo de cómo un control cambia el árbol.
- Diferenciar «control observado» de «control probado»: la diferencia es el objetivo de la práctica.
- Convertir las pruebas propuestas en pruebas reales con JUnit y MockMvc, y verificar que fallan sin el control y pasan con él.
- Tratar O-1 y O-2 como ejercicio de higiene de secretos, no solo de seguridad de la aplicación.
