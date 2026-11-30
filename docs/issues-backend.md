# Incidencias de SonarQube: backend

## Estado: resuelto (30-11-2026)

Análisis posterior a los arreglos: **0 incidencias, 0 security hotspots, Quality Gate en verde**, cobertura 94,4 %, duplicidad 0,2 %, 3543 pruebas sin fallos. Lo que sigue es el inventario de partida, que sirve de guía para no repetirlas.

Commits: `072a0f7` (expresiones regulares), `4e6411d` (críticas), `73bdb28` y `b261afe` (resto).

Proyecto `2026-g04-backend`, análisis del 30-11-2026 sobre `feature/calidad-sonar`. Abiertas: 102 incidencias y 1 security hotspots. Las líneas son las de ese análisis.

El Quality Gate falla por la fiabilidad (cualquier bug) y por las incidencias críticas: van primero.

| # | Error | Regla | Tipo | Severidad | Casos | Bloquea el gate |
|---|---|---|---|---|---|---|
| 1 | Literal de texto duplicado | `java:S1192` | Code smell | Crítica | 22 | Sí |
| 2 | Complejidad cognitiva demasiado alta | `java:S3776` | Code smell | Crítica | 3 | Sí |
| 3 | Expresión regular con retroceso excesivo (security hotspot) | `java:S5852` | Security hotspot | Crítica | 1 | No |
| 4 | Expresión regular que puede desbordar la pila | `java:S5998` | Bug | Mayor | 2 | Sí |
| 5 | Código comentado (falso positivo) | `java:S125` | Code smell | Mayor | 8 | No |
| 6 | Uso de Thread.sleep() en tests | `java:S2925` | Code smell | Mayor | 6 | No |
| 7 | Demasiados parámetros | `java:S107` | Code smell | Mayor | 3 | No |
| 8 | Campo privado sin usar | `java:S1068` | Code smell | Mayor | 1 | No |
| 9 | Parámetro sin usar | `java:S1172` | Code smell | Mayor | 1 | No |
| 10 | Clase de caracteres que puede abreviarse | `java:S6353` | Code smell | Menor | 9 | No |
| 11 | Uso de un Boolean envoltorio como condición | `java:S5411` | Code smell | Menor | 8 | No |
| 12 | Variable local sin usar | `java:S1481` | Code smell | Menor | 3 | No |
| 13 | Demasiados break/continue en un bucle | `java:S135` | Code smell | Menor | 1 | No |
| 14 | Literal booleano innecesario | `java:S1125` | Code smell | Menor | 1 | No |
| 15 | Import sin usar | `java:S1128` | Code smell | Menor | 1 | No |
| 16 | Comentario TODO pendiente (falso positivo) | `java:S1135` | Code smell | Informativa | 33 | No |

## 1. Literal de texto duplicado (`java:S1192`)

**Dónde** (22):

- `backend/src/main/java/com/esibuy/esibuy_backend/controlador/ManejadorExcepciones.java`: línea 303
- `backend/src/main/java/com/esibuy/esibuy_backend/repositorio/RepositorioRecomendaciones.java`: líneas 44, 44, 52, 81, 90, 125
- `backend/src/main/java/com/esibuy/esibuy_backend/repositorio/RepositorioVentasVendedor.java`: líneas 43, 44, 45, 45, 46, 75, 75
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/PlantillasCorreo.java`: líneas 73, 74, 77
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/ServicioAlertas.java`: línea 45
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/ServicioAlertasBajadaPrecio.java`: líneas 53, 53, 53
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/ValidadorDireccion.java`: línea 62

**Por qué sale:** El mismo texto aparece varias veces (o ya existe una constante para él): un cambio puede quedarse a medias.

**Cómo arreglarlo:** Declarar una constante «private static final String» y usarla en todos los sitios.

## 2. Complejidad cognitiva demasiado alta (`java:S3776`)

**Dónde** (3):

- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/ServicioDestinatariosBajadaPrecio.java`: línea 32
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/ServicioMetodoPago.java`: líneas 70, 119

**Por qué sale:** El método supera la complejidad 15 por la acumulación de condiciones y bucles anidados.

**Cómo arreglarlo:** Extraer bloques a métodos privados con nombre descriptivo y usar retornos tempranos.

## 3. Expresión regular con retroceso excesivo (security hotspot) (`java:S5852`)

**Dónde** (1):

- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/NormalizadorBusqueda.java`: línea 25

**Por qué sale:** El retroceso (backtracking) puede dar un tiempo de ejecución polinómico y permitir una denegación de servicio.

**Cómo arreglarlo:** Reescribir la comprobación sin «.*» alrededor de grupos repetidos, por ejemplo recorriendo la cadena una sola vez.

## 4. Expresión regular que puede desbordar la pila (`java:S5998`)

**Dónde** (2):

- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/NormalizadorBusqueda.java`: línea 25
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/ServicioMetodoPago.java`: línea 128

**Por qué sale:** Una repetición que contiene otra repetición o una alternativa se evalúa de forma recursiva: con una entrada larga puede lanzar StackOverflowError.

**Cómo arreglarlo:** Sustituirla por una expresión sin repeticiones anidadas o comprobar la entrada por partes (separar por «@» y «.», contar cifras con un bucle), con tests de entradas largas.

## 5. Código comentado (falso positivo) (`java:S125`)

**Dónde** (8):

- `backend/src/main/java/com/esibuy/esibuy_backend/controlador/ControladorProducto.java`: línea 97
- `backend/src/main/java/com/esibuy/esibuy_backend/seguridad/DesafioConfiguracionFactores.java`: línea 11
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/PropiedadesDosFactores.java`: línea 18
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/PropiedadesRecuperacion.java`: línea 12
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/ServicioBajaCuenta.java`: línea 123
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/ServicioConfiguracionFactores.java`: línea 38
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/ServicioFactoresCuenta.java`: línea 33
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/ServicioProductoImpl.java`: línea 268

**Por qué sale:** Sonar toma por código algunas líneas de comentarios en prosa que terminan en «;».

**Cómo arreglarlo:** Reescribir la redacción del comentario para que no parezca código.

## 6. Uso de Thread.sleep() en tests (`java:S2925`)

**Dónde** (6):

- `backend/src/test/java/com/esibuy/esibuy_backend/integracion/AccesoSinFactoresIntegracionMongoTest.java`: líneas 168, 248
- `backend/src/test/java/com/esibuy/esibuy_backend/integracion/ConfiguracionFactoresIntegracionMongoTest.java`: líneas 177, 406
- `backend/src/test/java/com/esibuy/esibuy_backend/integracion/LoginPorRolIntegracionMongoTest.java`: línea 336
- `backend/src/test/java/com/esibuy/esibuy_backend/integracion/SecretosTercerFactorIntegracionMongoTest.java`: línea 156

**Por qué sale:** Las esperas fijas hacen los tests lentos e inestables.

**Cómo arreglarlo:** Esperar a una condición (Awaitility) o controlar el tiempo con un reloj o pausador de prueba.

## 7. Demasiados parámetros (`java:S107`)

**Dónde** (3):

- `backend/src/main/java/com/esibuy/esibuy_backend/modelo/PerfilUsuario.java`: línea 100
- `backend/src/main/java/com/esibuy/esibuy_backend/modelo/Usuario.java`: línea 137
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/ServicioTercerFactor.java`: línea 63

**Por qué sale:** Constructores o métodos con más de 7 parámetros son difíciles de leer y de llamar sin equivocarse.

**Cómo arreglarlo:** Agrupar parámetros relacionados en un record o clase, sin cambiar el documento guardado en MongoDB.

## 8. Campo privado sin usar (`java:S1068`)

**Dónde** (1):

- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/ServicioEstadisticasVendedor.java`: línea 21

**Por qué sale:** El campo se asigna pero nunca se lee.

**Cómo arreglarlo:** Eliminarlo y ajustar el constructor y sus tests.

## 9. Parámetro sin usar (`java:S1172`)

**Dónde** (1):

- `backend/src/test/java/com/esibuy/esibuy_backend/integracion/DosFactoresIntegracionMongoTest.java`: línea 205

**Por qué sale:** El método recibe un valor que no utiliza.

**Cómo arreglarlo:** Quitar el parámetro y actualizar las llamadas.

## 10. Clase de caracteres que puede abreviarse (`java:S6353`)

**Dónde** (9):

- `backend/src/main/java/com/esibuy/esibuy_backend/modelo/DosFactores.java`: línea 28
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/CifradorSecretos.java`: línea 36
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/NormalizadorBusqueda.java`: línea 25
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/ReglasCampos.java`: líneas 31, 34
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/ServicioMetodoPago.java`: línea 136
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/ValidadorDireccion.java`: líneas 29, 31, 31

**Por qué sale:** «[0-9]» equivale a «\d», que es más conciso.

**Cómo arreglarlo:** Usar «\\d» en la cadena Java.

## 11. Uso de un Boolean envoltorio como condición (`java:S5411`)

**Dónde** (8):

- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/ServicioConfiguracionFactores.java`: línea 132
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/ServicioDosFactores.java`: líneas 129, 191, 213, 316, 328
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/ServicioFactoresCuenta.java`: líneas 112, 128

**Por qué sale:** Un «Boolean» puede ser null y provocar NullPointerException al usarlo en un «if».

**Cómo arreglarlo:** Usar «Boolean.TRUE.equals(valor)» o devolver un «boolean» primitivo.

## 12. Variable local sin usar (`java:S1481`)

**Dónde** (3):

- `backend/src/main/java/com/esibuy/esibuy_backend/controlador/ControladorSesion.java`: líneas 31, 31, 31

**Por qué sale:** El patrón de record declara variables que luego no se leen.

**Cómo arreglarlo:** Usar el patrón de tipo (o «_») y leer solo lo necesario.

## 13. Demasiados break/continue en un bucle (`java:S135`)

**Dónde** (1):

- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/ServicioDestinatariosBajadaPrecio.java`: línea 51

**Por qué sale:** Varios saltos dificultan seguir el flujo.

**Cómo arreglarlo:** Extraer la condición a un método o filtrar antes de iterar.

## 14. Literal booleano innecesario (`java:S1125`)

**Dónde** (1):

- `backend/src/main/java/com/esibuy/esibuy_backend/repositorio/RepositorioRecomendaciones.java`: línea 116

**Por qué sale:** El operador ternario con «true» como resultado complica la expresión.

**Cómo arreglarlo:** Separar los dos casos en un if o en variables claras.

## 15. Import sin usar (`java:S1128`)

**Dónde** (1):

- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/EnviadorCorreo.java`: línea 3

**Por qué sale:** Se importa una clase que el fichero no utiliza.

**Cómo arreglarlo:** Borrar el import.

## 16. Comentario TODO pendiente (falso positivo) (`java:S1135`)

**Dónde** (33):

- `backend/src/main/java/com/esibuy/esibuy_backend/controlador/ControladorConfiguracionFactores.java`: línea 30
- `backend/src/main/java/com/esibuy/esibuy_backend/controlador/ControladorDosFactores.java`: línea 32
- `backend/src/main/java/com/esibuy/esibuy_backend/controlador/ControladorProducto.java`: línea 46
- `backend/src/main/java/com/esibuy/esibuy_backend/dto/PedidoRecibidoDTO.java`: línea 9
- `backend/src/main/java/com/esibuy/esibuy_backend/seguridad/ConfiguracionSeguridad.java`: línea 28
- `backend/src/main/java/com/esibuy/esibuy_backend/seguridad/GestorDesafioSegundoFactor.java`: línea 19
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/FiltroCatalogo.java`: línea 28
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/FiltroCatalogoCliente.java`: línea 15
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/ServicioAutenticacion.java`: línea 157
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/ServicioCatalogo.java`: línea 162
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/ServicioConfiguracionFactores.java`: líneas 32, 169
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/ServicioEstadisticasVendedor.java`: línea 20
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/ServicioMetodoPago.java`: línea 165
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/ServicioProductoAdmin.java`: línea 62
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/ServicioRestablecimiento.java`: línea 31
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/ValidadorContrasena.java`: línea 19
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/ValidadorDireccion.java`: línea 49
- `backend/src/test/java/com/esibuy/esibuy_backend/controlador/ControladorConfiguracionFactoresTest.java`: línea 47
- `backend/src/test/java/com/esibuy/esibuy_backend/controlador/ControladorDosFactoresTest.java`: línea 78
- `backend/src/test/java/com/esibuy/esibuy_backend/controlador/ControladorLoginDosFactoresTest.java`: línea 76
- `backend/src/test/java/com/esibuy/esibuy_backend/integracion/ConfiguracionFactoresIntegracionMongoTest.java`: líneas 52, 246
- `backend/src/test/java/com/esibuy/esibuy_backend/integracion/SecretosTercerFactorIntegracionMongoTest.java`: línea 279
- `backend/src/test/java/com/esibuy/esibuy_backend/seguridad/GestorDesafioSegundoFactorTest.java`: línea 34
- `backend/src/test/java/com/esibuy/esibuy_backend/servicio/EnmascaradorDatosLogTest.java`: línea 23
- `backend/src/test/java/com/esibuy/esibuy_backend/servicio/FiltroCatalogoTest.java`: líneas 19, 178
- `backend/src/test/java/com/esibuy/esibuy_backend/servicio/ServicioAutenticacionRechazoTest.java`: línea 60
- `backend/src/test/java/com/esibuy/esibuy_backend/servicio/ServicioConfiguracionFactoresTest.java`: línea 290
- `backend/src/test/java/com/esibuy/esibuy_backend/servicio/ServicioDosFactoresTest.java`: línea 720
- `backend/src/test/java/com/esibuy/esibuy_backend/servicio/ServicioRecuperacionTest.java`: línea 252
- `backend/src/test/java/com/esibuy/esibuy_backend/servicio/ServicioRegistroDosFactoresTest.java`: línea 160

**Por qué sale:** Sonar confunde la palabra española «todo» de los comentarios con la marca TODO; no hay tareas pendientes.

**Cómo arreglarlo:** Reformular el comentario sin esa palabra.
