# 06 · Pruebas propuestas

> **Estado:** todas son propuestas. **Ninguna ha sido añadida al proyecto ni ejecutada.** No hay resultados de prueba que reportar.
> Antes de darlas por válidas hay que revisar si ya existen pruebas equivalentes en `backend/src/test` (`[NO VERIFICADO]`).

Framework: JUnit 5 + MockMvc (el proyecto usa Spring Boot 4 con pruebas de integración que requieren Docker).

## PR-01 · Aislamiento de pedidos (SUC-01, MU-01, AT-01)
- **Positiva:** cliente A consulta su propio pedido → 200.
- **Negativa:** cliente B consulta el pedido de A → 404, sin datos del pedido.
- **Límite:** id con formato inválido → 404.
- **Aislamiento:** tras el intento de B, el pedido de A sigue igual.

## PR-02 · Límite de intentos de login (SUC-02, MU-02, AT-02)
- **Positiva:** credenciales correctas de un usuario sin bloqueo → 200 (o paso a 2FA).
- **Negativa:** 6 contraseñas erróneas en 5 minutos → rechazo con bloqueo temporal.
- **Límite:** la ventana se reinicia tras 5 minutos.
- **Sin cambios:** un intento bloqueado no modifica el contador de otro usuario.

## PR-03 · Pedidos del vendedor (SUC-03, MU-03, AT-03)
- **Positiva:** vendedor V1 cambia el estado de su pedido → 200.
- **Negativa:** vendedor V2 cambia el estado de un pedido de V1 → 404.
- **Sin cambios:** tras el rechazo, el estado del pedido es el original.
- **CSRF:** la misma petición sin token CSRF → 403.

Las pruebas de transición de estado (`cambiarEstado`) quedan pendientes porque `[NO VERIFICADO]` la máquina de estados.
