# CLAUDE.md

Instrucciones para Claude Code en este repositorio. Este fichero se versiona y lo comparte todo el equipo.

## Normas del equipo (obligatorias)

- **CLAUDE.md siempre al día:** cada vez que se traigan cambios (pull, fetch o merge) o se suban cambios (push), actualizar este fichero con lo que haya cambiado: estructura, comandos, variables de entorno, pasos de arranque y problemas nuevos. Hacerlo antes de terminar la tarea y subirlo junto al resto de cambios. Nunca incluir secretos (contraseñas, peppers, claves, URIs con credenciales).
- **Ramas de feature:** al crear una rama `feature/xx`, súbela a GitHub inmediatamente (`git push -u origin feature/xx`) para que la vean los compañeros. No dejes ramas de feature solo en local.
- **Sin firma de Claude:** ni los mensajes de commit ni las descripciones de Pull Request terminan con una línea que indique que los ha hecho Claude (nada de "Generated with Claude Code" ni `Co-Authored-By: Claude ...`). Terminan con su contenido normal.
- **Convenciones de ramas:** `main` (entrega), `Develop` (integración) y `release`. El trabajo se hace en `feature/*` y se integra mediante Pull Request. Confirmar con el equipo hacia qué rama va la PR (la guía de traspaso menciona `main` para los pipelines y `Develop` para la integración).

## Qué es el proyecto

ESIBuy es una plataforma de comercio electrónico (Proyecto Integrado ISO, Equipo 4). Los clientes buscan, compran y valoran productos; los vendedores gestionan su catálogo y sus pedidos; los administradores gestionan usuarios y categorías. Los comentarios del código citan historias de usuario (HU) y casos de prueba (CP-...).

Roles: `CLIENTE`, `PREMIUM` (hereda de CLIENTE), `VENDEDOR`, `ADMIN`. Cada usuario tiene un único rol.

## Estructura del monorepo

- `backend/`: API REST en Spring Boot 4.1.1, Java 21, Maven (`mvnw`). Código en `com.esibuy.esibuy_backend`.
- `frontend/`: SPA Angular 21.2 (standalone, señales, zoneless), TypeScript 5.9, RxJS 7.8, tests con Vitest + jsdom.
- `db/esibuy.gz`: volcado de MongoDB.
- `docs/`: guía de traspaso, plan de 2FA, plan de recuperación de contraseña y guía de pipeline CI (en .docx).
- `_original/`: material original recibido del equipo anterior. No modificar. Contiene credenciales: no volcar su contenido en el chat ni en commits.
- `docker-compose.yml`: MongoDB 8.0 (puerto 27018) y Mailpit (SMTP 1025, web 8025).
- `.vscode/tasks.json`: tareas "1. Infra", "2. Backend", "3. Frontend" y "Arrancar todo".

## Arranque

Requisitos: JDK 21, Node 22 + npm, Docker Desktop.

| Servicio | URL / puerto |
|---|---|
| Frontend | http://localhost:43127 |
| Backend (API, base `/api`) | http://localhost:8080 |
| Mailpit (correos de prueba) | http://localhost:8025 |
| MongoDB | `mongodb://localhost:27018/ESIBuy` |

Configuración local en `.env` (raíz del repo, ignorado por Git). Contiene `ESIBUY_PEPPER` y `MONGODB_URI`. Docker Compose también lo lee: una línea mal formada impide arrancar `docker compose`. Reglas: sin comillas, sin espacios alrededor de `=`, sin comandos pegados.

Cargarlo en PowerShell antes de arrancar el backend (Spring Boot no lee `.env` por sí solo):
```powershell
Get-Content .env | ForEach-Object { if ($_ -match '^\s*([^#=]+?)\s*=\s*(.*)$') { Set-Item -Path "env:$($matches[1])" -Value $matches[2] } }
```

Todo de una vez (PowerShell, raíz del repo): `.\ScriptLanzamiento.ps1` carga el `.env`, arranca Docker y abre el backend y el frontend en ventanas aparte. Si PowerShell bloquea scripts: `powershell -ExecutionPolicy Bypass -File .\ScriptLanzamiento.ps1`. Avisa y no relanza si los puertos 8080 o 43127 ya están ocupados.

Manual (PowerShell, raíz del repo):
```powershell
docker compose up -d                  # MongoDB local (27018) y Mailpit (8025)
cd backend; .\mvnw.cmd spring-boot:run   # con .env cargado en esta terminal
cd frontend; npm ci; npm start           # npm ci solo si cambia package-lock.json
```

Variables de entorno del backend:
- `ESIBUY_PEPPER`: obligatorio, la aplicación no arranca sin él. Debe ser el mismo con el que se crearon los hashes de la base. El de desarrollo de `.vscode/tasks.json` **no** sirve con el volcado: la tarea "Arrancar todo" no usa el `.env`.
- `MONGODB_URI`: por defecto `mongodb://localhost:27017/ESIBuy`. En el `.env` del equipo apunta a la base local (27018) o a Atlas (URI que termina en `/ESIBuy`).
- `ESIBUY_2FA_CLAVE`: clave AES-256 (Base64, 32 bytes) de los secretos TOTP. Obligatoria en el perfil `prod`. En desarrollo hay una clave de pruebas en `application.properties`.
- `ESIBUY_SMTP_*` y `ESIBUY_URL_FRONTEND`: correo saliente y enlaces. En desarrollo, Mailpit en localhost:1025.
- Perfil de producción: `--spring.profiles.active=prod` o `SPRING_PROFILES_ACTIVE=prod`.

Los secretos (pepper, clave 2FA, credenciales) no van al repositorio ni a los logs ni al chat.

## Base de datos

- Restaurar el volcado en local (pisa lo que haya): `docker exec mongo-esibuy mongorestore --gzip --archive=/dump/esibuy.gz --drop`
- Restaurar en Atlas: `mongorestore --uri="$env:MONGODB_URI" --archive=db\esibuy.gz --gzip` (requiere MongoDB Database Tools, instalado en `C:\Program Files\MongoDB\Tools\100\bin`; hay que añadirlo al `PATH` de la terminal o abrir una nueva). Atlas ya tiene la base `ESIBuy` con 14 colecciones y 155 documentos tras la restauración de prueba.
- Base limpia (esquema, validadores e índices, sin usuarios): `mongosh "mongodb://localhost:27018/ESIBuy" --file backend/src/test/resources/mongo/init-esibuy.js`.
  **Borra las colecciones existentes.** Solo sobre bases nuevas o de prueba.
- Para bases existentes usar las migraciones idempotentes de `backend/scripts_auxiliares/` (`migracion-2fa.js`, `migracion-recuperacion-contrasena.js`, `migracion-pedidos-estado-finalizado.js`, `migracion-pedidos-estados-envio.js`). Utilidades: `ver-usuarios.mongodb.js`, `generador_secret.py`.
- Colecciones principales: `usuarios`, `categorias`, `productos`, `carritos`, `pedidos`, `valoraciones`, `direcciones`, `metodosPago`, `pagos`, `pagosSuscripcion`, `listas`, `favoritos` (formato antiguo, se migra a `listas`), `tokens_recuperacion`, `incidencias`. El esquema se valida con `$jsonSchema`.
- Regla de datos: las tarjetas solo guardan los 4 últimos dígitos (pago ficticio); los tokens de recuperación y los códigos de respaldo solo como hash; los secretos TOTP cifrados.
- Estados de pedido: `PAGADO → EN_PREPARACION → ENVIADO → EN_REPARTO → ENTREGADO → FINALIZADO` (FINALIZADO lo marca el cliente). `CANCELADO` solo desde `PAGADO` o `EN_PREPARACION`.

## Pruebas y calidad

Backend (requiere Docker en marcha, si no los tests de integración se omiten en silencio):
```bash
cd backend && ./mvnw -B clean verify    # ~2507 pruebas, JaCoCo en target/site/jacoco
```
Frontend:
```bash
cd frontend && npm test -- --watch=false && npm run build    # ~251 pruebas
```
Sonar: `export SONAR_TOKEN=<token>` y ejecutar `sonar-scanner` dentro de `backend/` y de `frontend/` (requiere VPN UCLM). Proyectos `2026-g04-backend` y `2026-g04-frontend`.

## Convenciones de código

- **Idioma:** clases, métodos, comentarios y mensajes de dominio en español. Mantener el estilo.
- **Desarrollo guiado por tests (TDD)** y casos de prueba con código `CP-XXX-NN` en el nombre del test. Las clases explican en su comentario inicial qué hacen y qué tests las cubren. Si añades una funcionalidad, añade tests y, si procede, su CP.
- **Backend por capas:** `controlador` (fino, solo recibe DTO y delega) → `servicio` (toda la regla de negocio) → `repositorio` (Spring Data o `MongoTemplate` para operaciones atómicas).
  - Nunca exponer documentos de `modelo` directamente: usar DTOs (`dto/`, sufijos `Solicitud*`, `Respuesta*`, `*DTO`).
  - El usuario nunca llega por parámetro: sale de `Authentication.getName()`.
  - Recursos ajenos se tratan como inexistentes (404).
  - Excepciones de negocio propias en `excepcion/`; `ManejadorExcepciones` las traduce a HTTP (400, 401, 403, 404, 409, 429; 500/503 con `correlationId`).
  - Servicios con `Clock` y `Pausador` inyectados para que los tests controlen el tiempo.
  - Errores de validación por campo con códigos (`OBLIGATORIO`, `FORMATO_INVALIDO`, ...).
- **Seguridad:** no registrar datos sensibles en logs (usar `AuditoriaSeguridad` y `EnmascaradorDatosLog`). Los endpoints están denegados por defecto; cada ruta tiene su rol en `ConfiguracionSeguridad`.
- **Frontend:** componentes standalone (`.ts`, `.html`, `.css`), servicios HTTP junto a las pantallas que los usan, estado con señales. Carga perezosa de pantallas de acceso. Las validaciones del navegador replican las del backend, pero el servidor siempre vuelve a validar. Los guards (`rolGuard`, `portadaGuard`) son solo UX: la autorización real es del backend.
- **API del frontend:** `api.config.ts` apunta a `http://localhost:8080/api`. Peticiones con `withCredentials`; las que modifican datos llevan token CSRF (lo añade `apiInterceptor`). Un 401 fuera de auth cierra la sesión local.
- **Backend y CORS:** solo admite el origen `http://localhost:43127`.

## Seguridad: decisiones que no se deben romper

- Sesión por cookie `HttpOnly`, `Secure`, `SameSite=Lax`, `path=/api`. Nunca identificador de sesión en la URL. Se regenera al iniciar sesión.
- Caducidad: inactividad de 20 min (clientes) o 15 min (vendedores y admins); absoluta 8 h o 6 h. Tras cambiar la contraseña se invalidan sesiones anteriores.
- Contraseñas: Argon2id + pepper (HMAC-SHA256). Política de 12 a 128 caracteres con mayúscula, minúscula, número y especial, normalización NFC, listas de contraseñas comunes y filtradas, consulta a Pwned Passwords (k-anonimato).
- 2FA TOTP obligatorio al crear cuenta (RFC 6238, compatible con Google Authenticator), AES-256-GCM con claves versionadas, un código no reutilizable.
- Límites de fuerza bruta en login, registro, recuperación, restablecimiento y 2FA (`Limitador*`).
- Token CSRF obligatorio en POST, PUT, PATCH y DELETE.
- Cuerpo de petición máximo 16 KB (2 MB en el alta de producto). Jackson rechaza propiedades desconocidas.
- Producción: detrás de un proxy, la IP real se toma de `X-Forwarded-For` solo desde proxies de confianza (`application-prod.properties`).

## Funcionalidades (dónde mirar)

- Registro en dos pasos (secreto TOTP en sesión, luego alta): `ControladorRegistroDosFactores`, `ServicioRegistro`, `AltaDosFactores`.
- Login y 2FA: `ControladorLogin`, `ServicioAutenticacion`, `ControladorSegundoFactorLogin`, `EstablecedorSesion`, `PoliticaSesion`.
- Recuperación de contraseña: `ServicioRecuperacion`, `ServicioRestablecimiento`, correo con `PlantillasCorreo`. Responde igual exista o no la cuenta.
- Catálogo y carrito: `ServicioCatalogo`, `ServicioCarrito` (reserva atómica de stock). Tarea programada que vacía carritos caducados (>24 h).
- Pedidos y pago: `ServicioPago` → `ServicioPedido`; `ServicioPedidoVendedor`, `ServicioSeguimientoPedido`, `CalculadoraEntrega`.
- Valoraciones: `ServicioValoracion` (solo pedido finalizado y del cliente).
- Premium: `ServicioSuscripcion` (4,99 €, descuento premium y productos `soloPremium`).
- Listas y favoritos: `ServicioListas`; favoritos es la lista por defecto.
- Administración: `ServicioGestionUsuarios` (no se borra un vendedor con productos), `ServicioProductoAdmin`, `ServicioCategoria`.

Mapa de API (prefijo `/api`):
- Públicas: `/auth/**`, `/registro/**`, `/public/**`.
- Cliente: `/catalogo`, `/carrito`, `/favoritos`, `/cliente/listas`, `/cliente/direcciones`, `/metodos-pago`, `/pago`, `/pedidos`, `/cliente/suscripcion/premium`.
- Vendedor: `/vendedor/productos`, `/vendedor/pedidos`.
- Admin: `/admin/usuarios`, `/admin/categorias`, `/admin/productos`.
- Sesión y cuenta: `/auth/me`, `/auth/logout`, `/2fa/**`, `/perfil`.

Rutas del frontend: `/` `/login` `/registro` `/recuperar-contrasena` `/restablecer-contrasena` (públicas); `/cliente` `/favoritos` `/listas` `/carrito` `/pagar` `/pedidos` `/direcciones` (cliente/premium); `/perfil` `/cuenta/seguridad` (cualquier sesión); `/perfil/premium` (cliente); `/vendedor/...` (vendedor); `/admin/...` (admin).

## Integración continua

Azure DevOps, `azure-pipelines.yml` en cada repositorio. Se dispara con PR hacia `main` y con push a `release`. Etapas: compilar, pruebas con JaCoCo y análisis Sonar. La etapa de Sonar corre en el agente local `agente-equipo4`, que necesita Docker, VPN UCLM y estar encendido. Guía: `docs/ESIBuy_Guia_Pipeline_CI.docx`.

## Cosas pendientes o a tener en cuenta

- Login: el log del backend muestra `LOGIN_FALLIDO ... motivo=CONTRASENA_INCORRECTA` cuando el hash no coincide. Con pepper incorrecto, la contraseña correcta también falla. El 2FA se comprueba después de la contraseña, así que un fallo de contraseña nunca llega a pedir código.
- El pepper que facilitó el equipo anterior está en el `.env` local de cada miembro. No debe copiarse en el repo, en el chat ni en mensajes sin canal seguro.
- `frontend/README.md` es de una versión antigua del proyecto (solo Home); el estado real está en la guía de traspaso y en el código.
- Problemas ya vistos al configurar el entorno (para no repetirlos):
  - `.env` con comillas en `MONGODB_URI` o con un comando de `mongorestore` pegado: el cargador lo interpreta mal y `docker compose` falla con "key cannot contain a space".
  - `mongorestore` no está en el `PATH` tras instalar MongoDB Database Tools hasta abrir una terminal nueva.
  - `npm start` falla con "Could not find the '@angular/build:dev-server'" si no se han instalado los paquetes: ejecutar `npm install` (o `npm ci`).
  - `npm ci` puede fallar con EPERM si hay un `ng serve` en marcha que bloquea `node_modules`: parar el servidor antes.
  - Si el puerto 8080 está ocupado, ya hay un backend en marcha: identificarlo con `netstat -ano | findstr :8080` antes de arrancar otro.
- Los documentos `.docx` de `docs/` no están convertidos a Markdown; consultarlos directamente si hace falta el detalle de diseño.
