# 02 · Árboles de ataque (AT)

Convención: ramas **OR** = vías alternativas; ramas **AND** = condiciones que deben cumplirse a la vez. Las etiquetas de evidencia siguen la metodología de la skill.

---

## AT-01 · Leer o alterar el seguimiento de pedidos de otro cliente

**Objetivo adversario:** un cliente autenticado consulta el estado de envío de un pedido que no es suyo.

```mermaid
flowchart TD
  R["AT-01: Ver pedido ajeno con sesión propia"] --> O1["OR: IDOR en seguimiento"]
  R --> O2["OR: Acceso a pedido vía otro endpoint"]
  O1 --> A1["AND: conocer id de pedido ajeno"]
  O1 --> A2["AND: sesión válida con rol CLIENTE"]
  A1 --> H1["Hoja: id de pedido obtenido de un listado o de una fuga"]
  A2 --> H2["Hoja: sesión propia de cliente"]
  O2 --> H3["Hoja: ruta que no filtre por idCliente"]
```

| Rama | Tipo | Precondición | Superficie | Evidencia |
|---|---|---|---|---|
| Id de pedido ajeno | hoja AND | Conocer o inferir un `ObjectId` ajeno | `GET` de seguimiento | `[HIPÓTESIS]` |
| Sesión de cliente | hoja AND | Cuenta propia válida | `/api/cliente/**` | `[OBSERVADO EN CÓDIGO]` `ConfiguracionSeguridad.java:52-69` |
| Endpoint sin filtro por cliente | hoja OR | Ruta que no filtre | cualquier `/api/pedidos/**` | `[NO VERIFICADO]`, hay que revisar cada controlador |

**Control observado:** `ServicioSeguimientoPedido.java:49-55` (`pedidoDelCliente`) filtra por `idCliente` y devuelve 404 igual que si el pedido no existiera. Por eso la rama «endpoint sin filtro» pasa a ser la única que queda abierta, y la rama AND de id ajeno sigue siendo plausible, pero no debe dar acceso.

**Relación:** → MU-01 → SUC-01.

---

## AT-02 · Tomar una cuenta de cliente o de vendedor mediante login

**Objetivo adversario:** iniciar sesión como otro usuario.

```mermaid
flowchart TD
  R["AT-02: Iniciar sesión como otro usuario"] --> O1["OR: Fuerza bruta o credential stuffing"]
  R --> O2["OR: Phishing de contraseña"]
  R --> O3["OR: Reutilización de contraseña filtrada"]
  O1 --> A1["AND: contraseña conocida"]
  O1 --> A2["AND: código TOTP válido"]
  A2 --> H1["Hoja: ventana TOTP con un solo código válido"]
  O3 --> A3["AND: contraseña filtrada coincide con la cuenta"]
```

| Rama | Tipo | Precondición | Superficie | Evidencia |
|---|---|---|---|---|
| Fuerza bruta / credential stuffing | OR | Lista de credenciales | `POST /api/auth/login` | `[OBSERVADO EN CÓDIGO]` `LimitadorIntentosLogin.java:24-25` (5 intentos/5 min por IP y usuario, modo adaptativo, bloqueo progresivo) |
| Contraseña + TOTP | AND | Contraseña conocida y código del móvil | `POST` de 2FA | `[OBSERVADO EN DOCUMENTACIÓN]` `CLAUDE.md`: 2FA obligatorio, código no reutilizable |
| Phishing | OR | Engañar al usuario | fuera del sistema | `[HIPÓTESIS]`, no es un control técnico del código |

**Control observado:** el limitador por IP y por usuario, y el 2FA obligatorio. Un atacante que conozca la contraseña todavía necesita el TOTP; el rate limit encarece el ataque de adivinación.

**Limitación:** el análisis no confirma la fortaleza real de los parámetros del limitador en producción.

**Relación:** → MU-02 → SUC-02.

---

## AT-03 · Modificar un pedido o su estado desde una cuenta de vendedor ajena

**Objetivo adversario:** un vendedor cambia el estado o consulta pedidos que pertenecen a otro vendedor.

```mermaid
flowchart TD
  R["AT-03: Alterar pedido de otro vendedor"] --> O1["OR: Id de pedido ajeno en ruta de vendedor"]
  R --> O2["OR: Cambio de estado sin validar transición"]
  R --> O3["OR: Petición CSRF sin token"]
  O1 --> A1["AND: sesión válida con rol VENDEDOR"]
  O1 --> A2["AND: id de pedido de otro vendedor"]
  O3 --> A3["AND: token CSRF ausente o inválido"]
```

| Rama | Tipo | Precondición | Superficie | Evidencia |
|---|---|---|---|---|
| Id de pedido ajeno | AND | Cuenta de vendedor + id ajeno | `/api/vendedor/pedidos/**` | `[OBSERVADO EN CÓDIGO]` `ServicioPedidoVendedor.java:167-173` (filtro por `idVendedor`) |
| Transición de estado inválida | OR | Petición con estado no permitido | `cambiarEstado` | `[NO VERIFICADO]`: habría que revisar si se valida la máquina de estados |
| CSRF | OR | Petición sin token | POST/PUT/PATCH/DELETE | `[OBSERVADO EN CÓDIGO]` `ConfiguracionSeguridad.java:44` (`csrf` activado) |

**Control observado:** el filtro por vendedor devuelve 404 igual que si el pedido no existiera. El CSRF está activado en toda la API.

**Relación:** → MU-03 → SUC-03.
