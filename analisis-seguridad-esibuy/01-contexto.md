# 01 · Contexto del análisis

**Proyecto:** ESIBuy (Proyecto Integrado ISO, Equipo 4), carpeta `Proyecto Heredado`.
**Versión:** commit `132bfb3` («Tareas definitivas por HU y actualización de CLAUDE.md»). Rama no determinada.
**Fecha de análisis:** 2026-11-23.
**Modo:** Analista (análisis estático). No se ha ejecutado código, ni la aplicación, ni pruebas.

## Stack detectado
- Backend: Spring Boot 4.1.1, Java 21, Maven, Spring Security, MongoDB (`backend/`).
- Frontend: Angular 21 (standalone, zoneless), TypeScript (`frontend/`).
- Infra: Docker Compose con MongoDB 8.0 y Mailpit (`docker-compose.yml`).

## Actores
- Anónimo (login, registro, recuperación, catálogo público).
- `CLIENTE` y `PREMIUM` (carrito, pedidos, pagos, direcciones, listas).
- `VENDEDOR` (su catálogo y los pedidos que recibe).
- `ADMIN` (usuarios, categorías, productos).

## Activos sensibles
- Credenciales: contraseña con Argon2id + pepper (HMAC-SHA256) `[OBSERVADO EN DOCUMENTACIÓN: CLAUDE.md]`.
- Sesión: cookie de sesión (`HttpOnly`, `Secure`, `SameSite`) `[OBSERVADO EN DOCUMENTACIÓN: CLAUDE.md]`, `application.properties:27-28`.
- Secretos TOTP: cifrados con AES-256-GCM (`seguridad/CifradorSecretos.java`).
- Datos de pago: solo últimos 4 dígitos persistidos (`servicio/ServicioMetodoPago.java`, comentario de cabecera).
- Datos personales: email, direcciones, historial de pedidos.

## Superficie de ataque
- API REST bajo `/api`: públicas (`/api/auth/**`, `/api/registro/**`, `/api/public/**`), cliente, vendedor (`/api/vendedor/**`), admin (`/api/admin/**`).
- Autorización por ruta (`seguridad/ConfiguracionSeguridad.java:52-69`) y por método (`@PreAuthorize`, `@EnableMethodSecurity`).

## Límites de confianza
1. Navegador ↔ API: cookie de sesión + token CSRF obligatorio en POST, PUT, PATCH y DELETE.
2. API ↔ MongoDB: consultas filtradas por el id del usuario de la sesión.
3. API ↔ servicios externos: SMTP (correo) y Pwned Passwords (k-anonimato).

## Fuentes inspeccionadas
- `backend/src/main/java/.../seguridad/ConfiguracionSeguridad.java`
- `backend/src/main/java/.../servicio/ServicioSeguimientoPedido.java`
- `backend/src/main/java/.../servicio/ServicioPedidoVendedor.java`
- `backend/src/main/java/.../servicio/ServicioPago.java`
- `backend/src/main/java/.../servicio/ServicioMetodoPago.java`
- `backend/src/main/java/.../servicio/ServicioAutenticacion.java`
- `backend/src/main/java/.../servicio/LimitadorIntentosLogin.java` (cabecera)
- `backend/src/main/java/.../servicio/ServicioValoracion.java`
- `backend/src/main/java/.../controlador/*` (anotaciones `@PreAuthorize`)
- `CLAUDE.md` (sección «Seguridad: decisiones que no se deben romper»)
- `.vscode/tasks.json`, `application.properties` (solo búsqueda de patrones)

## Exclusiones deliberadas
- `.env` y `_original/Credenciales.txt`: no se han leído su contenido. Su existencia y su estado en Git sí se han comprobado (ver `07-hallazgos-y-limitaciones.md`).
- Frontend: no se ha revisado en detalle; solo como superficie.
- Dependencias (`pom.xml`, `package.json`): no se han analizado por CVE.

## Supuestos
- El pago es ficticio (según el propio código): no hay pasarela real.
- La configuración de producción (`application-prod.properties`) no se ha revisado en detalle.
