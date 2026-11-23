# 04 · Casos de uso de seguridad (SUC)

---

## SUC-01 · Aislamiento de pedidos por cliente (SEC-01)

- **Garantía:** un cliente solo puede consultar pedidos de los que él es titular.
- **Actor:** Cliente / PREMIUM.
- **Disparador:** petición de seguimiento o detalle de un pedido.
- **Flujo normal:** la API valida la sesión, busca el pedido y comprueba que `idCliente` coincide con el de la sesión; si coincide, devuelve el dato.
- **Flujo alternativo:** el pedido no es del cliente o no existe → 404 indistinguible.
- **Postcondición:** no se revela la existencia del pedido ajeno.
- **Requisito verificable (SEC-01):** toda ruta de `/api/pedidos/**` y `/api/cliente/**` que reciba un id de pedido debe filtrar por el id de la sesión.
- **Control:** preventivo (filtro en servicio). Detectivo: `[NO VERIFICADO]` (no hay evidencia de auditoría de accesos denegados para este caso).
- **Mitiga:** MU-01, AT-01.
- **Given / When / Then:**
  - *Given* el cliente A tiene el pedido P y el cliente B tiene sesión válida.
  - *When* B solicita el seguimiento de P.
  - *Then* la respuesta es 404 y el cuerpo no contiene datos de P.

---

## SUC-02 · Límites de autenticación y 2FA (SEC-02)

- **Garantía:** los intentos de login y de código TOTP se limitan por IP y por cuenta, y un código TOTP no se reutiliza.
- **Actor:** Atacante (negativo) / Usuario legítimo.
- **Disparador:** `POST /api/auth/login` y verificación 2FA.
- **Flujo normal:** el usuario legítimo acierta y entra.
- **Flujo alternativo:** tras N fallos, la cuenta o la IP queda bloqueada temporalmente y se audita.
- **Postcondición:** el atacante no puede probar contraseñas ilimitadas.
- **Requisito verificable (SEC-02):** superar 5 intentos en 5 minutos por IP y usuario debe bloquear el paso; un código TOTP usado debe rechazarse si se reutiliza.
- **Control:** preventivo (`LimitadorIntentosLogin`, `LimitadorDosFactores`) y detectivo (auditoría por evento).
- **Mitiga:** MU-02, AT-02.
- **Given / When / Then:**
  - *Given* la cuenta C tiene 2FA activo.
  - *When* se envían 6 contraseñas erróneas en 5 minutos desde la misma IP.
  - *Then* el sexto intento se rechaza con bloqueo temporal y queda constancia en la auditoría.

---

## SUC-03 · Gestión de pedidos acotada al vendedor (SEC-03)

- **Garantía:** un vendedor solo puede ver y cambiar el estado de los pedidos que recibió.
- **Actor:** Vendedor.
- **Disparador:** listar, consultar o cambiar el estado de un pedido recibido.
- **Flujo normal:** el servicio busca el pedido filtrando por el `idVendedor` de la sesión.
- **Flujo alternativo:** pedido de otro vendedor → 404.
- **Postcondición:** el pedido ajeno no cambia.
- **Requisito verificable (SEC-03):** toda operación sobre `/api/vendedor/pedidos/{id}` debe comprobar `idVendedor == sesión`, y las peticiones que cambian estado deben llevar token CSRF.
- **Control:** preventivo (filtro en servicio y CSRF). Validación de transiciones de estado `[NO VERIFICADO]`.
- **Mitiga:** MU-03, AT-03.
- **Given / When / Then:**
  - *Given* el pedido P pertenece al vendedor V1 y la sesión es de V2.
  - *When* V2 intenta cambiar el estado de P.
  - *Then* la respuesta es 404 y el estado de P no cambia.
