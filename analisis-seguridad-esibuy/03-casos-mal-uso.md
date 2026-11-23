# 03 · Casos de mal uso (MU)

---

## MU-01 · Consultar el seguimiento de un pedido ajeno

| Campo | Valor |
|---|---|
| Actor | Cliente autenticado malicioso |
| Caso de uso legítimo amenazado | Consultar el estado de envío de un pedido propio |
| Precondiciones | Cuenta de cliente válida; id de un pedido ajeno |
| Flujo adverso | 1. El atacante inicia sesión. 2. Obtiene o infiere el id de un pedido ajeno. 3. Solicita el seguimiento de ese id. |
| Resultado potencial | Exposición del estado, fechas y pasos de envío de un tercero |
| Activos afectados | Pedidos, datos de envío de terceros |
| Controles existentes | `[OBSERVADO EN CÓDIGO]` `ServicioSeguimientoPedido.java:49-55`: filtro por `idCliente`, y 404 si no coincide |
| Evidencia | `[OBSERVADO EN CÓDIGO]` para el filtro en el servicio. `[NO VERIFICADO]` para el controlador, que no se ha leído completo |
| Relación | AT-01 |

---

## MU-02 · Fuerza bruta sobre el login de una cuenta de vendedor o administrador

| Campo | Valor |
|---|---|
| Actor | Atacante externo anónimo |
| Caso de uso legítimo amenazado | Iniciar sesión (`/api/auth/login`) |
| Precondiciones | Email de la cuenta objetivo y acceso a la API |
| Flujo adverso | 1. Envía intentos de contraseña. 2. Rota IP o usuarios para evadir el límite. 3. Si acierta la contraseña, debe superar el TOTP. |
| Resultado potencial | Toma de una cuenta con privilegios (vendedor o admin, con sesión más corta) |
| Activos afectados | Cuentas, pedidos, catálogo, administración de usuarios |
| Controles existentes | `[OBSERVADO EN CÓDIGO]` `LimitadorIntentosLogin.java:24-25`; `[OBSERVADO EN DOCUMENTACIÓN]` 2FA TOTP obligatorio y código no reutilizable (`CLAUDE.md`) |
| Evidencia | `[OBSERVADO EN CÓDIGO]` para el limitador. Los parámetros reales en producción `[NO VERIFICADO]` |
| Relación | AT-02 |

---

## MU-03 · Vendedor que cambia el estado de un pedido de otro vendedor

| Campo | Valor |
|---|---|
| Actor | Vendedor autenticado malicioso |
| Caso de uso legítimo amenazado | Gestionar el estado de los pedidos recibidos |
| Precondiciones | Cuenta de vendedor válida; id de un pedido de otro vendedor |
| Flujo adverso | 1. Obtiene el id de un pedido ajeno. 2. Solicita un cambio de estado sobre él. |
| Resultado potencial | Alteración del envío de pedidos de terceros; fraude a clientes |
| Activos afectados | Pedidos, estado de envío, reputación de otros vendedores |
| Controles existentes | `[OBSERVADO EN CÓDIGO]` `ServicioPedidoVendedor.java:167-173` (filtro por `idVendedor`); CSRF activo (`ConfiguracionSeguridad.java:44`) |
| Evidencia | `[OBSERVADO EN CÓDIGO]`. Validación de transiciones de estado `[NO VERIFICADO]` |
| Relación | AT-03 |
