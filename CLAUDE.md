# CLAUDE.md

Instrucciones para Claude Code en este repositorio. Este fichero se versiona y lo comparte todo el equipo.

## Normas del equipo (obligatorias)

- **CLAUDE.md siempre al día:** cada vez que se traigan cambios (pull, fetch o merge) o se suban cambios (push), actualizar este fichero con lo que haya cambiado: estructura, comandos, variables de entorno, pasos de arranque y problemas nuevos. Hacerlo antes de terminar la tarea y subirlo junto al resto de cambios. Nunca incluir secretos (contraseñas, peppers, claves, URIs con credenciales).
- **Ramas de feature:** al crear una rama `feature/xx`, súbela a GitHub inmediatamente (`git push -u origin feature/xx`) para que la vean los compañeros. No dejes ramas de feature solo en local.
- **Sin firma de Claude:** ni los mensajes de commit ni las descripciones de Pull Request terminan con una línea que indique que los ha hecho Claude (nada de "Generated with Claude Code" ni `Co-Authored-By: Claude ...`). Terminan con su contenido normal.
- **Convenciones de ramas:** `main` (entrega), `develop` (integración, en minúscula) y `release`; en GitHub existe además `hotfix`. El trabajo se hace en `feature/*` y se integra mediante Pull Request (las features, a `develop`). Las versiones siguen gitflow: Pull Request de `develop` a `release`, cambio del número de versión en `release`, Pull Request de `release` a `main`, tag anotado `Vx.y.z` sobre el merge en `main` y Pull Request de `main` a `develop`. Se usa la rama fija `release` (mientras exista, Git no permite ramas `release/...`) y las PR se fusionan con *merge commit*, sin squash ni rebase.
- **Versión actual:** 3.0.0 (tag `V3.0.0`, 01-12-2026), en `backend/pom.xml`, `frontend/package.json` y `package-lock.json`, y `frontend/android/app/build.gradle` (`versionName`; `versionCode` 2, que sube en cada versión). `hotfix` no se actualizó con esta versión y va por detrás de `main`.

## Qué es el proyecto

ESIBuy es una plataforma de comercio electrónico (Proyecto Integrado ISO, Equipo 4). Los clientes buscan, compran y valoran productos; los vendedores gestionan su catálogo y sus pedidos; los administradores gestionan usuarios y categorías. Los comentarios del código citan historias de usuario (HU) y casos de prueba (CP-...).

Roles: `CLIENTE`, `PREMIUM` (hereda de CLIENTE), `VENDEDOR`, `ADMIN`. Cada usuario tiene un único rol.

## Estructura del monorepo

- `backend/`: API REST en Spring Boot 4.1.1, Java 21, Maven (`mvnw`). Código en `com.esibuy.esibuy_backend`.
- `frontend/`: SPA Angular 21.2 (standalone, señales, zoneless), TypeScript 5.9, RxJS 7.8, tests con Vitest + jsdom.
- `frontend/android/` y `frontend/capacitor.config.ts`: app Android con Capacitor 8 (HU-11). Guía de la APK release: `frontend/docs/GENERAR_APK_ANDROID.md`.
- `docs/`: guía de traspaso, plan de recuperación de contraseña, historias de usuario y tareas por HU del Sprint 3 (.docx), `Auditorias/` (auditoría general, backend, frontend y seguridad) e `Información del Proyecto/` (enunciado, requisitos y catálogo de patrones). Ver «Mantenimiento (Sprint 3)».
- `scripts/`: `generar-certificados-locales.sh` (HU-16). `backend/scripts_auxiliares/`: migraciones y utilidades de base de datos.
- `ScriptLanzamiento.ps1`: arranque de todo el entorno. `README.md`: guía de arranque.
- `analisis-seguridad-esibuy/` y `.agents/skills/esibuy-security-tutor/`: análisis de seguridad (documentación).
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

Configuración local en `.env` (raíz del repo, ignorado por Git). Variables que usa el equipo: `ESIBUY_PEPPER`, `MONGODB_URI`, `ESIBUY_DNI_CLAVE`, `ESIBUY_TARJETAS_ENCRYPTION_KEY`, `ESIBUY_CONTACTOS_PAGO_ENCRYPTION_KEY`, `ESIBUY_CORREO_HOST|PUERTO|TLS|USUARIO|CONTRASENA|REMITENTE` (envío real de correo) y `ESIBUY_SSL_PASSWORD` / `ESIBUY_SSL_KEY_STORE` (HTTPS). Docker Compose también lo lee: una línea mal formada impide arrancar `docker compose`. Reglas: sin comillas, sin espacios alrededor de `=`, sin comandos pegados.

Cargarlo en PowerShell antes de arrancar el backend (Spring Boot no lee `.env` por sí solo):
```powershell
Get-Content .env | ForEach-Object { if ($_ -match '^\s*([^#=]+?)\s*=\s*(.*)$') { Set-Item -Path "env:$($matches[1])" -Value $matches[2] } }
```

Todo de una vez (PowerShell, raíz del repo): `.\ScriptLanzamiento.ps1` carga el `.env`, arranca Docker, espera a que MongoDB responda a un `ping` dentro del contenedor y aplica a la base local (dentro del contenedor, nunca a Atlas) las migraciones idempotentes de `EN_REVISION` y de los factores de la HU-14 (`migracion-factores-hu14.js`); si una falla, avisa y sigue. Abre el backend y el frontend en ventanas aparte. Si PowerShell bloquea scripts: `powershell -ExecutionPolicy Bypass -File .\ScriptLanzamiento.ps1`. Avisa y no relanza si los puertos 8080 o 43127 ya están ocupados. Con `-Https` arranca en modo HTTPS (backend en 8443, frontend en https://localhost:43127); requiere la preparación de la sección «HU-16». Con `-Android` compila e instala la app en el móvil (sección «HU-11»).

Manual (PowerShell, raíz del repo):
```powershell
docker compose up -d                  # MongoDB local (27018) y Mailpit (8025)
cd backend; .\mvnw.cmd spring-boot:run   # con .env cargado en esta terminal
cd frontend; npm ci; npm start           # npm ci solo si cambia package-lock.json
```

Variables de entorno del backend:
- `ESIBUY_PEPPER`: obligatorio, la aplicación no arranca sin él. Debe ser el mismo con el que se crearon los hashes de la base. El de desarrollo de `.vscode/tasks.json` **no** sirve con datos creados con otro pepper.
- `ESIBUY_DNI_CLAVE`: obligatorio (HU-12), Base64 de 32 bytes. Sin valor por defecto: sin él el backend no arranca. La tarea de VS Code no la define ni carga el `.env`, así que «2. Backend» y «Arrancar todo» solo funcionan si la variable ya está en el entorno.
- `ESIBUY_TARJETAS_ENCRYPTION_KEY` y `ESIBUY_CONTACTOS_PAGO_ENCRYPTION_KEY`: necesarias para dar de alta métodos de pago (HU-17 y HU-18).
- `MONGODB_URI`: por defecto `mongodb://localhost:27017/ESIBuy`. En el `.env` del equipo apunta a la base local (27018) o a Atlas (URI que termina en `/ESIBuy`).
- `ESIBUY_2FA_CLAVE`: clave AES-256 (Base64, 32 bytes) de los secretos TOTP. Obligatoria en el perfil `prod`. En desarrollo hay una clave de pruebas en `application.properties`.
- Correo saliente: en desarrollo, Mailpit en localhost:1025 por defecto (se puede cambiar con `ESIBUY_CORREO_*`). En el perfil `prod`: `ESIBUY_SMTP_*` y `ESIBUY_URL_FRONTEND`.
- Perfil de producción: `--spring.profiles.active=prod` o `SPRING_PROFILES_ACTIVE=prod`.

Los secretos (pepper, clave 2FA, credenciales) no van al repositorio ni a los logs ni al chat.

## Base de datos

- El repositorio ya no incluye volcado de datos ni material original del equipo anterior: las carpetas `db/` y `_original/` se eliminaron (siguen en el historial de Git, así que lo que contenían no deja de estar expuesto por borrarlas). Una base local nueva se crea con el script de base limpia. Atlas conserva la base `ESIBuy` restaurada antes de la eliminación.
- Base limpia (esquema, validadores e índices, sin usuarios): `mongosh "mongodb://localhost:27018/ESIBuy" --file backend/src/test/resources/mongo/init-esibuy.js`.
  **Borra las colecciones existentes.** Solo sobre bases nuevas o de prueba.
- Para bases existentes usar las migraciones idempotentes de `backend/scripts_auxiliares/`: `migracion-2fa.js`, `migracion-recuperacion-contrasena.js`, `migracion-pedidos-estado-finalizado.js`, `migracion-pedidos-estados-envio.js`, `migracion-categorias-favoritas.js`, `migracion-estado-en-revision.js`, `migracion-factores-hu14.js`, `migracion-alertas.js`, `migracion-alertas-bajada-precio.js`, `migracion-recomendaciones.js` y `migracion-tarjetas-hu18.js` (las dos últimas simulan por defecto). Cada script se lanza con `mongosh` sobre la base indicada. Utilidades: `ver-usuarios.mongodb.js`, `generador_secret.py`. La migración de DNI antiguos ya no existe (ver HU-12).
- Colecciones principales: `usuarios`, `categorias`, `productos`, `carritos`, `pedidos`, `valoraciones`, `direcciones`, `metodosPago`, `pagos`, `pagosSuscripcion`, `alertas`, `busquedasCliente`, `listas`, `favoritos` (formato antiguo, se migra a `listas`), `tokens_recuperacion`, `incidencias`. El esquema se valida con `$jsonSchema`.
- Regla de datos: el número completo de la tarjeta se guarda protegido (cifrado) en la base de datos, nunca en texto plano. Se trabaja con el número enmascarado (xxxx xxxx xxxx xxxx) y el cliente solo ve los 4 últimos dígitos (**** **** **** xxxx). Cada tarjeta tiene un identificador único que usan pagos y pedidos; un pedido nunca se asocia a una tarjeta por sus 4 últimos dígitos (pueden coincidir). Pago ficticio. Los tokens de recuperación y los códigos de respaldo solo como hash; los secretos TOTP cifrados.
- Estados de usuario (`EstadoUsuario`): `ACTIVO`, `DESACTIVADO` (alta pendiente de activar), `BLOQUEADO` y `EN_REVISION` (HU-13). El validador de `usuarios` los admite los cuatro; en una base existente sin `EN_REVISION` hay que ejecutar `migracion-estado-en-revision.js` (no toca documentos). Ninguna acción de la aplicación pasa una cuenta a `EN_REVISION` todavía: se fija a mano (mongosh) o en una HU futura. La gestión de usuarios del admin no la bloquea ni desbloquea.
- Estados de pedido: `PAGADO → EN_PREPARACION → ENVIADO → EN_REPARTO → ENTREGADO → FINALIZADO` (FINALIZADO lo marca el cliente). `CANCELADO` solo desde `PAGADO` o `EN_PREPARACION`.

## Pruebas y calidad

Backend (requiere Docker en marcha, si no los tests de integración se omiten en silencio):
```bash
cd backend && ./mvnw -B clean verify    # 3543 pruebas (30-11-2026), JaCoCo en target/site/jacoco. Requiere ESIBUY_DNI_CLAVE (ver «HU-14»)
```
Frontend:
```bash
cd frontend && npm test -- --watch=false && npm run build    # 513 pruebas (30-11-2026). El build avisa de que el bundle inicial (~815 kB) supera el presupuesto de 500 kB
```
Sonar: definir `SONAR_TOKEN` y ejecutar `sonar-scanner` dentro de `backend/` (antes `mvnw clean verify`, para las clases y la cobertura) y de `frontend/`. Requiere VPN UCLM. Servidor `http://seralu4.esi.uclm.es:1521`, proyectos `2026-g04-backend` y `2026-g04-frontend` (somos el grupo 04: no cambiar a otro).

Estado del análisis del 30-11-2026 (`feature/calidad-sonar`): **Quality Gate en verde en los dos proyectos, 0 incidencias y 0 security hotspots**; mantenerlo así. Cobertura backend 94,4 % (objetivo del equipo: 93 % o más; el código nuevo debe traer tests para no bajar); el frontend marca 0 % porque no se le pasa informe de cobertura. Duplicidad: backend 0,2 % (objetivo ≤ 0,25 %) y frontend 1,2 % (objetivo ≤ 1,3 %). `docs/issues-backend.md` y `docs/issues-frontend.md` recogen las incidencias que había, por qué salían y cómo evitarlas.

Estas cifras solo valen para `feature/calidad-sonar` mientras no se fusione en `develop`: Sonar muestra la última rama analizada, sea cual sea. Analizar `develop` sin esos cambios da cobertura backend 91,3 %, duplicidad backend 0,5 % y frontend 1,4 % (medido el 30-11-2026).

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
- **No duplicar:** antes de copiar un bloque, reutilizar o extraer. Ya compartidos: `compartido/panel-filtros` (categorías y filtros de los catálogos de cliente y admin), `servicio/ValidacionAlta` (contraseña y dominio del email en las altas) y `seguridad/ParametrosCodigo` (gestores de códigos del 3FA).
- **Frontend:** componentes standalone (`.ts`, `.html`, `.css`), servicios HTTP junto a las pantallas que los usan, estado con señales. Carga perezosa de pantallas de acceso. Las validaciones del navegador replican las del backend, pero el servidor siempre vuelve a validar. Los guards (`rolGuard`, `portadaGuard`) son solo UX: la autorización real es del backend.
- **API del frontend:** `api.config.ts` toma la URL de `src/environments/` (`environment.ts`: `http://localhost:8080`; `environment.https.ts`: `https://localhost:8443`; `environment.android.ts`: URL de relleno, ver «HU-11»). Peticiones con `withCredentials`; las que modifican datos llevan token CSRF (lo añade `apiInterceptor`). Un 401 fuera de auth cierra la sesión local.
- **Backend y CORS:** `app.cors.allowed-origin` admite varios orígenes separados por comas. Por defecto `http://localhost:43127` y `https://localhost:43127`; con el perfil `https`, `https://localhost:43127` y `https://localhost` (el origen de la app Android).

## Seguridad: decisiones que no se deben romper

- Sesión por cookie `HttpOnly`, `Secure`, `SameSite=Lax`, `path=/api`. Nunca identificador de sesión en la URL. Se regenera al iniciar sesión.
- Caducidad: inactividad de 20 min (clientes) o 15 min (vendedores y admins); absoluta 8 h o 6 h. Tras cambiar la contraseña se invalidan sesiones anteriores. Una sesión abierta también deja de valer en cuanto la cuenta ya no está `ACTIVO` (la desactiva o bloquea un admin, o pasa a revisión): `ValidadorSesionUsuario` lo comprueba en cada petición autenticada (401 y sesión invalidada).
- Contraseñas: Argon2id + pepper (HMAC-SHA256). Política de 12 a 128 caracteres con mayúscula, minúscula, número y especial, normalización NFC, listas de contraseñas comunes y filtradas, consulta a Pwned Passwords (k-anonimato).
- 2FA TOTP (RFC 6238, compatible con Google Authenticator), AES-256-GCM con claves versionadas, un código no reutilizable. **Obligatorio para ADMIN y VENDEDOR** (sin él no hay sesión: configuración forzada en el login); opcional para CLIENTE y PREMIUM, que pueden activarlo y desactivarlo desde `/perfil`.
- 3FA (HU-14): código de 6 cifras de un solo uso enviado por correo, 10 min, guardado solo como HMAC con el pepper, 5 intentos y 3 reenvíos. **Obligatorio para ADMIN y VENDEDOR**; opcional para CLIENTE y PREMIUM. Orden del login: contraseña → TOTP → código del correo.
- Límites de fuerza bruta en login, registro, recuperación, restablecimiento y 2FA (`Limitador*`).
- Token CSRF obligatorio en POST, PUT, PATCH y DELETE.
- Cuerpo de petición máximo 16 KB (2 MB en el alta de producto). Jackson rechaza propiedades desconocidas.
- Producción: detrás de un proxy, la IP real se toma de `X-Forwarded-For` solo desde proxies de confianza (`application-prod.properties`).

## Funcionalidades (dónde mirar)

- Registro (cliente: 2FA y 3FA opcionales; vendedor: obligatorios; el 3FA verifica el correo con un código antes de crear la cuenta): `ControladorRegistroDosFactores`, `ControladorRegistroTercerFactor`, `ServicioRegistro`, `ServicioRegistroTercerFactor`, `AltaDosFactores`. Ver «HU-14».
- Login y 2FA: `ControladorLogin`, `ServicioAutenticacion`, `ControladorSegundoFactorLogin`, `EstablecedorSesion`, `PoliticaSesion`. Reglas de la HU-13 ya implementadas:
  - Usuario y contraseña se comprueban en el primer paso; el error es genérico (401 «Credenciales invalidas») y no revela si la cuenta existe. `DESACTIVADO` y `BLOQUEADO` también reciben el rechazo genérico.
  - `EN_REVISION` con la contraseña **correcta**: 403 `{"codigo":"CUENTA_EN_REVISION","mensaje":...}` (`CuentaEnRevisionException`), sin sesión ni desafío 2FA, sin sumar fallo al limitador y con el evento de auditoría `LOGIN_CUENTA_EN_REVISION`. Con la contraseña incorrecta, el rechazo genérico de siempre (suma fallo). El frontend no reintenta ese 403 como si fuera un token CSRF caducado (`auth.service.ts`) y muestra el aviso `.aviso-revision` en `login`.
  - Código 2FA incorrecto: 400 con `errores.codigo=[CODIGO_INCORRECTO]` y se mantiene el paso. El quinto código incorrecto (`esibuy.dosfactores.max-intentos-desafio`) descarta el desafío y responde 401, como un desafío no vigente: el frontend vuelve al inicio del login («Se han agotado los intentos o la verificación ha caducado»).
  - Con el 2FA activo la contraseña sola no da sesión autenticada: solo hay un desafío pendiente en una sesión anónima, y únicamente un código correcto crea la sesión definitiva.
- Recuperación de contraseña: `ServicioRecuperacion`, `ServicioRestablecimiento`, correo con `PlantillasCorreo`. Responde igual exista o no la cuenta.
- Catálogo y carrito: `ServicioCatalogo`, `ServicioCarrito` (reserva atómica de stock). Tarea programada que vacía carritos caducados (>24 h).
- Pedidos y pago: `ServicioPago` → `ServicioPedido`; `ServicioPedidoVendedor`, `ServicioSeguimientoPedido`, `CalculadoraEntrega`.
- Valoraciones: `ServicioValoracion` (solo pedido finalizado y del cliente).
- Premium: `ServicioSuscripcion` (4,99 €, descuento premium y productos `soloPremium`).
- Listas y favoritos: `ServicioListas`; favoritos es la lista por defecto.
- Categorías favoritas del cliente (HU-04, hecha): `ControladorCategoriasFavoritas` y `ServicioCategoriasFavoritas`. Los ids se guardan como ObjectId en `Usuario.categoriasFavoritas` y al eliminar una categoría se retira de las favoritas (`ServicioCategoriaImpl`). En el frontend se gestionan desde «Mi perfil» (`perfil/ver-perfil`, `perfil.service.ts`).
- Administración: `ServicioGestionUsuarios` (no se borra un vendedor con productos), `ServicioProductoAdmin`, `ServicioCategoria`.

Mapa de API (prefijo `/api`):
- Públicas: `/auth/**`, `/registro/**`, `/public/**` (`GET /public/home` y `GET /public/recomendaciones`, HU-19).
- Cliente: `/cliente/alertas` (GET lista y `/{idAlerta}`; PATCH `/{idAlerta}/leida` y `/leidas`; DELETE `/{idAlerta}` y `/leidas`), `/pedidos/{id}/seguimiento`, `/pedidos/{id}/pago` (GET justificante, HU-17), `/catalogo`, `/carrito`, `/favoritos`, `/cliente/listas`, `/cliente/direcciones`, `/metodos-pago`, `/pago`, `/pedidos`, `/cliente/suscripcion/premium`, `/cliente/categorias-favoritas` (GET y PUT, solo CLIENTE y PREMIUM), `POST /cliente/busquedas` y `GET /cliente/recomendaciones` (HU-19, solo CLIENTE y PREMIUM).
- Vendedor: `/vendedor/productos`, `/vendedor/pedidos`, `/vendedor/estadisticas/productos-vendidos` (GET, HU-01), `/vendedor/estadisticas/valoraciones` (GET, HU-02).
- Admin: `/admin/usuarios`, `/admin/categorias`, `/admin/productos`, `/admin/estadisticas` (GET, HU-03).
- Sesión y cuenta: `/auth/me`, `/auth/logout`, `/2fa/**` (incluye `POST /2fa/desactivar`), `/3fa/**` y `GET /factores` (HU-14, factores desde el perfil), `/perfil`. Públicas del login con factores: `POST /auth/2fa/verificar`, `POST /auth/3fa/verificar|reenviar`, `POST /auth/configuracion-factores/**`, `POST /auth/registro/3fa`.

Rutas del frontend: `/` `/login` `/registro` `/recuperar-contrasena` `/restablecer-contrasena` (públicas); `/cliente` `/cliente/productos/:id` `/favoritos` `/listas` `/carrito` `/pagar` `/pedidos` `/direcciones` (cliente/premium); `/perfil` `/perfil/editar` `/cuenta/seguridad` (cualquier sesión); `/perfil/premium` (cliente); `/vendedor/...` (vendedor); `/admin/...` (admin). `/metodos-pago` redirige a `/perfil`.

## Mantenimiento (Sprint 3): historias de usuario y tareas

Documentos en `docs/` (.docx): `HistoriasUsuario_Mantenimiento.docx` (HU-01 a HU-19, con prioridad, estimación, valor, dependencias y criterios) y `ESIBuy_Tareas_por_HU_Mantenimiento.docx` (127 tareas definitivas, agrupadas en mantenimiento evolutivo HU-01 a HU-11 y correctivo HU-12 a HU-19). Si cambia una HU, actualizar también sus tareas.

- Referencia de tarea `TX.Y`: X es el número de la HU e Y el orden de la tarea dentro de esa HU (T1.1 es la primera tarea de la HU-01).
- La antigua HU-12 (valoraciones) está descartada y eliminada; la numeración actual va de HU-01 a HU-19.
- Prioridades (1 = la más alta): 1 seguridad (HU-13 login y 2FA, HU-14 registro y 2FA/3FA, HU-16 HTTPS y rendimiento); 2 (HU-05 cajón de notificaciones, HU-12 perfil y DNI, HU-15 dirección, HU-18 tarjetas); 3 (HU-01, HU-02, HU-04, HU-06, HU-07, HU-08, HU-11 APK, HU-17 PayPal y Bizum); 4 (HU-03, HU-09, HU-10, HU-19 recomendaciones).

Decisiones del PO que el código debe respetar:
- Tercer factor (3FA): código de un solo uso enviado por correo (`EnviadorCorreo`), caducidad corta, guardado con hash o cifrado.
- 2FA y 3FA obligatorios para ADMIN y VENDEDOR; opcionales para CLIENTE y PREMIUM (hecho en HU-14).
- Si se agotan los intentos del código 2FA, el usuario vuelve al inicio del login. Un código incorrecto mantiene el paso. (Hecho en HU-13.)
- Se añade el estado `EN_REVISION` a `EstadoUsuario` para la cuenta en revisión. Con contraseña correcta muestra un aviso descriptivo; con contraseña incorrecta, la respuesta sigue siendo genérica. (Hecho en HU-13.)
- El número completo de la tarjeta se guarda cifrado (AES-256-GCM, clave versionada), nunca en texto plano. Pagos y pedidos referencian el id del método de pago, nunca los 4 últimos dígitos.
- El historial de búsquedas (recomendaciones) se conserva 2 días (índice TTL).
- Rendimiento: sin tiempo objetivo numérico; la aplicación y la web deben ser funcionales y rápidas en catálogo, ficha y carrito.

Último número usado a 29-11-2026: `CP-LOG` 118, `CP-REG` 76, `CP-SEG` 45, `CP-3FA` 200, `CP-DIR` 45, `CP-EST` 18, `CP-RCM` 16, `CP-TAR` 16, `CP-PAG` 10, `CP-FAV` 07, `CP-NOT` 05, `CP-INF` 04. Comprobar en el código antes de numerar.

Prefijos de CP (`CP-DIR` ya usado por la HU-15: CP-DIR-01 a CP-DIR-45; los siguientes empiezan en 46): los nuevos son `CP-EST`, `CP-FAV`, `CP-ALE`, `CP-NOT`, `CP-APK`, `CP-PER`, `CP-RCM`, `CP-PAG`, `CP-TAR`, `CP-DIR`, `CP-INF`. Series anteriores: `CP-LOG` (la HU-13 usó CP-LOG-29 a 45), `CP-REG` (la HU-13 usó CP-REG-53, texto de alta pendiente en `registro.html`) y `CP-SEG` (la HU-13 usó CP-SEG-14 a 18; CP-SEG-15 a 18 son la sesión de una cuenta no activa: `ValidadorSesionUsuarioEstadoTest` y `MarcaCredencialesIntegracionMongoTest`). Los tests del flujo de login de la HU-13 están en `LoginFlujoCorreccionesIntegracionMongoTest`, `ServicioAutenticacionCuentaEnRevisionTest`, `ControladorLoginCuentaEnRevisionTest`, `MigracionEstadoEnRevisionMongoTest` y, en el frontend, `login.spec.ts` y `auth.service.spec.ts`. Ya existían `CP-REC` (recuperación de contraseña), así que las recomendaciones usan `CP-RCM`.

## Integración continua

**El pipeline ya no se lanza** (confirmado el 01-12-2026). La guía de traspaso describe uno en Azure DevOps (PR hacia `main` y push a `release`), pero en este repositorio no hay ningún `azure-pipelines.yml`. Las pruebas, el build y Sonar se ejecutan a mano (ver «Pruebas y calidad») antes de publicar una versión.

## Cosas pendientes o a tener en cuenta

- Login: el log del backend muestra `LOGIN_FALLIDO ... motivo=CONTRASENA_INCORRECTA` cuando el hash no coincide. Con pepper incorrecto, la contraseña correcta también falla. El 2FA se comprueba después de la contraseña, así que un fallo de contraseña nunca llega a pedir código.
- El pepper que facilitó el equipo anterior está en el `.env` local de cada miembro. No debe copiarse en el repo, en el chat ni en mensajes sin canal seguro.
- Tests del frontend con peticiones que modifican datos: `apiInterceptor` pide el token CSRF a `AuthService.tokenCsrf()`, así que un `AuthService` simulado debe incluirlo (y `olvidarCsrf`, `sesionCaducada`). La cabecera es la que devuelve el backend, no la cookie `XSRF-TOKEN`. Los focos movidos con `queueMicrotask` se comprueban tras `await Promise.resolve()`.
- La base local de al menos un equipo tiene los DNI sin cifrar (28 de 28 el 29-11-2026). No se ha podido comprobar Atlas. Ver «HU-12».
- Con la VPN de la UCLM conectada, Atlas puede rechazar la conexión (error TLS `alert internal error`), probablemente porque la IP de salida no está en *Network Access*.
- `frontend/README.md` es de una versión antigua del proyecto (solo Home); el estado real está en la guía de traspaso y en el código.
- Problemas ya vistos al configurar el entorno (para no repetirlos):
  - `.env` con comillas en `MONGODB_URI` o con un comando de `mongorestore` pegado: el cargador lo interpreta mal y `docker compose` falla con "key cannot contain a space".
  - `npm start` falla con "Could not find the '@angular/build:dev-server'" si no se han instalado los paquetes: ejecutar `npm install` (o `npm ci`).
  - `npm ci` puede fallar con EPERM si hay un `ng serve` en marcha que bloquea `node_modules`: parar el servidor antes.
  - El cargador de una línea del `.env` (el `Get-Content ... Set-Item` de arriba) **no quita las comillas**: con `ESIBUY_CORREO_PUERTO="587"` Spring recibe el valor con comillas y no arranca (`Failed to bind properties under 'esibuy.correo.puerto'`; fallan a la vez ~340 tests al lanzar `mvnw verify` con ese entorno). `.\ScriptLanzamiento.ps1` sí las quita, igual que `docker compose`. Para arrancar usa el script; para los tests basta no cargar el `.env` (CI no lo tiene) o quitar las comillas.
  - Si el puerto 8080 está ocupado, ya hay un backend en marcha: identificarlo con `netstat -ano | findstr :8080` antes de arrancar otro.
- Los documentos `.docx` de `docs/` no están convertidos a Markdown; consultarlos directamente si hace falta el detalle de diseño.
- Brechas detectadas en el código frente a las HU de mantenimiento (pendientes de implementar):
  - La URL de la API se fija al compilar (`src/environments/`): la app Android solo funciona por USB contra el backend local. Para distribuirla falta un backend HTTPS público y poner su URL en `environment.android.ts` (HU-11).
  - Nada pone una cuenta en `EN_REVISION` (ni el alta ni la administración): el estado y su aviso en el login existen, pero falta el flujo que lo asigna.
  - Cuando se implemente una de estas brechas, retirarla de esta lista.

## HU-18: tarjetas cifradas

Las nuevas tarjetas requieren `ESIBUY_TARJETAS_ENCRYPTION_KEY` (32 bytes aleatorios en Base64, conservados entre arranques e independientes del pepper). No hay clave predeterminada; sin ella las altas fallan sin persistir. Las tarjetas heredadas requieren volver a registrarse. Migración manual con simulación: `backend/scripts_auxiliares/migracion-tarjetas-hu18.js`. No ejecutar la migración sobre Atlas compartido.

## Novedades traídas de `develop` (sincronización previa a la HU-15)

Entraron las HU-01, HU-05, HU-13 (completa), HU-17 y HU-18, más el análisis de seguridad. Ninguna es dependencia de la HU-15.

- **HU-01, estadísticas del vendedor.** `GET /api/vendedor/estadisticas/productos-vendidos` (solo VENDEDOR; el vendedor sale de `Authentication`). `ControladorEstadisticasVendedor` → `ServicioEstadisticasVendedor` → `RepositorioVentasVendedor` (agregación sobre `pedidos`), DTO `EstadisticasProductosVendidosDTO`. Frontend: ruta `vendedor/estadisticas` (`vendedor/estadisticas/estadisticas-vendedor.*` con su servicio). Tests: `ControladorEstadisticasVendedorTest`, `RepositorioVentasVendedorMongoTest`, `EstadisticasVendedorApiIntegracionMongoTest`, `estadisticas-vendedor.spec.ts`.
- **HU-05, cajón de notificaciones (alertas).** Colección `alertas` (`modelo/Alerta`: `idCliente`, `idProducto` como ObjectId, `tipo` ∈ `BAJADA_PRECIO|NUEVO_PRODUCTO|DISPONIBILIDAD`, `mensaje` 1-500 caracteres, `fecha`, `leida`). `GET /api/cliente/alertas` (lista y contador de no leídas) y `GET /api/cliente/alertas/{idAlerta}`, solo CLIENTE y PREMIUM; una alerta ajena o con id inválido es 404. Clases: `ControladorAlertas`, `ServicioAlertas`, `RepositorioAlerta`, `AlertaDTO`/`AlertasDTO`. Migración idempotente `backend/scripts_auxiliares/migracion-alertas.js` (validador `$jsonSchema` e índices `alertas_cliente_fecha` y `alertas_cliente_leida`; hay que lanzarla en bases existentes). Frontend: `cliente/indicador-alertas` (indicador y cajón, con `alertas.service.ts`) integrado en `app.html`. Prefijos de test `CP-ALE` y `CP-NOT`: `AlertaTest`, `ServicioAlertasTest`, `AlertaIntegracionMongoTest`, `AlertasApiIntegracionMongoTest`, `MigracionAlertasMongoTest`, `indicador-alertas.spec.ts`. Desde las HU-06 a HU-10 la aplicación crea alertas y permite marcarlas y borrarlas (ver «Novedades» del 27-11-2026).
- **HU-13, cierre.** Ya está todo lo descrito en «Funcionalidades»: estado `EN_REVISION`, 403 `CUENTA_EN_REVISION`, 2FA con intentos agotados y sesión invalidada si la cuenta deja de estar `ACTIVO`. Migración `backend/scripts_auxiliares/migracion-estado-en-revision.js`, que `ScriptLanzamiento.ps1` aplica ya a la base local (dentro del contenedor `mongo-esibuy`, nunca a Atlas).
- **HU-17, PayPal y Bizum simulados.** `MetodoPagoAltaDTO` ahora lleva `tipo` (`TipoMetodoPago`: `TARJETA|PAYPAL|BIZUM`), `correo` y `telefono` (solo de entrada, ocultos en `toString`). El contacto de PayPal/Bizum se guarda cifrado con `seguridad/CifradorContactosPago` (AES-256-GCM, sobre `v1`, el id del método como AAD; nunca se descifra para listar ni pagar). `ServicioMetodoPago` ramifica por tipo. `GET /api/pedidos/{id}/pago` (`ControladorJustificantePago`, `ServicioJustificantePago`, `JustificantePagoDTO`) devuelve el medio elegido sin datos sensibles. Frontend: `metodos-pago`, `pagar`, `pago-premium`, `mis-pedidos`. Tests: `MetodosPagoHu17Test`, `ServicioJustificantePagoTest`, `ControladorJustificantePagoTest`, `hu17.spec.ts`. Prefijo `CP-PAG`.
- **HU-18, tarjetas cifradas.** `seguridad/CifradorTarjetas` (AES-256-GCM, `v1:nonce:cifrado`, AAD = dominio + versión + id de tarjeta). `MetodoPago.numeroCifrado` y `pendienteRegistro`; `Pago.idMetodoPago` + `Pago.idPedido` y `PagoSuscripcion.idMetodoPago` sustituyen a la asociación por 4 últimos dígitos. Una tarjeta heredada (sin cifrado) se muestra como pendiente y no puede pagar hasta volver a registrarla. No se guarda CVV. Migración manual y con simulación por defecto: `backend/scripts_auxiliares/migracion-tarjetas-hu18.js` (no se ejecuta al arrancar; solo sobre copia local, nunca en Atlas). Prefijo `CP-TAR`.
- **Variables de entorno nuevas (obligatorias para dar de alta métodos de pago).** `ESIBUY_TARJETAS_ENCRYPTION_KEY` (HU-18) y `ESIBUY_CONTACTOS_PAGO_ENCRYPTION_KEY` (HU-17). Cada una es un Base64 de 32 bytes aleatorios, independiente del pepper y de la clave 2FA, sin valor por defecto: sin ellas el backend arranca, pero las altas de tarjeta o de PayPal/Bizum fallan sin persistir. Con un valor mal formado el componente no se construye y el backend no arranca. Añadirlas al `.env` (sin comillas ni espacios alrededor de `=`) y conservarlas: cambiarlas deja ilegible lo ya cifrado.
- **Análisis de seguridad.** `analisis-seguridad-esibuy/` (árboles de ataque, casos de mal uso, pruebas e informe) y la skill `.agents/skills/esibuy-security-tutor/`: documentación, no afectan al código.
- **Problemas nuevos.** `docker ps` vacío con Docker Desktop abierto: los contenedores `mongo-esibuy` y `mailpit` pueden estar parados tras reiniciar; `docker compose up -d` o `.\ScriptLanzamiento.ps1`. El cambio de rama con `docs/HistoriasUsuario_Mantenimiento.docx` modificado en local funciona, pero ese fichero no debe entrar en commits de otras HU.

## Novedades traídas de `develop` el 24-11-2026: HU-19 (recomendaciones)

- **Qué hace.** Home (`/`) muestra hasta 5 productos activos. Visitantes y clientes sin señales: orden por ObjectId descendente (el modelo `Producto` no tiene fecha de alta). Clientes: se suman puntos una vez por señal (`RepositorioRecomendaciones`): producto favorito 50, en lista 40, categoría favorita 30, búsqueda reciente 25, categoría de un favorito 20, de una lista 15 y de un producto comprado 10; desempate por `_id`. Los productos `soloPremium` solo se recomiendan a PREMIUM. Detalle y comprobación manual en la sección «HU-19» de `README.md`.
- **Endpoints.** `GET /api/public/recomendaciones` (pública, nunca lee preferencias), `GET /api/cliente/recomendaciones` y `POST /api/cliente/busquedas` (solo CLIENTE y PREMIUM; el cliente sale de `Authentication`). Clases: `ControladorRecomendaciones`, `ControladorBusquedas`, `ServicioRecomendaciones`, `ServicioHistorialBusquedas`, `RepositorioRecomendaciones`, `RepositorioBusquedaCliente`, `NormalizadorBusqueda`, `SolicitudBusquedaDTO`. `ServicioCatalogo.productosParaRecomendaciones` proyecta los productos y calcula valoraciones solo de los productos elegidos.
- **Historial de búsquedas.** Colección nueva `busquedasCliente` (`_id` determinista por cliente y términos, `idCliente` ObjectId, `terminos` 2-100 caracteres, `fecha`). Se consideran las últimas 20 búsquedas distintas de las últimas 48 h; solo búsquedas explícitas del catálogo de clientes autenticados. Índice TTL `busquedas_ttl_48h` (172800 s) e índice `busquedas_cliente_fecha`.
- **Migración.** `backend/scripts_auxiliares/migracion-recomendaciones.js`: simula por defecto, se aplica con `--eval 'globalThis.HU19_APLICAR=true'`, rechaza índices incompatibles y no borra nada. No se ejecuta al arrancar ni sobre Atlas compartido; `init-esibuy.js` ya crea los índices en bases limpias.
- **Frontend.** `home/recomendaciones/` y `home/recomendaciones.service.ts`; `catalogo.ts` registra la búsqueda; `portadaGuard` (`core/rol.guard.ts`) ya no manda a los clientes a `/cliente`: clientes y visitantes ven Home con recomendaciones, y el vendedor conserva su destino.
- **Tests y prefijo.** `CP-RCM`: `ControladorRecomendacionesTest`, `RecomendacionesMongoTest`, `NormalizadorBusquedaTest`, `recomendaciones.spec.ts`, `home.spec.ts`, `app.spec.ts`, `catalogo.spec.ts`.

## HU-15: correcciones de la dirección de envío (hecha)

Antes, todos los campos de la dirección solo rechazaban `< > { } $`, así que «223» valía como calle, «232333» como ciudad y «mm» como número. Ahora cada campo restringe caracteres y longitud, en el servidor y en el navegador, y el error sale junto al campo.

- **Reglas** (mismas en backend y frontend; el servidor siempre revalida):
  - Calle: letras (con tilde, ñ, ü), cifras, espacios y `. , ' ’ - / º ª`; al menos una letra (`º` y `ª` no cuentan); máximo 100.
  - Ciudad y provincia: letras, espacios y `. , ' ’ -` (sin cifras); al menos una letra; máximo 80. Destinatario: igual; máximo 100.
  - Número: solo cifras, de 1 a 5 (no vale «12B» ni «s/n»; decisión según el criterio literal «solo admite números»). Piso y puerta: opcional; letras, cifras, espacios y `. , / - º ª`; máximo 30.
  - Código postal: obligatorio, español 01000-52999.
- **Backend:** `servicio/ValidadorDireccion` (reglas y códigos por campo), invocado desde `ServicioDireccion.crear/modificar` antes de tocar la base. `SolicitudDireccionDTO` ya no lleva anotaciones de Bean Validation: los errores salen como `{"errores": {campo: [códigos]}}` con `DatosDireccionInvalidosException` (hereda de `DatosInvalidosException`, 400). Códigos nuevos en `CodigoError`: `SIN_LETRAS` y `SOLO_NUMEROS`; se reutilizan `OBLIGATORIO`, `FORMATO_INVALIDO` y `LONGITUD_EXCESIVA`. `ErroresValidacion.lanzarSiHay(fábrica)` admite excepciones distintas a las de registro. `ServicioPedido.validarDireccion` (dirección escrita a mano al pagar) aplica ahora `ValidadorDireccion.esCalleValida/esNombreValido` y devuelve `PedidoInvalidoException` con `MENSAJE_CALLE_NO_VALIDA` o `MENSAJE_CIUDAD_NO_VALIDA`. Un cuerpo sin el booleano `predeterminada` sigue dando 400 de Jackson (comportamiento previo; el formulario siempre lo envía).
- **Frontend:** `direcciones/reglas-direccion.ts` (`codigoError`, `validadoresDe`, `mensajeCampo`: un único mensaje por código, sirve para el navegador y para el servidor). Lo usan `formulario-direccion` (alta y edición, con los errores del servidor por campo que se quitan al cambiar el campo) y la dirección manual de `cliente/pagar`.
- **Tests (CP-DIR-01 a 45):** `ValidadorDireccionTest` (01-08, 11-15), `ServicioDireccionTest` (09-10), `ControladorDireccionTest` (16-18), `reglas-direccion.spec.ts` (19-25), `formulario-direccion.spec.ts` (26-30), `pagar-direccion.spec.ts` (31-32), `DireccionesApiIntegracionMongoTest` (33-36 y 41-45, con MongoDB real: guardado recortado, 400 por campo, edición, ajena 404, CSRF, roles, usuario de la sesión y operadores NoSQL), `ServicioPedidoRealizarTest` (37-40).
- **Sin migración ni cambio de esquema.** Las direcciones ya guardadas con datos que ahora serían inválidos no se tocan: solo fallan al editarlas.

## Novedades traídas de `develop` el 25-11-2026: HU-12 (DNI protegido) y HU-15 integrada

`develop` incorpora la Pull Request #11 (HU-15, ya descrita arriba) y la HU-12, que cierra la brecha del DNI. La brecha «`PerfilDTO` devuelve el DNI completo y se guarda en texto plano» queda retirada de la lista de pendientes.

- **Cifrado del DNI en reposo.** `servicio/CifradorDni` (`@Component`): AES-256-GCM reutilizando `CifradorSecretos` con una única clave (versión 1). El valor cifrado se guarda con prefijo `dni:` y como dato asociado `dni:` + el email de la cuenta (un DNI cifrado no se puede descifrar como si fuera de otro usuario). `cifrar` no recifra lo ya cifrado; `descifrar` deja pasar un DNI antiguo en texto plano (compatibilidad). `configuracion/CifradoDniMongo` (`AbstractMongoEventListener<Usuario>`) cifra `perfil.dni` en `onBeforeSave` y lo descifra en `onAfterConvert` (`PerfilUsuario.establecerDniDescifrado`), así que el resto del código ve siempre el DNI en claro y la base solo guarda el cifrado.
- **Variable nueva `ESIBUY_DNI_CLAVE` (propiedad `esibuy.dni.clave`).** Base64 de 32 bytes aleatorios, independiente del pepper, de la clave 2FA y de las claves de tarjetas y contactos de pago. Obligatoria: si falta o está mal formada, `CifradorDni` no se construye y el backend no arranca («Falta configurar ESIBUY_DNI_CLAVE» / «Clave de DNI invalida»). `application.properties` la toma de la variable y no trae ningún valor; hay que definirla en cada entorno y conservarla (cambiarla deja ilegibles los DNI ya cifrados). Añadirla al `.env` sin comillas ni espacios.
- **Máscara en las respuestas.** `dto/DniProtegido.enmascarar` deja visibles como mucho los 3 últimos caracteres (`*****678`). `PerfilDTO` y `UsuarioDTO` (listado de administración) ya no exponen el DNI completo. En el formulario de edición de usuarios del admin el campo DNI se muestra vacío: si se deja vacío se conserva el anterior.
- **Formato del DNI.** `servicio/ReglasCampos.validarDni` (8 cifras y una letra, `FORMATO_INVALIDO`; máximo `LONGITUD_MAXIMA_CAMPO_TEXTO`; `OBLIGATORIO` si falta), `validarDniOCif` (vendedores: DNI o CIF, `^[ABCDEFGHJNPQRSUVW][0-9]{7}[0-9A-J]$`) y `validarDniOpcional`. `ServicioRegistro` valida DNI a clientes y DNI o CIF a vendedores; `ServicioGestionUsuarios.modificar` valida el DNI nuevo solo si viene informado (cliente: DNI; vendedor: DNI o CIF). Antes el DNI solo rechazaba `< > { } $`.
- **Migración de DNI antiguos (retirada el 29-11-2026).** Se borraron `configuracion/MigracionDni`, `backend/scripts_auxiliares/migracion-dni-HU12.ps1` y las propiedades `esibuy.dni.migrar` / `esibuy.dni.simulacion`: eran de un solo uso. Un DNI que quede en texto plano se sigue leyendo (`descifrar` lo deja pasar) y se cifra cuando esa cuenta se vuelve a guardar. Si hiciera falta migrar otra base, recuperar ambos ficheros del historial: `git restore --source=655540f -- <ruta>`.
- **Frontend.** `registro/registro-validadores.ts` añade `dniValido(permiteCif)` (clientes: DNI; vendedores: DNI o CIF; `maxlength=9` en `registro.html`) y `registro-mensajes.ts` el mensaje «Introduce un DNI válido: 8 números y una letra.». `admin/user-edit/*` (`user-edit.ts/html/css`) valida el DNI y muestra `errorDni`; `admin.service.ts` ajustado.
- **Tests.** Backend: `CifradorDniTest`, `DniProtegidoTest`, `ProteccionDniDTOTest` (la respuesta del perfil no expone el DNI completo) y `ReglasCamposTest`. En el frontend, ampliados los tests de registro y de edición de usuarios.
- **Impacto en otras HU.** `ServicioRegistro` y `ServicioGestionUsuarios` cambiaron de contexto (validación de DNI): la HU-14 toca ambos al adaptar el alta por rol.

## HU-14: registro y autenticación reforzada, 2FA y 3FA (hecha)

Decisiones: 2FA (TOTP) y 3FA (código por correo) **obligatorios solo para ADMIN y VENDEDOR**; opcionales para CLIENTE y PREMIUM. Un ADMIN o VENDEDOR sin los factores configurados no obtiene sesión: debe configurarlos (T14.5). La regla vive en `servicio/PoliticaFactores` (`exigeSegundoFactor`, `exigeTercerFactor`, `puedeDesactivarFactores`; falla cerrado con rol nulo). Prefijo de CP nuevo: `CP-3FA` (01 a 200); además `CP-SEG-19 a 45`, `CP-LOG-46 a 113` y `CP-REG-54 a 76`. Los siguientes empiezan en `CP-3FA-201`, `CP-SEG-46`, `CP-LOG-114` y `CP-REG-77`.

- **T14.1 (hecha).** `ServicioAutenticacion` devuelve `ResultadoAutenticacion.requiereConfiguracion` cuando el rol exige un factor que la cuenta no tiene activo. `ControladorLogin` responde 200 `{"configuracionRequerida":true,"mensaje":...}` (`RespuestaConfiguracionFactoresRequeridaDTO`) sin sesión ni datos del usuario; auditoría `LOGIN_CONFIGURACION_FACTORES_REQUERIDA`. Solo se revela tras acertar la contraseña de una cuenta ACTIVA. Frontend: `ErrorAutenticacion` de tipo `configuracion` y aviso en `login`. La pantalla para configurarlos llegó con T14.5.
- **T14.2 (hecha): 3FA por correo en el login.** Reutiliza el SMTP existente (Mailpit en desarrollo, `ESIBUY_SMTP_*` en producción) con `NotificadorCorreo` y `PlantillasCorreo.codigoTercerFactor`; sin proveedor ni dependencia nuevos.
  - Modelo: `modelo/TercerFactor` (`activo`, `activadoEn`; sin secretos) en `Usuario.tercerFactor` (`tieneTercerFactorActivo()`); null en cuentas sin él. `ResultadoAutenticacion` gana `requiereTercerFactor`.
  - Código: `servicio/GeneradorCodigoTercerFactor` (6 cifras `SecureRandom`; solo se guarda su HMAC-SHA256 con el pepper y prefijo propio; comparación en tiempo constante). Estado del desafío en la **sesión anónima** (`seguridad/DesafioTercerFactor`, `GestorDesafioTercerFactor`, atributo `esibuy.sesion.desafio3fa`): sin colección nueva ni migración de esquema para los códigos. Iniciar el 3FA borra el desafío 2FA y viceversa.
  - `servicio/ServicioTercerFactor`: `iniciar` (genera, guarda hash, manda correo), `reenviar`, `verificar`. Caduca a los 10 min (`esibuy.tercerfactor.validez`), un solo uso, 5 códigos incorrectos por desafío (`max-intentos`; cuentan juntos aunque se reenvíe) y reenvío como mucho 3 veces (`max-reenvios`) y no antes de 1 min (`espera-reenvio`; 429 con `DemasiadosIntentosDosFactoresException`). Código incorrecto: 400 `errores.codigo=[CODIGO_INCORRECTO]` y se mantiene el paso; el quinto o un desafío ausente/caducado/usado: 401 (vuelta al inicio del login), como en la HU-13.
  - Flujo: contraseña → TOTP (si la cuenta lo tiene) → código del correo → sesión. `ControladorLogin` y `ControladorSegundoFactorLogin` responden `{"requiereTercerFactor":true,"mensaje":...}` (`RespuestaTercerFactorRequeridoDTO`) en vez de dar sesión; la sesión definitiva solo la crea `ControladorTercerFactorLogin` (`POST /api/auth/3fa/verificar` y `POST /api/auth/3fa/reenviar`, públicos con CSRF y con desafío vigente).
  - Auditoría: `LOGIN_TERCER_FACTOR_ENVIADO|CORRECTO|FALLIDO|AGOTADO|REENVIO_LIMITADO|NO_VIGENTE`, nunca con el código. Aviso: `ServicioDosFactores.verificarParaLogin` ya audita `LOGIN_CORRECTO` tras el TOTP aunque falte el 3FA (el login real queda marcado por `LOGIN_TERCER_FACTOR_CORRECTO`).
  - Propiedades nuevas en `application.properties` (sin secretos): `esibuy.tercerfactor.validez=PT10M`, `max-intentos=5`, `espera-reenvio=PT1M`, `max-reenvios=3`. Usa `ESIBUY_PEPPER` (ya obligatorio).
  - Frontend: `AuthService.login` puede devolver `TERCER_FACTOR`; `verificarSegundoFactor` también; nuevos `verificarTercerFactor` y `reenviarTercerFactor`; `login` muestra el paso «Código recibido por correo» con reenvío.
  - Tests: `GeneradorCodigoTercerFactorTest`, `GestorDesafioTercerFactorTest`, `ServicioTercerFactorTest`, `TercerFactorTest`, `PlantillasCorreoTercerFactorTest`, `ServicioAutenticacionTercerFactorTest`, `ServicioAutenticacionFactoresPorRolTest`, `PoliticaFactoresTest`, `ControladorTercerFactorLoginTest`, `ControladorLoginConfiguracionRequeridaTest`; frontend `login.spec.ts` y `auth.service.spec.ts`.
- **T14.3 (hecha): registro por rol.**
  - **Cliente (CLIENTE y PREMIUM):** 2FA y 3FA opcionales. `POST /api/auth/registro` ya no exige `codigoDosFactores` en un cliente: sin él la cuenta nace sin 2FA (`Usuario.dosFactores` null) y la respuesta lleva `codigosRecuperacion` vacío; si lo envía, hace falta el secreto pendiente de `POST /api/auth/registro/2fa` como siempre. `codigoTercerFactor` (nuevo, opcional) activa el 3FA.
  - **Vendedor:** `codigoDosFactores` y `codigoTercerFactor` obligatorios (400 `OBLIGATORIO` por campo, los dos a la vez si faltan). **Admin:** `ServicioGestionUsuarios.crearAdministrador` no cambia; el admin nace sin factores y los configura en su primer login (T14.5).
  - **3FA en el registro (correo verificado antes de crear la cuenta):** `POST /api/auth/registro/3fa` `{"email"}` (`ControladorRegistroTercerFactor`, público con CSRF y dentro del límite por IP del registro) manda un código de 6 cifras al correo con el mismo SMTP. Responde 204 exista o no una cuenta con ese correo. `ServicioRegistroTercerFactor` (`enviar`, `verificar`, `descartar`), `GestorRegistroTercerFactor` y `PendienteRegistroTercerFactor` (sesión, atributo `esibuy.registro.tercerfactor`, solo el hash del código, ligado al correo). Misma política que el login: 10 min, un solo uso, 5 códigos incorrectos (`ACTIVACION_NO_VIGENTE` al quinto), reenvío 3 veces y no antes de 1 min (429). `ControladorAuth` lo comprueba **sin consumirlo** antes de crear la cuenta (un error corregible no obliga a pedir otro código) y lo descarta solo cuando la cuenta ya existe. `ServicioRegistro.registrarCliente(solicitud, pendiente, tercerFactor, contexto)` / `registrarVendedor(solicitud, pendiente, tercerFactor, contexto)` crean la cuenta con `Usuario.tercerFactor` activo; la sobrecarga de tres argumentos de cliente equivale a `tercerFactor=false`.
  - Plantilla `PlantillasCorreo.codigoTercerFactorRegistro`; auditoría `REGISTRO_TERCER_FACTOR_ENVIADO|FALLIDO|LIMITADO` (nunca el código). Nuevo constructor `Usuario(id, email, hash, rol, perfil, dosFactores, tercerFactor)` (cualquiera de los dos puede ser null).
  - **Frontend (`registro`):** un cliente ve dos casillas opcionales (2FA marcada por defecto, se incentiva; 3FA sin marcar); un vendedor ve el aviso de que son obligatorios. Flujo: datos → QR del 2FA (si procede) → código del correo (si procede, con «enviar otro código») → códigos de recuperación (solo si hay 2FA) → confirmación. Sin ningún factor la cuenta se crea directamente.
  - Tests: `ServicioRegistroFactoresPorRolTest` (CP-REG-54 a 62), `ControladorAuthTercerFactorTest` (CP-REG-63 a 67), `registro.spec.ts` (CP-REG-68 a 76), `GestorRegistroTercerFactorTest` (CP-3FA-55 a 61), `ServicioRegistroTercerFactorTest` (CP-3FA-62 a 76), `ControladorRegistroTercerFactorTest` (CP-3FA-77 a 82). Los tests de integración del registro de vendedores usan `RegistroConDosFactoresDePrueba.codigoDelCorreo`, que sustituye en la sesión el hash por el de un código conocido (el real solo llega al buzón). Cambió el contrato antiguo «cliente sin código = OBLIGATORIO» (CP-2FA-463, 464 y 515 ahora se prueban con vendedor o con un cliente sin factores).
- **T14.4 (hecha): migración de cuentas existentes.** `backend/scripts_auxiliares/migracion-factores-hu14.js` (idempotente, patrón de las demás): amplía el validador `$jsonSchema` de `usuarios` con `tercerFactor` (`activo` obligatorio, `activadoEn` obligatorio si está activo, sin campos extra) y **solo informa** de las cuentas ADMIN y VENDEDOR sin 2FA o sin 3FA activos (totales, sin 2FA, sin 3FA y «deberán configurar algún factor en su próximo inicio de sesión»). No cambia documentos, índices ni estados: esas cuentas no quedan bloqueadas, el login les pide configurar los factores que falten (ver T14.1/T14.5). `init-esibuy.js` define la misma propiedad (un test comprueba que la migración deja el mismo validador). `ScriptLanzamiento.ps1` la aplica a la base **local** dentro del contenedor `mongo-esibuy`, igual que la de `EN_REVISION` (nunca a Atlas). En una base existente: `mongosh "mongodb://localhost:27018/ESIBuy" --file backend/scripts_auxiliares/migracion-factores-hu14.js`; para Atlas, solo con copia de seguridad y avisando al equipo. Los documentos sin `tercerFactor` siguen siendo válidos aunque no se ejecute (el validador raíz no cierra propiedades), pero sin migrar no se valida la forma. Test: `MigracionFactoresHu14MongoTest` (CP-3FA-83 a CP-3FA-90, MongoDB real).
- **T14.5 (hecha): configuración forzada de factores y factores en el perfil.**
  - **Login (cambio respecto a T14.1/T14.2):** los factores que la cuenta ya tiene se piden SIEMPRE antes de configurar los que faltan. Con 2FA activo, el login responde `requiereSegundoFactor` aunque falte algo (así configurar el 3FA no sirve para saltarse el TOTP); tras el código correcto, `ControladorSegundoFactorLogin` abre la configuración (`configuracionRequerida`). Sin 2FA y con rol que lo exige, `ControladorLogin` abre la configuración directamente. `ServicioAutenticacion` devuelve las tres marcas a la vez (`requiereSegundoFactor`, `requiereConfiguracion`, `requiereTercerFactor`).
  - **Configuración pendiente:** `seguridad/GestorConfiguracionFactores` + `DesafioConfiguracionFactores` (sesión **anónima**, atributo `esibuy.sesion.configuracion-factores`, caduca con `esibuy.dosfactores.caducidad-activacion`; guarda qué se superó: `segundoFactorSuperado`, `tercerFactorSuperado`). No concede nada: sin contexto de seguridad, `/api/auth/me`, `/api/admin/**`, `/api/factores`, `/api/2fa/**`... responden 401. Iniciarla descarta los desafíos del login anteriores.
  - **`/api/auth/configuracion-factores/**` (`ControladorConfiguracionFactores`, todo POST porque `/api/auth` solo es público en POST; CSRF obligatorio; sin la configuración pendiente, 401):** `estado`, `2fa/activacion` (QR, `ServicioDosFactores.iniciarActivacionVerificada`, sin repetir la contraseña ya comprobada), `2fa/confirmar` `{codigo}` (devuelve los códigos de recuperación una sola vez), `3fa/enviar`, `3fa/reenviar`, `3fa/confirmar` `{codigo}` y `completar`. `ServicioConfiguracionFactores` recarga la cuenta en cada paso (debe seguir ACTIVA), solo deja configurar lo que falta (409 si no) y `completar` comprueba en la base de datos que TODOS los factores obligatorios están activos (409 si no): da la sesión (misma respuesta que un login), o, si la cuenta ya tenía el 3FA y no lo ha superado ahora, manda el código del login y responde `requiereTercerFactor`.
  - **Código del correo para cambios en la cuenta:** `GestorActivacionTercerFactor` (subclase del gestor del login, atributo `esibuy.sesion.activacion3fa`, no invalida una sesión autenticada ni acorta su caducidad) y `ServicioActivacionTercerFactor` (subclase de `ServicioTercerFactor` con la plantilla `codigoTercerFactorCuenta`). **Un código pedido para activar o configurar nunca vale como paso del login** (otro atributo de sesión). `ServicioTercerFactor` es el `@Primary`; `ConfiguracionLogin` define `gestorDesafioTercerFactor` (`@Primary`) y `gestorActivacionTercerFactor`.
  - **Perfil (cuenta de la sesión, nunca un id por parámetro; CSRF):** `GET /api/factores` (`EstadoFactoresDTO`: activos, obligatorios y `puedeDesactivar`), `POST /api/3fa/codigo` `{contrasena}` (manda el código al correo), `POST /api/3fa/activar` `{codigo}`, `POST /api/3fa/desactivar` `{codigo}`, `POST /api/3fa/reenviar` y `POST /api/2fa/desactivar` `{contrasena, codigo}` (`ServicioFactoresCuenta`, `ControladorFactoresCuenta`, `ControladorDosFactores`). **ADMIN y VENDEDOR no pueden desactivar ninguno: 409 desde el servidor, auditado (`TERCER_FACTOR_OPERACION_RECHAZADA`), aunque se llame a la API directamente.** Desactivar marca las credenciales como cambiadas (las demás sesiones dejan de valer), renueva la sesión actual y avisa por correo. Esto **revierte la decisión de la HU de 2FA de que el 2FA «queda fijo»** para CLIENTE y PREMIUM.
  - **Persistencia:** `RepositorioTercerFactor` (`activar`, `desactivar`, atómicos) y `RepositorioDosFactores.desactivar`. Plantillas `tercerFactorActivado`, `tercerFactorDesactivado`, `dosFactoresDesactivado`, `codigoTercerFactorCuenta`.
  - **Frontend:** `login` tiene el paso de configuración forzada (QR de la aplicación → códigos de recuperación → código del correo → entrar) con `AuthService.estadoConfiguracion/iniciarConfiguracionDosFactores/confirmarConfiguracionDosFactores/enviarCodigoConfiguracion/confirmarCodigoConfiguracion/completarConfiguracion` (marcadores `CONFIGURAR` y `TERCER_FACTOR`). `/perfil` incluye la tarjeta `perfil/factores-perfil` («Seguridad de la cuenta»): un cliente ve botones para activar (el 2FA lleva a `/cuenta/seguridad`) y desactivar el 2FA y el código por correo; ADMIN y VENDEDOR ven el estado «obligatorio» y **ningún botón**. `DosFactoresApiService` gana `factores`, `desactivarDosFactores`, `pedirCodigoTercerFactor`, `activarTercerFactor`, `desactivarTercerFactor` y `reenviarCodigoTercerFactor`.
  - **Tests:** backend `ConfiguracionFactoresIntegracionMongoTest` (extremo a extremo con MongoDB real y correos grabados, CP-3FA-179 a 190), `RepositorioTercerFactorIntegracionMongoTest` (91 a 95), `GestoresDeConfiguracionDeFactoresTest` (96 a 99, 103 a 108), `ServicioFactoresCuentaTest` (109 a 124), `ServicioConfiguracionFactoresTest` (129 a 145), `ControladorConfiguracionFactoresTest` (151 a 160), `ControladorFactoresCuentaTest` (166 a 178); frontend `login.spec.ts` (CP-LOG-54, 81 a 90), `auth.service.spec.ts` (CP-LOG-73 a 80) y `factores-perfil.spec.ts` (CP-3FA-191 a 200).
- **T14.6 (hecha): pruebas de autenticación por rol.** `LoginPorRolIntegracionMongoTest` (MongoDB real, CP-LOG-91 a 113): matriz rol (CLIENTE, PREMIUM, VENDEDOR, ADMIN) × 2FA × 3FA con lo que responde el primer paso del login (sesión, `requiereSegundoFactor`, `requiereTercerFactor` o `configuracionRequerida`) y comprobación de que, salvo el login completo, la sesión no da acceso a nada (401). Además: ADMIN sin factores en cuenta DESACTIVADA o BLOQUEADA recibe el rechazo genérico (ni se abre configuración), EN_REVISION recibe su aviso, contraseña incorrecta no delata que el rol exige factores, ADMIN con solo 3FA configura el 2FA y después se le pide su código del correo, y un cliente nunca entra en la configuración forzada.
- **T14.7 (hecha): impedir accesos sin completar los factores.** `AccesoSinFactoresIntegracionMongoTest` (MongoDB real y correos grabados, CP-SEG-23 a 34) ataca el flujo de un ADMIN con los dos factores: solo contraseña, contraseña + TOTP sin código del correo, saltarse el paso de la aplicación llamando directamente a `/api/auth/3fa/**`, saltarse la contraseña, reutilizar el código del correo (vale una vez), usar el código de un inicio de sesión anterior o de otra persona, probar el código correcto tras el quinto fallo, repetir un TOTP ya usado y bloquear la cuenta entre el último factor y el primer acceso (`ValidadorSesionUsuario` invalida la sesión). En todos, `/api/auth/me`, `/api/factores` y `/api/admin/usuarios` responden 401, y al completar el último factor la sesión cambia de identificador. No hizo falta cambiar código de producción. La caducidad de 10 min del código se prueba con reloj controlado (`ServicioTercerFactorTest`, CP-3FA-25 y 26).
- **T14.8 (hecha): protección de secretos y códigos.** `ProteccionDeSecretosTercerFactorTest` (CP-SEG-35 a 41) y `SecretosTercerFactorIntegracionMongoTest` (CP-SEG-42 a 45, MongoDB real con los loggers `com.esibuy` al máximo): el código del correo solo existe en claro en el cuerpo del correo; en la sesión solo hay su HMAC con el pepper (serializado no lo contiene); ningún `toString` de solicitudes, desafíos o pendientes muestra códigos, hashes ni correos; ningún método de auditoría del 3FA tiene parámetro para un código; ni contraseñas, ni el secreto del 2FA, ni los códigos de recuperación, ni los TOTP, ni los códigos del correo aparecen en los logs; ninguna respuesta HTTP lleva el código del correo; y la cuenta guardada solo tiene `tercerFactor.activo` y `activadoEn`. No hizo falta cambiar código de producción. Se compara el código con `MessageDigest.isEqual` (tiempo constante).
- **Cómo ejecutar la suite de pruebas:** hace falta `ESIBUY_DNI_CLAVE` (HU-12). En PowerShell, sin tocar el `.env`: `$b = New-Object byte[] 32; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); $env:ESIBUY_DNI_CLAVE = [Convert]::ToBase64String($b)` y luego `.\mvnw.cmd -B clean verify`. A 30-11-2026 pasan las 3543 pruebas.
- **Migración y arranque:** `ScriptLanzamiento.ps1` aplica `migracion-factores-hu14.js` a la base local. Tras traer la HU-14 a una base existente, los ADMIN y VENDEDOR que no tengan los dos factores verán la configuración forzada en su próximo login (no se les bloquea ni se cambia su estado). No hay variables de entorno nuevas de la HU-14 (usa `ESIBUY_PEPPER` y el SMTP ya existentes; las propiedades `esibuy.tercerfactor.*` tienen valores por defecto).
- **Problema conocido (HU-12).** `ESIBUY_DNI_CLAVE` no tiene valor por defecto ni clave en `src/test/resources`: sin ella fallan cientos de pruebas de integración al arrancar el contexto. Basta una clave Base64 de 32 bytes aleatoria en el entorno del proceso. (Los fallos antiguos de `CategoriasFavoritasIntegracionMongoTest` ya están corregidos.)

## HU-16: HTTPS local

Optativo; el modo HTTP no cambia. Con HTTPS: Angular en `https://localhost:43127` y Spring Boot (perfil `https`, solo `127.0.0.1`) en `https://localhost:8443`, sin proxy ni redirección desde HTTP; CORS y enlaces de los correos usan el frontend HTTPS. Sin filtro por valoración, el catálogo consulta solo las valoraciones de la página.

Una vez por equipo, en **Git Bash** desde la raíz (OpenSSL 3):
```bash
read -r -s -p "Contraseña HTTPS: " ESIBUY_SSL_PASSWORD; echo; export ESIBUY_SSL_PASSWORD
MSYS_NO_PATHCONV=1 MSYS2_ARG_CONV_EXCL='*' bash scripts/generar-certificados-locales.sh
```
- Instalar `.certs/ca.crt` en Windows: Instalar certificado → Usuario actual → «Entidades de certificación raíz de confianza», y reiniciar el navegador. No compartir ni instalar `ca.key` ni `localhost.key`. Si el repositorio está en OneDrive, `.certs/` se sincroniza con la nube: conviene borrar `ca.key` tras generar (solo sirve para firmar certificados nuevos).
- Añadir a `.env`, sin comillas: `ESIBUY_SSL_PASSWORD` (la usada al generar) y `ESIBUY_SSL_KEY_STORE=file:///C:/ruta/al/repo/.certs/esibuy.p12` (barras `/`; los espacios en la ruta funcionan).
- El certificado `localhost` caduca a los 90 días y el script no sobrescribe `.certs/`: para renovar, borrar la carpeta, volver a generar e instalar la CA nueva.

Arranque (con el frontend HTTP parado, comparten el puerto 43127): `.\ScriptLanzamiento.ps1 -Https` (comprueba certificados y variables `ESIBUY_SSL_*`; sin `-Https` arranca HTTP como siempre). A mano:
```powershell
docker compose up -d
cd backend; .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=https"   # con .env cargado
cd frontend; npm run start:https
```
Compilar para HTTPS: `npm run build:https`. Comprobar la API sin instalar la CA: `curl.exe --ssl-no-revoke --cacert .certs\ca.crt https://localhost:8443/api/public/recomendaciones`. Verificado en Windows el 27-11-2026.

Problemas conocidos:
- Con `core.autocrlf=true`, `scripts/generar-certificados-locales.sh` se descarga con CRLF y puede fallar con errores de `\r`: guardarlo con LF o lanzar `tr -d '\r' < scripts/generar-certificados-locales.sh | bash`.
- `docs/HU-16-https-local.md` (enlazado desde `README.md`) no está en el repositorio: pedirlo a quien hizo la HU-16.
- El commit de la HU-16 borró `docs/HU-18-tarjetas.md`, que `README.md` sigue enlazando: confirmar si fue intencionado.

## HU-11: app Android (APK)

La web Angular empaquetada con Capacitor 8 (`appId` `com.esibuy.app`, Android 7 o superior, SDK 36). No se reparte una APK hecha: **cada equipo compila la suya** (debug), porque la app solo confía en la CA local de quien la compila y llama a `https://localhost:8443`, es decir, al backend del propio PC a través del cable USB (`adb reverse`).

Requisitos, además de los de arranque: SDK de Android (`ANDROID_HOME`; por defecto `%LOCALAPPDATA%\Android\Sdk`) con la licencia aceptada, JDK 21 y la preparación HTTPS de la sección «HU-16» (`.certs/` y `ESIBUY_SSL_*`). No hace falta Android Studio.

En el móvil, una vez: pulsar 7 veces «Número de compilación», activar «Depuración por USB», conectar con un cable de datos y aceptar el aviso de depuración.

Arranque (raíz del repo, con Docker Desktop abierto):
```powershell
.\ScriptLanzamiento.ps1 -Android      # implica -Https
```
Arranca Docker y el backend HTTPS, compila la APK, la instala, hace `adb reverse` y la abre. No arranca el frontend web. Sin móvil autorizado genera la APK, avisa y termina con código 1. APK: `frontend/android/app/build/outputs/apk/debug/app-debug.apk`. La primera compilación tarda varios minutos (descarga Gradle y componentes del SDK). Tras desconectar el cable o reiniciar el móvil hay que volver a ejecutarlo (o solo `adb reverse tcp:8443 tcp:8443`).

- **Certificado:** `frontend/android/app/src/debug/res/raw/esibuy_ca.pem` es la CA de quien hizo la HU-11. El script copia `.certs/ca.crt` solo mientras compila y después restaura el fichero. Si se compila a mano (`npm run build:https`, `npx cap sync android`, `.\gradlew.bat assembleDebug` en `frontend/android`), hay que copiarlo antes y **no subir ese cambio**.
- **APK release:** necesita un keystore propio (fuera del repo) y no confía en la CA local, así que no sirve para probar contra el backend local. Ver `frontend/docs/GENERAR_APK_ANDROID.md`.
- **Probado** el 30-11-2026 en un Google Pixel 7a (APK debug): portada con productos, login de cliente con 2FA y 3FA y el uso general de la app.

Problemas conocidos:
- El correo del 3FA con SMTP real puede tardar en llegar; el código caduca a los 10 min.
- El log de la app muestra al arrancar `Error injecting safe area CSS: TypeError`; no se ha visto efecto en pantalla.
- Si Gradle falla por rutas largas o ficheros bloqueados (repo en OneDrive), pausar OneDrive o compilar desde una unidad virtual (`subst`). No ha ocurrido en las pruebas.
- Para depurar la app: `chrome://inspect` en el PC.
- Pruebas del frontend el 30-11-2026: pasan las 513 en `feature/calidad-sonar`, que corrige los 5 fallos de `indicador-alertas.spec.ts` que siguen en `develop`.
- Al cambiar desde una rama con la app Android a otra anterior a la HU-11, `frontend/android/` puede quedar como carpeta sin seguimiento (restos de compilación, sin su `.gitignore`). No incluirla en commits.

## Novedades traídas de `develop` el 27-11-2026: HU-02, 03, 06 a 10, 14 y 16

- **HU-02:** estadísticas de valoraciones del vendedor (`ServicioEstadisticasValoraciones`). `/vendedor/estadisticas` es ahora un selector con las rutas `productos-vendidos` y `valoraciones`.
- **HU-03:** estadísticas de administración (`ControladorEstadisticasAdmin`, `ServicioEstadisticasAdmin`; ruta `/admin/estadisticas`).
- **Alertas (HU-06 a HU-10):** la aplicación ya crea alertas desde la gestión de productos: bajada de precio (`ServicioAlertasBajadaPrecio`, `ServicioDestinatariosBajadaPrecio`), producto nuevo de una categoría favorita (`ServicioAlertasNuevosProductos`) y disponibilidad (`ServicioAlertasDisponibilidad`). En `/api/cliente/alertas` se añaden `PATCH /{idAlerta}/leida`, `PATCH /leidas`, `DELETE /{idAlerta}` y `DELETE /leidas`. Esto sustituye a lo dicho en «HU-05» de que las alertas eran de solo lectura.
- **Migraciones de alertas** (en bases existentes, a mano; `ScriptLanzamiento.ps1` no las aplica): `migracion-alertas.js` y, para una colección ya creada sin los campos de precio, `migracion-alertas-bajada-precio.js` (índice único `alertas_cliente_producto_cambio`).
- **HU-14** y **HU-16:** descritas en sus secciones.

## Limpieza de incidencias de Sonar (30-11-2026)

- **Expresiones regulares.** `NormalizadorBusqueda` y la validación del correo PayPal (`ServicioMetodoPago`) ya no usan repeticiones anidadas: se comprueban por partes. Al añadir validaciones, evitar patrones como `(?:x[...]*)+` (Sonar los marca como bug por desbordamiento de pila). CP-RCM-11 a 13 y CP-PAG-11.
- **Literales y complejidad (back).** Los textos que se repiten 3 veces o más van en una constante (`private static final String`), también los nombres de campo y etapas de las agregaciones de MongoDB. Complejidad cognitiva máxima por método: 15.
- **Resto de reglas (back).** Comentarios: no usar la palabra suelta «todo» (Sonar la toma por una marca TODO) ni terminar líneas de comentario en «;» (las toma por código). Tests: esperar con Awaitility, nunca `Thread.sleep`. `actualizarDatosPersonales` recibe ahora un `PerfilUsuario` con los cambios y `ServicioEstadisticasVendedor` ya no recibe `Clock`.
- **Callbacks de suscripciones (front).** `next` no devuelve promesas: cuerpo de bloque y `void` (o un método `async` privado).
- **Estado del back tras la limpieza:** 0 incidencias, 0 hotspots y Quality Gate en verde.
- **Accesibilidad (front).** Avisos que cambian solos: `aria-live="polite" aria-atomic="true"`, no `role="status"`. Grupos: `<fieldset class="sin-marco">`; diálogos: `<dialog open class="plano">` (reinicios en `styles.css`); texto solo para lectores: `.solo-lectores`. Todo `input` con `autocomplete` declara su `type`. Foto de producto: `[alt]="textoAlternativo(p)"` (una expresión de `alt` que contenga «imagen» dispara Sonar).
