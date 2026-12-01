# 07 · Hallazgos y limitaciones

Esto es análisis estático. **No se confirma ninguna vulnerabilidad explotable.** Cada punto indica su evidencia.

## Controles observados en código o documentación
- Autorización por ruta y por método (`ConfiguracionSeguridad.java:52-69`, `@PreAuthorize`), con 401 para anónimos y 403 para roles no permitidos.
- Filtrado por propietario en pedidos de cliente y de vendedor, devolviendo 404 indistinguible (`ServicioSeguimientoPedido.java:49-55`, `ServicioPedidoVendedor.java:167-173`).
- Limitador de intentos de login por IP y por usuario (`LimitadorIntentosLogin.java:24-25`).
- CSRF activado para toda la API (`ConfiguracionSeguridad.java:44`).
- Tarjeta: solo se guardan los últimos 4 dígitos, y el pago se valida contra la tarjeta del propio cliente (`ServicioPago.java`, `tarjetaDelCliente`).

## Observaciones que conviene revisar (no son vulnerabilidades confirmadas)

| # | Observación | Evidencia | Acción sugerida |
|---|---|---|---|
| O-1 | El archivo `_original/Credenciales.txt` **está versionado en Git** (`git ls-files` lo lista). `CLAUDE.md` dice que contiene credenciales y que no deben volcarse en commits. | `[OBSERVADO EN CODIGO]` (Git) | Verificar qué contiene y, si son credenciales reales, retirarlas del historial y rotarlas. |
| O-2 | `.vscode/tasks.json` versiona un `ESIBUY_PEPPER` de desarrollo. `CLAUDE.md` dice que ese valor no sirve con el volcado, pero sigue en el repositorio. | `[OBSERVADO EN CODIGO]` (valor no reproducido aquí) | Sustituirlo por una referencia a variable de entorno. |
| O-3 | `_original/` contiene `.zip` de releases versionados. | `[OBSERVADO EN CODIGO]` | Valorar si deben estar en Git. |
| O-4 | CORS usa `http://localhost:43127` por defecto (`application.properties:6`). | `[OBSERVADO EN CODIGO]` | Confirmar que en producción se sobreescribe. |
| O-5 | Las transiciones de estado de pedido no se han verificado. | `[NO VERIFICADO]` | Revisar `cambiarEstado` y su máquina de estados. |

## Limitaciones del análisis
- No se ha ejecutado la aplicación ni las pruebas. Los resultados no se han verificado en tiempo de ejecución.
- No se han leído `.env`, `_original/Credenciales.txt` ni el contenido de los `.zip`.
- Los controladores se han revisado solo por sus anotaciones, no línea a línea.
- No se ha revisado la configuración de producción (`application-prod.properties`) ni dependencias (CVE).
- El frontend se ha tratado como superficie, no se ha auditado.
- El caso de pagos (manipulación de importes, datos de tarjeta en logs) quedó fuera de los tres casos generados; es candidato para una siguiente iteración.
