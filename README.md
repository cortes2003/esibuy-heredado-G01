# ESIBuy

Monorepo: `backend/` (Spring Boot 4.1.1, Java 21) y `frontend/` (Angular 21). Documentación en `docs/`, volcado de BD en `db/`.

## Requisitos
- JDK 21
- Node 22 + npm
- Docker Desktop (abierto antes de empezar)
- MongoDB Database Tools, solo si vas a restaurar el volcado en Atlas (`winget install MongoDB.DatabaseTools`)

## Configuración local: fichero `.env`

El backend necesita variables de entorno que **no se versionan**. Crea un fichero `.env` en la raíz del repo (ya está en `.gitignore`) con este contenido:

```
ESIBUY_PEPPER=<pepper que te facilita el equipo, por canal seguro>
MONGODB_URI=mongodb://localhost:27018/ESIBuy
```

Reglas del fichero:
- Cada variable en una línea, sin comillas, sin espacios alrededor del `=` y sin comandos pegados.
- Una sola línea `MONGODB_URI`. Si usas Atlas, sustitúyela (ver más abajo).
- Docker Compose también lee este fichero: si tiene una línea mal formada, `docker compose` no arranca.

Para cargarlo en una terminal de PowerShell antes de arrancar el backend:

```powershell
Get-Content .env | ForEach-Object { if ($_ -match '^\s*([^#=]+?)\s*=\s*(.*)$') { Set-Item -Path "env:$($matches[1])" -Value $matches[2] } }
```

Spring Boot no lee `.env` por sí solo: la variable solo existe en la terminal donde la cargas.

## Servicios y puertos

| Servicio | URL |
|---|---|
| Frontend | http://localhost:43127 |
| Backend (API) | http://localhost:8080 |
| Correos de prueba (Mailpit) | http://localhost:8025 |
| MongoDB local | `mongodb://localhost:27018/ESIBuy` |

## Arranque desde VS Code
1. Abre la carpeta raíz del repo (`File > Open Folder`).
2. `Ctrl+Shift+P` > **Tasks: Run Task** > **Arrancar todo**. Levanta infraestructura, backend y frontend en terminales separadas.
   También puedes lanzar cada tarea por separado (`1. Infra`, `2. Backend`, `3. Frontend`).
3. Abre http://localhost:43127.

Ten en cuenta que la tarea **Arrancar todo** define su propio `ESIBUY_PEPPER` de desarrollo, que no sirve con el volcado. Para usar tu `.env`, arranca el backend a mano.

## Arranque manual (PowerShell)

Desde la raíz del repo:

```powershell
# 1. Infraestructura (MongoDB local y Mailpit)
docker compose up -d

# 2. Backend, en una terminal con el .env cargado
Get-Content .env | ForEach-Object { if ($_ -match '^\s*([^#=]+?)\s*=\s*(.*)$') { Set-Item -Path "env:$($matches[1])" -Value $matches[2] } }
cd backend
.\mvnw.cmd spring-boot:run

# 3. Frontend, en otra terminal
cd frontend
npm ci      # solo la primera vez o si cambia package-lock.json
npm start
```

Para parar: `Ctrl+C` en las terminales de backend y frontend, y `docker compose down` en la raíz.

## Base de datos

Hay dos opciones.

### Opción A: MongoDB local con el volcado
Con los contenedores levantados:
```powershell
docker exec mongo-esibuy mongorestore --gzip --archive=/dump/esibuy.gz --drop
```
`--drop` borra las colecciones existentes.

### Opción B: MongoDB Atlas
1. Crea un cluster en Atlas (puede ser un proyecto propio dentro de tu organización).
2. Crea un usuario de base de datos con contraseña, y añade tu IP en *Network Access*.
3. Copia la URI (*Connect → Drivers*). Debe terminar en `/ESIBuy`, por ejemplo `mongodb+srv://USUARIO:CONTRASEÑA@cluster.xxxxx.mongodb.net/ESIBuy`.
4. Restaura el volcado (necesitas `mongorestore` de MongoDB Database Tools, en `C:\Program Files\MongoDB\Tools\100\bin` tras instalarlo):
   ```powershell
   mongorestore --uri="$env:MONGODB_URI" --archive=db\esibuy.gz --gzip
   ```
5. Cambia `MONGODB_URI` en el `.env` por esa URI. Recuerda cargarlo de nuevo en la terminal del backend.

La contraseña de Atlas es un secreto: no la pegues en comandos que queden en el historial de la terminal ni en el repositorio.

### Base limpia
Esquema, validadores e índices, sin usuarios:
```powershell
mongosh "mongodb://localhost:27018/ESIBuy" --file backend/src/test/resources/mongo/init-esibuy.js
```
Este script borra las colecciones existentes: úsalo solo en una base nueva o de pruebas.

## Pepper y login (IMPORTANTE)
Los hashes de contraseña del volcado dependen del `ESIBUY_PEPPER` con el que se crearon. Sin el pepper original, el login de las cuentas del volcado falla con `CONTRASENA_INCORRECTA` (el backend lo registra en el log de seguridad), aunque la contraseña sea correcta.

- El valor de desarrollo de las tareas de VS Code **no** es el original.
- Los secretos (pepper y clave 2FA) se piden al equipo que entregó el proyecto, por un canal seguro, y nunca se suben al repositorio.
- Si una cuenta tiene segundo factor, también hace falta `ESIBUY_2FA_CLAVE`.

## Pruebas
```powershell
cd backend
.\mvnw.cmd -B clean verify        # requiere Docker (Testcontainers)

cd ..\frontend
npm test -- --watch=false
npm run build
```

## Sonar
`$env:SONAR_TOKEN="<token>"` y ejecutar `sonar-scanner` dentro de `backend/` y de `frontend/` (requiere VPN UCLM).
Los tokens no están en los `sonar-project.properties`.

## HU-18: tarjetas cifradas

Las nuevas tarjetas requieren `ESIBUY_TARJETAS_ENCRYPTION_KEY` (32 bytes aleatorios en Base64, conservados entre arranques e independientes del pepper). No hay clave predeterminada; sin ella las altas fallan sin persistir. Las tarjetas heredadas requieren volver a registrarse. Configuración, migración manual con simulación, pruebas y límites en [docs/HU-18-tarjetas.md](docs/HU-18-tarjetas.md). No ejecutar la migración sobre Atlas compartido.
