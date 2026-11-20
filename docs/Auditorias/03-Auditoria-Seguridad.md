# Auditoría de seguridad: ESIBuy

Fecha: 2026-11-10 · Informes relacionados: [General](00-Auditoria-General.md) · [Backend](01-Auditoria-Backend.md) · [Frontend](02-Auditoria-Frontend.md)

## Alcance y método
Revisión estática del código y la configuración frente a los requisitos de `docs/Información del Proyecto/SSS22-P1_SP_-_Requisitos.md` y del enunciado de la práctica. No se ha ejecutado la aplicación, los tests, `npm audit` ni ningún escáner. No se ha leído `_original/` ni `.env`. No se reproduce ningún secreto.

Rutas abreviadas: `BE/` = `backend/src/main/java/com/esibuy/esibuy_backend/`; `RES/` = `backend/src/main/resources/`.

## Resumen
El núcleo de autenticación es sólido (Argon2id + pepper, TOTP cifrado, límites de intentos, sesión endurecida). Las carencias graves están en el **tercer factor y la política por rol**, en la **seguridad de MongoDB**, en **TLS/cabeceras**, en la **caducidad/historial de contraseñas** y en la **documentación y el análisis con IA exigidos** (AGR, BP/28, SAST).

| Estado | Nº de requisitos |
|---|---|
| Cumple | 5 (sesión, hash, límites, pagos, NoSQL) |
| Parcial | 6 |
| No cumple | 5 |

## Estado por requisito

| ID | Requisito | Estado | Severidad |
|---|---|---|---|
| R1 | RBAC mínimo privilegio, denegar por defecto | Parcial | Media |
| R2 | Política de contraseñas | Parcial | Alta |
| R3 | 3FA (pass + TOTP + OTP email), obligatorio admin/vendedor | **No cumple** | **Crítica** |
| R4 | Rate limiting y backoff | Cumple (con límites) | Media |
| R5 | Sesión | Cumple | Baja |
| R6 | HTTPS, cabeceras, CORS, CSRF | Parcial | Alta |
| R7 | Validación, errores genéricos, logs JSON | Parcial | Media |
| R8 | MongoDB (SCRAM, TLS, mínimos privilegios, validadores) | **No cumple** | **Crítica** |
| R9 | Subida de ficheros | Parcial | Media |
| R10 | Secretos, auditoría, RGPD, pagos | Parcial | Alta |
| R11 | SAST con IA, AGR ISO 27001, BP/28, dependencias | **No cumple** | Alta |

## Hallazgos

### Críticos
**S-01 · 3FA no implementado (R3).** No existe OTP por email (10 min, con hash). Hay dos factores (contraseña + TOTP), no tres. El alta de administrador (`SolicitudAltaAdministradorDTO`) no incluye 2FA y el login solo pide segundo paso si el usuario lo tiene activo (`BE/modelo/Usuario.java:87`): **un administrador sin TOTP entra solo con contraseña**. La política por rol (admin y vendedor con 3FA obligatoria) no se aplica a admin. Recomendación: forzar el enrolado TOTP en el primer login de ADMIN y VENDEDOR; añadir OTP por email con hash, caducidad 10 min y límite de 3/hora.

**S-02 · MongoDB sin autenticación ni TLS (R8).** `docker-compose.yml` levanta `mongo:8.0` sin `--auth`, sin usuario root, sin TLS y publica el puerto 27018. La URI por defecto no lleva credenciales (`RES/application.properties:4`). No hay usuarios `appuser`/`migrator` ni SCRAM-SHA-256. Los validadores `$jsonSchema` solo existen en parte (scripts de migración y `init-esibuy.js`). Solo el secreto TOTP está cifrado; DNI, teléfono y direcciones van en claro. Recomendación: autenticación activada, usuarios separados con mínimos privilegios, TLS, un `$jsonSchema` por colección y valorar cifrado de campos para PII.

### Altos
**S-03 · Sin caducidad ni historial de contraseñas (R2).** No hay caducidad a 30 días ni bloqueo de reutilización de las últimas 5 (`Usuario` solo guarda `contrasenaCambiadaEn`).

**S-04 · TLS y cabeceras (R6).** No hay `server.ssl.*` ni terminación TLS documentada; el HSTS (`BE/seguridad/ConfiguracionSeguridad.java:46-47`) solo sirve si hay HTTPS. No hay CSP, `Referrer-Policy` ni `Permissions-Policy`, ni en backend ni en `frontend/src/index.html`. CORS permite `allowedHeaders("*")`.

**S-05 · Sin SAST con IA integrado, ni AGR, ni BP/28 (R11).** El único análisis es SonarQube en servidor interno. No hay CodeQL/Semgrep/Snyk ni pipeline versionado (`git ls-files` no devuelve `azure-pipelines.yml` ni `.github/`, aunque CLAUDE.md lo menciona). No hay documento de AGR ISO 27001:2022 (MARISMA) ni mapeo a CCN-CERT BP/28. El enunciado exige informe de vulnerabilidades (fecha, severidad, corrección, decisión).

**S-06 · Secreto en el repositorio (R10).** `.vscode/tasks.json` (versionado) contiene un valor literal de `ESIBUY_PEPPER`. Si se reutiliza fuera de desarrollo, está comprometido. Además hay una clave AES de desarrollo para 2FA en `application.properties` (la de `prod` sale de variable de entorno: correcto). Recomendación: rotar si hubo reutilización y sacar el valor a `.env`.

**S-07 · Volcado de BD versionado.** `db/esibuy.gz` (≈1,9 MB) está en git. Revisar si contiene datos personales reales o hashes; no se ha inspeccionado.

### Medios
- **S-08 · RBAC (R1).** `/api/auth/**` es `permitAll` entero (`ConfiguracionSeguridad.java:66`): cualquier endpoint futuro bajo esa ruta queda público. Autorización solo por URL; no hay `@PreAuthorize` uniforme como segunda barrera. Faltan tests de propiedad (IDOR) por recurso. No se han revisado uno a uno los controladores.
- **S-09 · Imágenes (R9).** Data URL base64 (JPEG/PNG/WEBP, 1 MB) validada por prefijo declarado, sin comprobar magic numbers (`BE/servicio/ServicioProductoImpl.java:62-66,272-283`). Se guarda en Mongo.
- **S-10 · Logs (R7).** Formato `clave=valor`, no JSON; no hay `logback-spring.xml`. El enmascarado (`EnmascaradorDatosLog`) y el `correlationId` sí existen.
- **S-11 · RGPD (R10).** Hay baja de cuenta con pseudonimización de pedidos (`ServicioBajaCuenta`), pero no exportación de datos, consentimiento ni política de retención. La auditoría va a logs de aplicación, sin almacén inmutable.
- **S-12 · Límites en memoria (R4).** Los contadores se pierden al reiniciar y no se comparten entre instancias. Las alertas son líneas de log. Falta el límite de OTP (no existe OTP).
- **S-13 · Admin modifica vendedores.** El requisito pide solo lectura sobre la información de vendedores; `ServicioGestionUsuarios.modificar` permite cambiar `nombreComercial` y categoría.

### Bajos
- **S-14** `SameSite=Lax` (aceptable; `Strict` sería más estricto).
- **S-15** BouncyCastle 1.80 en `backend/pom.xml`: valorar ≥1.81. Sin OWASP Dependency-Check/Dependabot. Dependencias del frontend sin auditar (`npm audit` no ejecutado).
- **S-16** WebAuthn/FIDO2 no implementado (opcional según requisito).
- **S-17** Mensajes de error del frontend sin caso 429/5xx (ver informe de frontend).

## Aspectos que cumplen (evidencia)
- **Sesión:** cookie HttpOnly/Secure/SameSite=Lax en `/api` (`application.properties:26-30`); rotación con `changeSessionId` (`BE/seguridad/EstablecedorSesion.java:44,68`); invalidación tras cambiar contraseña; inactividad 20/15 min y absoluta 8/6 h (`BE/seguridad/PoliticaSesion.java`).
- **Hash:** Argon2id 64 MB, 3 iteraciones, paralelismo 1, con pepper HMAC-SHA256 (`ConfiguracionContrasena.java`, `CodificadorContrasenaConPepper.java`); hash ficticio para igualar tiempos. Dentro de los rangos del requisito.
- **Política:** 12–128 caracteres, composición, listas comunes, datos personales (`ValidadorContrasena.java`), Pwned Passwords con k-anonimato.
- **TOTP:** AES-256-GCM con claves versionadas, ±1 paso, anti-reutilización, códigos de respaldo con HMAC y comparación en tiempo constante.
- **Rate limiting:** 5 intentos/5 min por IP+usuario, backoff 30 s/2/4/5 min, modo adaptativo a 20 usuarios por IP, 429 con `Retry-After` (`LimitadorIntentosLogin.java`).
- **Pagos:** solo titular, 4 últimos dígitos y caducidad; nunca número completo ni CVV.
- **NoSQL:** `Criteria` tipado, `Pattern.quote` en búsquedas, sin `$where` ni `@Query` concatenado, patrón de texto seguro en DTO.
- **Errores:** `ManejadorExcepciones` con 400/401/403/404/409/429/5xx y `X-Correlation-Id`.
- **Frontend:** sin `innerHTML`/`bypassSecurityTrust`/`localStorage`; CSRF en interceptor.

## Prioridad de corrección
1. S-01, S-02 (críticos).
2. S-03 a S-07 (altos).
3. S-08 a S-13 (medios).
4. S-14 a S-17 (bajos).

## Limitaciones
No verificado: historial de git en busca de secretos, contenido de `db/esibuy.gz`, comportamiento en ejecución, cabeceras reales devueltas, resultados de Sonar, vulnerabilidades de dependencias.
