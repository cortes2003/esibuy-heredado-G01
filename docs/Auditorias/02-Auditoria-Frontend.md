# Auditoría de frontend: ESIBuy

Fecha: 2026-11-10 · Informes relacionados: [General](00-Auditoria-General.md) · [Backend](01-Auditoria-Backend.md) · [Seguridad](03-Auditoria-Seguridad.md)

## Alcance y método
Lectura estática de `frontend/` (Angular 21, standalone, señales, zoneless; ≈19.200 líneas de código y 25 specs). No se ha ejecutado build, tests, `npm audit` ni Lighthouse/axe: contraste, comportamiento móvil y vulnerabilidades de dependencias quedan **sin verificar**.

## Hallazgos priorizados

### Altos
- **F-01 Funcionalidad ausente:** estadísticas del vendedor, incidencias del admin, recomendaciones y alertas de precio/stock (sin pantallas ni servicios). Valoraciones solo desde el pedido finalizado: no hay reseñas por producto ni edición/borrado.
- **F-02 Calidad y CI sin configurar:** sin cobertura (`angular.json` sin `coverage`, sin script ni `@vitest/coverage-v8`); `sonar-project.properties` sin ruta de lcov, por lo que Sonar no verá cobertura; sin `azure-pipelines.yml` versionado; sin ESLint.
- **F-03 Huecos de test:** sin tests unitarios de `rol.guard.ts` ni `api.interceptor.ts` (solo uso indirecto en `auth.service.spec.ts`), ni de pago, métodos de pago, direcciones, listas, perfil, recuperación, 2FA, categorías de admin, `mis-productos`, `crear-producto`. Solo 25 specs.
- **F-04 Sin lazy loading general.** Solo 5 rutas usan `loadComponent` (`app.routes.ts:33-51`); ≈25 pantallas (admin, vendedor, cliente, perfil) van en el bundle inicial (presupuesto 500 kB aviso / 1 MB error). Agrupar admin y vendedor con `loadChildren`.
- **F-05 URL de API fija y duplicada.** `core/api.ts` fija `http://localhost:8080` (HTTP, sin `environment`) y `src/app/api.config.ts` define otra constante con `/api`. Sin configuración por entorno para producción.
- **F-06 Sin instrucciones de IA versionadas.** El enunciado exige especificaciones/skills de uso de Copilot (componentes, usabilidad, tests). No existe `.github/copilot-instructions.md`, skills ni prompts; solo `CLAUDE.md` y un `.vscode/mcp.json` de Angular CLI.

### Medios
- **F-07** `app.config.ts:19,21`: `provideHttpClient` registrado dos veces; la segunda (con `withFetch` y el interceptor) sobreescribe a la primera. Eliminar la línea 19.
- **F-08 Componentes grandes y CSS duplicado.** `registro` ≈1.500 líneas entre ts/html/css (498/497/491); `producto.service.ts` 314; `pagar.ts` 280. `admin-shared.css`, `vendedor-shared.css` y cada componente repiten `.campo`, `.card`, botones; riesgo con el budget de estilos por componente (8/12 kB).
- **F-09 Accesibilidad.** Foco inconsistente (`outline: none` en `:focus`, p. ej. `admin/crear-categoria/crear-categoria.css:27`); modales sin trampa de foco (`user-edit.html:2` con `(click)` sobre `div role="presentation"`); sin `prefers-reduced-motion`; `autofocus` en `anadir-a-lista.html:56` y `mis-listas.html:141`; avatares seleccionables a revisar. Positivo: `lang="es"`, viewport, `aria-*` en 40 de 42 plantillas, `role="dialog"` con `aria-labelledby`, gestión de foco en registro.
- **F-10 Errores.** `mensaje-error.ts` solo contempla 400, 403, 404 y 409; sin mensajes para sin red (0), 429 (límite de intentos) ni 5xx.
- **F-11 Responsive.** Solo 1–4 `@media` por CSS; `registro.css`, `ver-productos-admin.css` y `pago-premium.css` con 1–2. Revisar tablas de admin y vendedor en móvil (el enunciado pide disponibilidad móvil).
- **F-12 Rutas.** Sin comodín `**`/404, sin `canDeactivate` en formularios; sin ruta de detalle de pedido (el seguimiento vive dentro de `mis-pedidos`). Formato descuidado en `app.routes.ts:20,63-64`.
- **F-13 Coherencia de política de IA.** CLAUDE.md pide no firmar commits con Claude, pero el historial incluye `Co-Authored-By: Claude`. Como el enunciado exige *documentar* el uso de IA, hay que fijar una política única y registrar el uso.

### Bajos
- **F-14 Posible código muerto:** `cliente/cliente.*` (selector `app-cliente` sin uso), `sinAdminGuard`, `api.config.ts`.
- **F-15** `home.html:176-177`: `[href]` con `mailto:`/`tel:` de `home-info`; Angular sanea, pero conviene confirmar que el origen es estático.
- **F-16** 83 `.subscribe(` sin `takeUntilDestroyed` (riesgo bajo: HTTP se completa); mezcla `ngModel` (10 plantillas) y formularios reactivos.
- **F-17** Documentar el motivo de los `overrides` de `vite` y `@modelcontextprotocol/sdk` en `package.json`. `frontend/README.md` obsoleto (ya anotado en CLAUDE.md).

## Pantallas frente a requisitos

| Requisito | Estado |
|---|---|
| Login + 2FA, registro, recuperación | Hecho |
| Perfil, direcciones, métodos de pago | Hecho (métodos de pago dentro de perfil) |
| Catálogo con filtros (categoría, precio, valoración, disponibilidad) | Hecho (`catalogo.html:44-67`) |
| Detalle, carrito, pago | Hecho |
| Pedidos, seguimiento, cancelación | Hecho |
| Valoraciones | Parcial |
| Favoritos y listas, Premium | Hecho |
| Vendedor: CRUD, activar/desactivar, pedidos | Hecho |
| Vendedor: estadísticas | **Falta** |
| Admin: usuarios, crear admin, bloquear, eliminar, categorías | Hecho (la eliminación depende del backend, ver B-02) |
| Admin: productos solo lectura | Hecho |
| Admin: incidencias | **Falta** |
| Recomendaciones, alertas | **Falta** |

## Seguridad del frontend
Positivo: sin `innerHTML`, `bypassSecurityTrust*`, `eval`, `localStorage`/`sessionStorage` en código no-test; sesión en cookie HttpOnly con solo `{id,email,nombre,rol,avatar}` en memoria; CSRF centralizado con reintento tras 403 en `core/api.interceptor.ts`; un 401 fuera de auth cierra sesión; tarjeta enmascarada y CVV `type="password"`; `referrer: no-referrer` por el token de recuperación; sin `console.*` ni TODO. Pendiente: CSP y cabeceras (ver [Seguridad](03-Auditoria-Seguridad.md) S-04). Los guards son solo UX (la autorización es del backend).

## Pruebas y dependencias
Vitest con 25 specs (núcleo, registro, login, catálogo, ficha, favoritos, pedidos, seguimiento, carrito, vendedor y admin parciales). Angular `^21.2`, TypeScript `~5.9`, RxJS `~7.8`, `qrcode ^1.5.4`; lockfile presente. Vulnerabilidades: no verificadas.

## Recomendaciones
1. Añadir cobertura (Vitest + lcov) y enlazarla en Sonar; versionar el pipeline (F-02).
2. Tests de guard, interceptor y pantallas críticas (F-03).
3. Lazy loading por rol y `environment` para `API_URL` (F-04, F-05).
4. Crear `.github/copilot-instructions.md` y documentar el uso de IA (F-06, F-13).
5. Implementar estadísticas de vendedor, incidencias, recomendaciones y alertas (F-01).
6. Pasada de accesibilidad con axe/Lighthouse y de móvil (F-09, F-11); cubrir 0/429/5xx (F-10).
7. Dividir `registro` y factorizar el CSS compartido (F-08).

## Limitaciones
Análisis estático; sin medir contraste, rendimiento ni tamaño real del bundle.
