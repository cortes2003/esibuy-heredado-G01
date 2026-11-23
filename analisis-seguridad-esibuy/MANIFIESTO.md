# Manifiesto del análisis

- **Skill:** esibuy-security-tutor v2.0 (instalada en `.agents/skills/esibuy-security-tutor/`).
- **Proyecto:** ESIBuy, `Proyecto Heredado`, commit `132bfb3`.
- **Fecha:** 2026-11-23.
- **Técnicas:** árboles de ataque (AT), casos de mal uso (MU), casos de uso de seguridad (SUC).
- **Cantidades:** 3 AT, 3 MU, 3 SUC (automático).
- **Alcance:** todo el proyecto (backend y, como superficie, frontend).

## Ficheros
- `01-contexto.md`
- `02-arboles-ataque.md`
- `03-casos-mal-uso.md`
- `04-casos-uso-seguridad.md`
- `05-trazabilidad.csv`
- `06-pruebas.md`
- `07-hallazgos-y-limitaciones.md`

## Garantías y límites
- Análisis estático. No se ha ejecutado código, ni pruebas, ni la aplicación.
- No se ha modificado ningún archivo del proyecto. Los únicos cambios son la carpeta `.agents/skills/` y esta carpeta `analisis-seguridad-esibuy/`, ambas sin commit.
- No se ha leído ni volcado el contenido de `.env` ni de `_original/Credenciales.txt`.
