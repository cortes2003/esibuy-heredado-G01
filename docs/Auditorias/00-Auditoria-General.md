# Auditoría general: ESIBuy (proyecto heredado)

Fecha: 2026-11-10 · Detalle: [Backend](01-Auditoria-Backend.md) · [Frontend](02-Auditoria-Frontend.md) · [Seguridad](03-Auditoria-Seguridad.md)

## Alcance y método
Revisión estática del repositorio frente a la documentación añadida en `docs/Información del Proyecto/`: enunciado de la práctica integrada (ISO), requisitos de Seguridad de Sistemas Software (SSS22-P1) y catálogo de patrones. Se ha leído código y configuración; **no se ha ejecutado** la aplicación, los tests, el build, Sonar ni `npm audit`. Se comprobaron directamente: ausencia de `azure-pipelines.yml`/`.github` en git, `docker-compose.yml` sin autenticación de Mongo, `eliminar` solo para administradores, `sonar.exclusions` con plantilla y JaCoCo sin `check`. El resto procede de la lectura de código y está marcado como estimación cuando no hay medición.

## Resumen ejecutivo
El proyecto hereda una base técnica **buena en seguridad de autenticación y arquitectura** (capas limpias, DTOs, Argon2id + pepper, TOTP cifrado, sesión endurecida, ≈1.700 anotaciones de test). Los problemas están en tres frentes:

1. **Funcionalidad que el enunciado pide y no existe:** estadísticas del vendedor, incidencias, recomendaciones, alertas, ofertas con vigencia, preferencias, eliminación de clientes/vendedores.
2. **Seguridad exigida por la asignatura no cubierta:** 3FA real (falta OTP por email; admin sin TOTP obligatorio), MongoDB sin autenticación/TLS, caducidad e historial de contraseñas, CSP/TLS, SAST con IA, AGR ISO 27001 y BP/28.
3. **Evidencias de calidad y proceso ausentes:** matriz HU↔CP, umbral de cobertura 60 %, pipeline versionado, instrucciones de IA, evidencia de TDD fuera de registro.

## Matriz de cumplimiento (requisitos del enunciado)

| Requisito | Estado | Dónde |
|---|---|---|
| RBAC, login, registro, perfil, direcciones, pago | Cumple | Backend / Frontend |
| Búsqueda, filtros, carrito, pedidos, cancelación, seguimiento | Cumple | |
| Valorar solo con compra | Cumple (backend); parcial en UI | F-01 |
| Favoritos y listas | Cumple | |
| CRUD de productos, activar/desactivar | Cumple | |
| Estadísticas del vendedor | **No cumple** | B-01, F-01 |
| Admin: usuarios (crear, modificar, bloquear) | Cumple | |
| Admin: eliminar usuarios | Parcial | B-02 |
| Admin: incidencias; solo lectura sobre vendedores | No cumple / Parcial | B-01, B-09 |
| Premium / Estándar | Cumple | |
| Política de contraseñas | Parcial | S-03 |
| Recuperación de contraseña, sesión | Cumple | |
| HTTPS | Parcial | S-04 |
| 2FA/3FA | **No cumple** (2 de 3 factores) | S-01 |
| Seguridad en BD | **No cumple** | S-02 |
| Datos de pago protegidos | Cumple | |
| Análisis de vulnerabilidades con IA e informe | No cumple | S-05 |
| AGR ISO 27001:2022, BP/28 | No cumple | S-05 |
| TDD ≥50 % | Sin evidencia fuera de registro | B-03 |
| Cobertura >60 % | No medida; sin umbral | B-04, F-02 |
| Matriz de trazabilidad HU↔CP | No cumple | B-03 |
| Duplicación <10 %, complejidad, código no usado | No medido; hay indicios | B-11, B-12, B-17 |
| Uso de patrones | Cumple (documentar) | Informe de backend |
| Especificaciones/skills de IA documentadas | No cumple | F-06 |
| Scrum / Azure DevOps / Git | No verificable desde el repo | |
| Mantenimiento: recomendaciones, alertas, móvil | No cumple / No verificado | |

## Riesgos principales (top 10)

| # | Riesgo | Sev. | Ref. |
|---|---|---|---|
| 1 | Admin y vendedor acceden sin tercer factor; admin puede entrar solo con contraseña | Crítica | S-01 |
| 2 | MongoDB sin autenticación ni TLS, PII en claro | Crítica | S-02 |
| 3 | Funcionalidades obligatorias inexistentes | Crítica | B-01, B-02 |
| 4 | Sin matriz HU↔CP ni CP en tests de dominio | Crítica | B-03 |
| 5 | Sin caducidad/historial de contraseñas | Alta | S-03 |
| 6 | Sin TLS ni CSP | Alta | S-04 |
| 7 | Sin SAST con IA, AGR ni BP/28 | Alta | S-05 |
| 8 | Secreto en `.vscode/tasks.json` y BD versionada | Alta | S-06, S-07 |
| 9 | Sin pipeline, sin umbral de cobertura, Sonar mal configurado | Alta | B-04, F-02 |
| 10 | Cancelación de pedido no atómica | Alta | B-07 |

## Hoja de ruta

1. **Inmediato (días):** rotar el pepper si se reutilizó; revisar `db/esibuy.gz`; `jacoco:check` al 60 %; corregir `sonar.exclusions`; versionar `azure-pipelines.yml`; crear `.github/copilot-instructions.md`; fijar política de atribución de IA.
2. **Seguridad:** TOTP obligatorio en ADMIN/VENDEDOR + OTP por email; Mongo con auth, usuarios mínimos y TLS; caducidad e historial de contraseñas; CSP y demás cabeceras; TLS en el despliegue; CodeQL/Semgrep en CI con informe; AGR y mapeo BP/28.
3. **Funcionalidad:** estadísticas del vendedor, incidencias, eliminación de clientes/vendedores, admin solo lectura, `soloPremium` en pedidos.
4. **Calidad:** matriz HU↔CP y CP en tests de dominio; tests de los 6 controladores y de guard/interceptor; cobertura frontend; refactor de duplicados; lazy loading; cancelación atómica.
5. **Mantenimiento (enunciado):** recomendaciones, alertas de precio/stock, revisión móvil.

## Limitaciones
Sin mediciones reales (cobertura, duplicación, complejidad, Sonar, dependencias). Sin revisar el historial de git ni el contenido de `db/esibuy.gz`. Scrum y Azure DevOps no son verificables desde el código. `_original/` y `.env` no se han leído.
