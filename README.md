# ESIBuy

Monorepo: `backend/` (Spring Boot, Java 21) y `frontend/` (Angular 21). Documentación en `docs/`, volcado de BD en `db/`.

## Requisitos
JDK 21, Node 22 + npm, Docker Desktop (abierto antes de empezar).

## Arranque desde VS Code
1. Abre la carpeta raíz del repo (`File > Open Folder`).
2. `Ctrl+Shift+P` > **Tasks: Run Task** > **Arrancar todo** (levanta infra, backend y frontend en terminales separadas).
   También puedes lanzar cada tarea por separado (`1. Infra`, `2. Backend`, `3. Frontend`).
3. Abre http://localhost:43127.

| Servicio | URL |
|---|---|
| Frontend | http://localhost:43127 |
| Backend (API) | http://localhost:8080 |
| Correos de prueba (Mailpit) | http://localhost:8025 |
| MongoDB | `mongodb://localhost:27018/ESIBuy` |

La primera vez: `cd frontend && npm ci`.

## Arranque manual (terminal)
```bash
docker compose up -d                        # MongoDB (27018) y Mailpit (8025)

cd backend
export ESIBUY_PEPPER=un-secreto-de-desarrollo   # PowerShell: $env:ESIBUY_PEPPER="..."
export MONGODB_URI=mongodb://localhost:27018/ESIBuy
./mvnw spring-boot:run

cd frontend
npm ci && npm start
```

## Base de datos
Restaurar el volcado (pisa lo que haya):
```bash
docker exec mongo-esibuy mongorestore --gzip --archive=/dump/esibuy.gz --drop
```
BD limpia (esquema, validadores e índices, sin usuarios):
```bash
docker exec -i mongo-esibuy mongosh "mongodb://localhost:27017/ESIBuy" < backend/src/test/resources/mongo/init-esibuy.js
```

## Pepper y login (IMPORTANTE)
Los hashes de contraseña y los secretos 2FA del volcado dependen de `ESIBUY_PEPPER` y de la clave 2FA con los que se crearon.
- La clave 2FA de desarrollo ya está en `application.properties`.
- El pepper original **no lo tenemos**: con `un-secreto-de-desarrollo` el login del admin de `_original/Credenciales.txt` da 401.
  Hay que pedirlo al equipo anterior, o regenerar el hash de un usuario en la BD local, o usar una BD limpia y registrar usuarios nuevos.

## Pruebas
```bash
cd backend  && ./mvnw -B clean verify        # requiere Docker (Testcontainers)
cd frontend && npm test -- --watch=false && npm run build
```

## Sonar
`export SONAR_TOKEN=<token>` y ejecutar `sonar-scanner` dentro de `backend/` y de `frontend/` (requiere VPN UCLM).
Los tokens ya no están en los `sonar-project.properties`.
