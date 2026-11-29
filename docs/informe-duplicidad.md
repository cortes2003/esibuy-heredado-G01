# Duplicidad por clase (backend y frontend)

Origen: último análisis de SonarQube de cada proyecto. Solo ficheros con alguna línea duplicada, ordenados de menor a mayor duplicidad. Antes de la reducción del 29-11-2026: backend 0,5 % y frontend 1,4 %.

## 2026-g04-backend

Análisis: 2026-11-29T10:25:52+0100. Duplicidad 0.2 % (44 líneas de 21148, 4 bloques, 4 ficheros). Objetivo 0.25 % o menos: cumplido si la duplicidad no lo supera (margen de 8 líneas).

| # | Fichero | Duplicidad | Líneas duplicadas | Bloques | Líneas |
|---|---|---|---|---|---|
| 1 | src/main/java/com/esibuy/esibuy_backend/modelo/PagoSuscripcion.java | 11.8 % | 11 | 1 | 93 |
| 2 | src/main/java/com/esibuy/esibuy_backend/modelo/Pago.java | 12 % | 11 | 1 | 92 |
| 3 | src/main/java/com/esibuy/esibuy_backend/seguridad/CifradorContactosPago.java | 14.9 % | 11 | 1 | 74 |
| 4 | src/main/java/com/esibuy/esibuy_backend/seguridad/CifradorTarjetas.java | 14.9 % | 11 | 1 | 74 |

### Bloques repetidos

- src/main/java/com/esibuy/esibuy_backend/modelo/Pago.java:18-28 ↔ src/main/java/com/esibuy/esibuy_backend/modelo/PagoSuscripcion.java:19-29
- src/main/java/com/esibuy/esibuy_backend/seguridad/CifradorContactosPago.java:22-32 ↔ src/main/java/com/esibuy/esibuy_backend/seguridad/CifradorTarjetas.java:22-32

## 2026-g04-frontend

Análisis: 2026-11-29T10:28:05+0100. Duplicidad 1.1 % (260 líneas de 23573, 21 bloques, 6 ficheros). Objetivo 1.3 % o menos: cumplido si la duplicidad no lo supera (margen de 46 líneas).

| # | Fichero | Duplicidad | Líneas duplicadas | Bloques | Líneas |
|---|---|---|---|---|---|
| 1 | src/app/login/login.html | 6.9 % | 20 | 3 | 291 |
| 2 | src/app/login/login.ts | 8.7 % | 38 | 2 | 435 |
| 3 | src/app/registro/registro.html | 18.3 % | 108 | 11 | 591 |
| 4 | src/app/admin/ver-productos-admin/ver-productos-admin.html | 20 % | 19 | 1 | 95 |
| 5 | src/app/cliente/catalogo/catalogo.html | 28.4 % | 21 | 1 | 74 |
| 6 | src/app/recuperacion/restablecer-contrasena/restablecer-contrasena.html | 42.5 % | 54 | 3 | 127 |

### Bloques repetidos

- src/app/login/login.html:239-258 ↔ src/app/registro/registro.html:451-470
- src/app/login/login.html:246-256 ↔ src/app/recuperacion/restablecer-contrasena/restablecer-contrasena.html:21-31 ↔ src/app/registro/registro.html:458-468 ↔ src/app/registro/registro.html:502-512
- src/app/login/login.html:246-258 ↔ src/app/registro/registro.html:458-470 ↔ src/app/registro/registro.html:502-514
- src/app/login/login.ts:146-164 ↔ src/app/login/login.ts:178-196
- src/app/registro/registro.html:151-168 ↔ src/app/registro/registro.html:74-91
- src/app/recuperacion/restablecer-contrasena/restablecer-contrasena.html:50-68 ↔ src/app/registro/registro.html:438-456
- src/app/registro/registro.html:458-471 ↔ src/app/registro/registro.html:502-515
- src/app/recuperacion/restablecer-contrasena/restablecer-contrasena.html:78-101 ↔ src/app/registro/registro.html:477-500
- src/app/admin/ver-productos-admin/ver-productos-admin.html:7-25 ↔ src/app/cliente/catalogo/catalogo.html:9-29
