# ESIBuy

Monorepo: `backend/` (Spring Boot, Java 21) y `frontend/` (Angular 21). Guía de traspaso en `docs/`.

## Arranque local
```bash
docker compose up -d                       # MongoDB (27018) y Mailpit (8025)
# Datos: ver db/ (volcado esibuy.gz o backend/src/test/resources/mongo/init-esibuy.js)

cd backend
export ESIBUY_PEPPER=<pepper>              # debe ser el original si se restaura el volcado
export MONGODB_URI=mongodb://localhost:27018/ESIBuy
./mvnw spring-boot:run                     # http://localhost:8080

cd frontend
npm ci && npm start                        # http://localhost:43127
```

## Sonar
`export SONAR_TOKEN=<token>` y ejecutar `sonar-scanner` dentro de `backend/` y de `frontend/` (requiere VPN UCLM).
