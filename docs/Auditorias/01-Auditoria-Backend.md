# Auditoría de backend: ESIBuy

Fecha: 2026-11-10 · Informes relacionados: [General](00-Auditoria-General.md) · [Frontend](02-Auditoria-Frontend.md) · [Seguridad](03-Auditoria-Seguridad.md)

## Alcance y método
Lectura estática de `backend/` (≈130 clases de producción, 197 ficheros de test) frente al enunciado de la práctica y el catálogo de patrones. No se han ejecutado tests, build, JaCoCo ni Sonar: las cifras de cobertura, duplicación y complejidad son estimaciones por lectura, no mediciones.

`SRC` = `backend/src/main/java/com/esibuy/esibuy_backend`; `TST` = `backend/src/test/java/com/esibuy/esibuy_backend`.

## Hallazgos priorizados

### Críticos
- **B-01 Funcionalidad ausente.** No existen: estadísticas del vendedor (ventas, valoraciones, stock), gestión de incidencias del admin (solo hay colección en `init-esibuy.js`; sin entidad, servicio ni controlador), recomendaciones, alertas de bajada de precio/reposición, ofertas con vigencia (solo `descuento`/`descuentoPremium`) ni preferencias de usuario.
- **B-02 Eliminación de usuarios incompleta.** `ServicioGestionUsuarios.eliminar` (`SRC/servicio/ServicioGestionUsuarios.java:220`) solo permite borrar administradores; clientes y vendedores no se pueden eliminar, y el chequeo de vendedor con productos (l.225) queda como código casi muerto. El requisito pide eliminar usuarios.
- **B-03 Sin trazabilidad HU↔CP.** No existe matriz. 93 de 197 ficheros de test no llevan ningún `CP-`; los CP (890 códigos distintos) son casi todos de seguridad/cuenta (2FA, RST, PWD, REC, LIM...). Carrito, pedidos, catálogo, producto, admin, valoraciones, suscripción y listas no tienen CP.
- **B-04 Calidad sin umbral ni CI.** JaCoCo solo hace `prepare-agent` y `report` (`backend/pom.xml:184,191`), sin `check` del 60 %. `sonar.exclusions` contiene el texto de plantilla (`backend/sonar-project.properties:11`). No hay `azure-pipelines.yml` versionado (comprobado con `git ls-files`) aunque CLAUDE.md lo da por existente.

### Altos
- **B-05 Controladores sin test:** `ControladorGestionUsuarios`, `ControladorListas`, `ControladorDireccion`, `ControladorSuscripcion`, `ControladorProductoAdmin`, `ControladorHome`; `ServicioHome` tampoco. (Comprobado por nombre de clase; puede haber cobertura indirecta en integración.) El RBAC de admin queda sin prueba HTTP.
- **B-06 Integración omitida en silencio.** 22 clases usan `@Testcontainers(disabledWithoutDocker = true)`; sin Docker en el agente de CI la cobertura baja sin aviso.
- **B-07 Cancelación no atómica.** `ServicioPedido.cancelar` (l.162-173) devuelve stock y hace `save` del pedido completo, mientras `ServicioPedidoVendedor.cambiarEstado` usa `findAndModify` condicionado. El vendedor está protegido frente al cliente, pero no al revés: un `save` posterior puede pisar `ENVIADO` con `CANCELADO` y devolver stock de un pedido enviado.
- **B-08 Rendimiento.** `repositorioValoracion.findAll()` en `ServicioCatalogo` (l.66, 107) y `ServicioProductoAdmin` (l.67); paginación del catálogo en memoria (l.81-83); `buscarActivos()` carga todos los productos.
- **B-09 Admin y vendedores.** El requisito pide solo lectura; `modificar` permite cambiar `nombreComercial` y categoría de un vendedor (`ServicioGestionUsuarios.java:159-166`).

### Medios
- **B-10 Lógica en controladores.** `ControladorAuth.registrar`/`tratarErrorDelCodigo` (l.63-97) y `ControladorSegundoFactorLogin.verificar` (l.60-93) orquestan auditoría, descarte de QR y traducción de errores. `ControladorPerfil` importa la entidad `Usuario` (l.17).
- **B-11 Duplicación** (Sonar debe confirmar el 10 %): `esPremium(Authentication)` y `AUTORIDAD_PREMIUM` en 6 controladores (Carrito, Catalogo, Favoritos, Listas, Pago, Pedido); `nombresDeCategorias` (Catalogo, ProductoImpl, ProductoAdmin); `imagenesDe` (Catalogo, Listas, ProductoAdmin); `redondear` (Pedido, PedidoVendedor); validación de email y `DuplicateKeyException` repetidas entre `ServicioGestionUsuarios` y `ServicioRegistro`; validación de campos paralela en `modificar` y `ServicioPerfil.modificarPerfil`.
- **B-12 Complejidad/tamaño.** Métodos largos con muchas ramas: `ServicioGestionUsuarios.modificar` (l.144, ≈63 líneas), `ServicioPedido.realizar` (l.102), `ServicioAutenticacion.autenticar` (l.80), `ServicioPerfil.modificarPerfil` (l.45). Clases grandes: `ManejadorExcepciones` (362), `ServicioGestionUsuarios` (368), `ServicioDosFactores` (330), `ServicioProductoImpl` (315).
- **B-13 Excepciones.** `new ServicioNoDisponibleException(null)` (`AltaDosFactores:87,107`, `ServicioAutenticacion:172`, `ServicioDosFactores:327`) pierde la causa; `catch (RuntimeException)` amplios en esas mismas clases y en `ServicioGestionUsuarios:263`.
- **B-14 Validación inconsistente.** 8 `@Valid` frente a 31 `@RequestBody`; `ControladorGestionUsuarios`, `ControladorProducto.crearProducto` y `ControladorPedido.realizar` no usan `@Valid` (validan en servicio).
- **B-15 Reglas de negocio.** `ServicioPedido.realizar` no comprueba `soloPremium` (se compensa vaciando el carrito en `volverAEstandar`); `eliminarProducto` no mira pedidos pendientes (las líneas guardan nombre y precio, pero no hay baja lógica).
- **B-16 Capas.** Servicios usan `MongoTemplate` directo, incluso en listados (`ServicioGestionUsuarios.buscarPagina`, l.315-335) y no solo en operaciones atómicas; algunos métodos de servicio devuelven entidades (`Usuario`, `Pedido`).

### Bajos
- **B-17 Posible código muerto** (confirmar con Sonar): `PagoSuscripcion.getConcepto`, `Carrito.getUltimaModificacion`, `EstadoPedido.PENDIENTE`; `ServicioHome`/`HomeInfoDTO`/`ContactoDTO` devuelven datos fijos (versión, teléfono ficticio).
- **B-18 Comentarios desactualizados.** `ControladorPedido.java:55` dice "solo si está pagado" pero se permite `PAGADO` y `EN_PREPARACION`; mezcla "HU15.1" y "HU-26".
- **B-19 `.gitignore`:** reglas ambiguas sobre `target` en `src/main` y `src/test`.
- Sin TODO/FIXME, `System.out` ni `printStackTrace`.

## Cobertura funcional frente a requisitos

| Requisito | Estado | Evidencia |
|---|---|---|
| RBAC | Hecho | `SRC/seguridad/ConfiguracionSeguridad.java:52-69`, jerarquía PREMIUM>CLIENTE |
| Registro, perfil, baja | Hecho | `ServicioRegistro`, `ServicioPerfil`, `ServicioBajaCuenta` |
| Direcciones, métodos de pago | Hecho | `ServicioDireccion`, `ServicioMetodoPago` (4 últimos dígitos) |
| Preferencias | No existe | |
| Búsqueda y filtros (categoría, precio, valoración, disponibilidad) | Hecho | `ServicioCatalogo.buscar` |
| Carrito (reserva atómica de stock) | Hecho | `ServicioCarrito`, `TareaCarritosCaducados` |
| Pedidos, cancelación, seguimiento | Hecho (ver B-07) | `ServicioPedido`, `ServicioSeguimientoPedido` |
| Valorar solo con compra | Hecho | `ServicioValoracion` (pedido FINALIZADO, índice único) |
| Favoritos y listas | Hecho | `ServicioListas` |
| CRUD productos, activar/desactivar | Hecho | `ControladorProducto` |
| Ofertas | Parcial | solo descuento en `PrecioProducto` |
| Estadísticas del vendedor | No existe | B-01 |
| Admin: crear, modificar, consultar, bloquear | Hecho | `ControladorGestionUsuarios` |
| Admin: eliminar | Parcial | B-02 |
| Admin: incidencias | No existe | B-01 |
| Admin solo lectura sobre vendedores | Parcial | B-09 |
| Premium / Estándar | Hecho | `ServicioSuscripcion` |
| Recomendaciones, alertas (mantenimiento) | No existe | B-01 |

## Arquitectura y patrones (catálogo de patrones)
Capas respetadas: ningún controlador expone documentos de `modelo`; el usuario sale de `Authentication.getName()`; los recursos ajenos devuelven 404; denegación por defecto.

| Patrón | Dónde |
|---|---|
| Arquitectura en capas / Controlador | `controlador` → `servicio` → `repositorio` |
| Inyección de dependencias | constructor en todos los servicios; `Clock` y `Pausador` inyectados |
| Builder | `PerfilUsuario.builder()`, `Producto.builder()` |
| Strategy | `DiccionarioContrasenasProhibidas`, `EnviadorCorreo`, `LimitadorRecuperacion`, `ComprobadorUsoDireccion` |
| Composite | `DiccionarioContrasenasCompuesto` |
| Facade | `ServicioPago` sobre `ServicioPedido` y métodos de pago |
| State (parcial) | `EstadoPedido` como enum con transiciones; no hay clases por estado |
| Chain of Responsibility | filtros de seguridad (`FiltroCaducidadSesion`, `FiltroCorrelacionId`...) |
| Fabricación pura / Experto | `CalculadoraEntrega`, `Pedido.sePuedeCancelar` |

Interfaces con una sola implementación (`ServicioProducto`/`Impl`, `ServicioCategoria`/`Impl`, `CatalogoAvatares`/`Impl`) sirven para mocks pero no aportan variación. Recomendación: documentar los patrones (el enunciado exige "utilizar patrones") con una tabla patrón→clase→motivo.

## Pruebas
- Unitarios con Mockito; MockMvc (34 ficheros); integración con Testcontainers (22); correo con GreenMail. ≈1.709 anotaciones de test (CLAUDE.md cita ≈2.507 con parametrizados).
- Evidencia de TDD solo para registro (`backend/ResultadosTestsTDD/Registro`); el enunciado pide ≥50 % de funcionalidades con TDD, sin evidencia para el resto.
- Cobertura real no medida (objetivo >60 %).

## Recomendaciones
1. Crear la matriz HU↔CP y añadir CP a los tests de dominio (B-03).
2. `jacoco:check` al 60 %, corregir `sonar.exclusions`, versionar `azure-pipelines.yml` (B-04).
3. Implementar estadísticas, incidencias, eliminación de clientes/vendedores y admin solo lectura (B-01, B-02, B-09).
4. Tests de los 6 controladores sin cobertura (B-05) y aviso de CI cuando se omita integración (B-06).
5. Cancelación atómica con `findAndModify` (B-07); índices/consultas agregadas en catálogo (B-08).
6. Extraer utilidades comunes y mover orquestación de controladores a servicios (B-10, B-11).

## Limitaciones
Sin ejecución; la detección de código muerto y duplicado es heurística y debe contrastarse con Sonar/JaCoCo.
