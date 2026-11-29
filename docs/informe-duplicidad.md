# Duplicidad por clase (backend y frontend)

Origen: último análisis de SonarQube de cada proyecto. Solo ficheros con alguna línea duplicada, ordenados de menor a mayor duplicidad.

## 2026-g04-backend

Análisis: 2026-11-29T10:06:46+0100. Duplicidad 0.5 % (110 líneas de 21143, 8 bloques, 8 ficheros). Objetivo 0.25 %: como mucho 52 líneas duplicadas, hay que quitar al menos 58.

| # | Fichero | Duplicidad | Líneas duplicadas | Bloques | Líneas |
|---|---|---|---|---|---|
| 1 | src/main/java/com/esibuy/esibuy_backend/servicio/ServicioGestionUsuarios.java | 3.9 % | 17 | 1 | 441 |
| 2 | src/main/java/com/esibuy/esibuy_backend/servicio/ServicioRegistro.java | 5.2 % | 17 | 1 | 328 |
| 3 | src/main/java/com/esibuy/esibuy_backend/modelo/PagoSuscripcion.java | 11.8 % | 11 | 1 | 93 |
| 4 | src/main/java/com/esibuy/esibuy_backend/seguridad/GestorDesafioTercerFactor.java | 11.9 % | 16 | 1 | 135 |
| 5 | src/main/java/com/esibuy/esibuy_backend/modelo/Pago.java | 12 % | 11 | 1 | 92 |
| 6 | src/main/java/com/esibuy/esibuy_backend/seguridad/CifradorTarjetas.java | 14.9 % | 11 | 1 | 74 |
| 7 | src/main/java/com/esibuy/esibuy_backend/seguridad/CifradorContactosPago.java | 14.9 % | 11 | 1 | 74 |
| 8 | src/main/java/com/esibuy/esibuy_backend/seguridad/GestorRegistroTercerFactor.java | 17 % | 16 | 1 | 94 |

### Bloques repetidos

- src/main/java/com/esibuy/esibuy_backend/servicio/ServicioGestionUsuarios.java:323-339 ↔ src/main/java/com/esibuy/esibuy_backend/servicio/ServicioRegistro.java:221-237
- src/main/java/com/esibuy/esibuy_backend/modelo/Pago.java:18-28 ↔ src/main/java/com/esibuy/esibuy_backend/modelo/PagoSuscripcion.java:19-29
- src/main/java/com/esibuy/esibuy_backend/seguridad/GestorDesafioTercerFactor.java:35-50 ↔ src/main/java/com/esibuy/esibuy_backend/seguridad/GestorRegistroTercerFactor.java:27-42
- src/main/java/com/esibuy/esibuy_backend/seguridad/CifradorContactosPago.java:22-32 ↔ src/main/java/com/esibuy/esibuy_backend/seguridad/CifradorTarjetas.java:22-32

## 2026-g04-frontend

Análisis: 2026-11-29T10:09:02+0100. Duplicidad 1.4 % (339 líneas de 23662, 21 bloques, 6 ficheros). Objetivo 1.3 %: como mucho 307 líneas duplicadas, hay que quitar al menos 32.

| # | Fichero | Duplicidad | Líneas duplicadas | Bloques | Líneas |
|---|---|---|---|---|---|
| 1 | src/app/login/login.html | 6.9 % | 20 | 3 | 291 |
| 2 | src/app/login/login.ts | 8.7 % | 38 | 2 | 435 |
| 3 | src/app/registro/registro.html | 18.3 % | 108 | 11 | 591 |
| 4 | src/app/admin/ver-productos-admin/ver-productos-admin.html | 41.7 % | 58 | 1 | 139 |
| 5 | src/app/recuperacion/restablecer-contrasena/restablecer-contrasena.html | 42.5 % | 54 | 3 | 127 |
| 6 | src/app/cliente/catalogo/catalogo.html | 51.3 % | 61 | 1 | 119 |

### Bloques repetidos

- src/app/login/login.html:239-258 ↔ src/app/registro/registro.html:451-470
- src/app/login/login.html:246-256 ↔ src/app/recuperacion/restablecer-contrasena/restablecer-contrasena.html:21-31 ↔ src/app/registro/registro.html:458-468 ↔ src/app/registro/registro.html:502-512
- src/app/login/login.html:246-258 ↔ src/app/registro/registro.html:458-470 ↔ src/app/registro/registro.html:502-514
- src/app/login/login.ts:146-164 ↔ src/app/login/login.ts:178-196
- src/app/registro/registro.html:151-168 ↔ src/app/registro/registro.html:74-91
- src/app/recuperacion/restablecer-contrasena/restablecer-contrasena.html:50-68 ↔ src/app/registro/registro.html:438-456
- src/app/registro/registro.html:458-471 ↔ src/app/registro/registro.html:502-515
- src/app/recuperacion/restablecer-contrasena/restablecer-contrasena.html:78-101 ↔ src/app/registro/registro.html:477-500
- src/app/admin/ver-productos-admin/ver-productos-admin.html:7-64 ↔ src/app/cliente/catalogo/catalogo.html:9-69
