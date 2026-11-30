# Incidencias de SonarQube: frontend

## Estado: resuelto (30-11-2026)

Análisis posterior a los arreglos: **0 incidencias, 0 security hotspots, Quality Gate en verde**, duplicidad 1,2 %, 513 pruebas sin fallos. Lo que sigue es el inventario de partida, que sirve de guía para no repetirlas.

Cómo se resolvió en los casos donde no se siguió la receta general:

- Regiones `role="status"`: en todos los casos pasan a `aria-live="polite" aria-atomic="true"` (mismo anuncio, sin cambiar la etiqueta ni el aspecto).
- `group` y `dialog`: `<fieldset class="sin-marco">` y `<dialog open class="plano">`, con su reinicio de estilos en `styles.css`.
- Insignias `role="img"`: texto oculto `.solo-lectores`.
- CVV: pasa a `autocomplete="off"` (Sonar no admite `cc-csc` en un campo de contraseña).
- Textos alternativos de productos: función `textoAlternativo` en `vendedor/producto.service.ts`.

Proyecto `2026-g04-frontend`, análisis del 30-11-2026 sobre `feature/calidad-sonar`. Abiertas: 115 incidencias y 0 security hotspots. Las líneas son las de ese análisis.

El Quality Gate falla por la fiabilidad (cualquier bug) y por las incidencias críticas: van primero.

| # | Error | Regla | Tipo | Severidad | Casos | Bloquea el gate |
|---|---|---|---|---|---|---|
| 1 | Complejidad cognitiva demasiado alta | `typescript:S3776` | Code smell | Crítica | 1 | Sí |
| 2 | Promesa donde se espera un retorno void | `typescript:S6544` | Bug | Mayor | 6 | Sí |
| 3 | Atributo role en lugar de un elemento HTML nativo | `Web:S6819` | Code smell | Mayor | 48 | No |
| 4 | Atributo autocomplete mal usado | `Web:S6840` | Code smell | Mayor | 21 | No |
| 5 | Operador ternario anidado | `typescript:S3358` | Code smell | Mayor | 3 | No |
| 6 | Selector CSS duplicado | `css:S4666` | Code smell | Mayor | 2 | No |
| 7 | Ramas con el mismo código | `typescript:S1871` | Code smell | Mayor | 1 | No |
| 8 | Falta aria-checked | `Web:S6807` | Code smell | Mayor | 1 | No |
| 9 | Plantillas de texto anidadas | `typescript:S4624` | Code smell | Mayor | 1 | No |
| 10 | Clase de caracteres que puede abreviarse | `typescript:S6353` | Code smell | Menor | 11 | No |
| 11 | Texto alternativo redundante | `Web:S6851` | Code smell | Menor | 5 | No |
| 12 | Aserción de tipo innecesaria | `typescript:S4325` | Code smell | Menor | 2 | No |
| 13 | Usar ?? en lugar de || | `typescript:S6606` | Code smell | Menor | 1 | No |
| 14 | Comentario TODO pendiente (falso positivo) | `typescript:S1135` | Code smell | Informativa | 8 | No |
| 15 | Comentario TODO pendiente en plantillas (falso positivo) | `Web:S1135` | Code smell | Informativa | 4 | No |

## 1. Complejidad cognitiva demasiado alta (`typescript:S3776`)

**Dónde** (1):

- `frontend/src/app/direcciones/reglas-direccion.ts`: línea 50

**Por qué sale:** La función supera la complejidad 15.

**Cómo arreglarlo:** Extraer funciones auxiliares o usar una tabla de casos.

## 2. Promesa donde se espera un retorno void (`typescript:S6544`)

**Dónde** (6):

- `frontend/src/app/direcciones/formulario-direccion/formulario-direccion.ts`: línea 104
- `frontend/src/app/listas/mis-listas/mis-listas.ts`: línea 138
- `frontend/src/app/perfil/editar-perfil/editar-perfil.ts`: línea 110
- `frontend/src/app/perfil/pago-premium/pago-premium.ts`: línea 99
- `frontend/src/app/vendedor/crear-producto/crear-producto.ts`: líneas 188, 200

**Por qué sale:** El callback «next» devuelve una promesa (async o router.navigate) que nadie espera: sus errores se pierden.

**Cómo arreglarlo:** Poner cuerpo de bloque y marcar con «void»; si es async, moverlo a un método privado.

## 3. Atributo role en lugar de un elemento HTML nativo (`Web:S6819`)

**Dónde** (48):

- `frontend/src/app/admin/crear-categoria/crear-categoria.html`: línea 30
- `frontend/src/app/admin/dar-alta-admin/dar-alta-admin.html`: línea 86
- `frontend/src/app/admin/estadisticas/estadisticas-admin.html`: líneas 53, 78, 146
- `frontend/src/app/admin/user-edit/user-edit.html`: líneas 2, 3
- `frontend/src/app/admin/user-list/user-list.html`: línea 41
- `frontend/src/app/admin/ver-categorias/ver-categorias.html`: línea 24
- `frontend/src/app/cliente/ficha-producto/ficha-producto.html`: líneas 88, 123
- `frontend/src/app/cliente/indicador-alertas/indicador-alertas.html`: línea 64
- `frontend/src/app/cliente/metodos-pago/metodos-pago.html`: línea 5
- `frontend/src/app/cliente/mis-pedidos/mis-pedidos.html`: líneas 8, 71, 86
- `frontend/src/app/cliente/seguimiento-pedido/seguimiento-pedido.html`: línea 11
- `frontend/src/app/compartido/panel-filtros/panel-filtros.html`: línea 28
- `frontend/src/app/compartido/ventana-info/ventana-info.html`: línea 2
- `frontend/src/app/home/home.html`: línea 139
- `frontend/src/app/home/recomendaciones/recomendaciones.html`: línea 8
- `frontend/src/app/login/login.html`: líneas 9, 61, 99, 143, 209
- `frontend/src/app/perfil/ver-perfil/ver-perfil.html`: líneas 87, 113, 115
- `frontend/src/app/recuperacion/solicitar-recuperacion/solicitar-recuperacion.html`: línea 42
- `frontend/src/app/registro/registro.html`: líneas 5, 72
- `frontend/src/app/seguridad/seguridad-cuenta.html`: líneas 8, 128, 140
- `frontend/src/app/vendedor/detalle-pedido-recibido/detalle-pedido-recibido.html`: línea 85
- `frontend/src/app/vendedor/detalle-producto/detalle-producto.html`: líneas 32, 91, 136
- `frontend/src/app/vendedor/estadisticas/estadisticas-valoraciones.html`: líneas 20, 56, 115
- `frontend/src/app/vendedor/estadisticas/estadisticas-vendedor.html`: líneas 19, 22, 47, 74
- `frontend/src/app/vendedor/mis-productos/mis-productos.html`: líneas 57, 117

**Por qué sale:** Los elementos nativos tienen mejor soporte de accesibilidad que añadir «role» a un elemento genérico.

**Cómo arreglarlo:** Usar <output>, <fieldset>, <dialog> o <img> según el caso (o aria-live en contenedores con bloques) y ajustar estilos.

## 4. Atributo autocomplete mal usado (`Web:S6840`)

**Dónde** (21):

- `frontend/src/app/cliente/metodos-pago/metodos-pago.html`: líneas 59, 73, 83
- `frontend/src/app/cliente/pagar/pagar.html`: líneas 101, 111, 118, 123, 141, 146
- `frontend/src/app/direcciones/formulario-direccion/formulario-direccion.html`: líneas 17, 29, 53, 64, 75, 86
- `frontend/src/app/perfil/editar-perfil/editar-perfil.html`: líneas 32, 43, 54, 83
- `frontend/src/app/perfil/pago-premium/pago-premium.html`: líneas 65, 88

**Por qué sale:** El valor de «autocomplete» no es compatible con el elemento tal como está declarado (por ejemplo, un input sin «type»).

**Cómo arreglarlo:** Declarar el «type» adecuado sin quitar el autocompletado.

## 5. Operador ternario anidado (`typescript:S3358`)

**Dónde** (3):

- `frontend/src/app/cliente/metodos-pago/metodos-pago.ts`: línea 104
- `frontend/src/app/direcciones/reglas-direccion.ts`: líneas 58, 73

**Por qué sale:** Los ternarios dentro de ternarios se leen mal.

**Cómo arreglarlo:** Extraer a if/return o a una variable intermedia.

## 6. Selector CSS duplicado (`css:S4666`)

**Dónde** (2):

- `frontend/src/app/admin/ver-productos-admin/ver-productos-admin.css`: línea 82
- `frontend/src/app/cliente/tarjeta-producto/tarjeta-producto.css`: línea 105

**Por qué sale:** El mismo selector se define dos veces en la hoja; la segunda regla pisa a la primera.

**Cómo arreglarlo:** Unir las dos reglas respetando el orden de la cascada.

## 7. Ramas con el mismo código (`typescript:S1871`)

**Dónde** (1):

- `frontend/src/app/login/login.ts`: línea 350

**Por qué sale:** Dos ramas de un if hacen exactamente lo mismo.

**Cómo arreglarlo:** Unirlas en una sola condición con «||».

## 8. Falta aria-checked (`Web:S6807`)

**Dónde** (1):

- `frontend/src/app/listas/anadir-a-lista/anadir-a-lista.html`: línea 31

**Por qué sale:** El rol «menuitemcheckbox» exige indicar si está marcado.

**Cómo arreglarlo:** Añadir [attr.aria-checked].

## 9. Plantillas de texto anidadas (`typescript:S4624`)

**Dónde** (1):

- `frontend/src/app/cliente/catalogo/catalogo.ts`: línea 85

**Por qué sale:** Una plantilla dentro de otra dificulta la lectura.

**Cómo arreglarlo:** Calcular la parte interior en una variable.

## 10. Clase de caracteres que puede abreviarse (`typescript:S6353`)

**Dónde** (11):

- `frontend/src/app/admin/user-edit/user-edit.ts`: líneas 114, 118, 161
- `frontend/src/app/cliente/metodos-pago/metodos-pago.ts`: línea 40
- `frontend/src/app/direcciones/reglas-direccion.ts`: líneas 32, 33, 33
- `frontend/src/app/registro/registro-validadores.ts`: líneas 17, 19, 20, 47

**Por qué sale:** «[0-9]» equivale a «\d».

**Cómo arreglarlo:** Usar «\d».

## 11. Texto alternativo redundante (`Web:S6851`)

**Dónde** (5):

- `frontend/src/app/admin/detalle-producto-admin/detalle-producto-admin.html`: línea 12
- `frontend/src/app/admin/ver-productos-admin/ver-productos-admin.html`: línea 37
- `frontend/src/app/cliente/ficha-producto/ficha-producto.html`: línea 24
- `frontend/src/app/cliente/tarjeta-producto/tarjeta-producto.html`: línea 5
- `frontend/src/app/vendedor/detalle-producto/detalle-producto.html`: línea 42

**Por qué sale:** El «alt» repite «imagen»/«foto»: el lector de pantalla ya anuncia que es una imagen.

**Cómo arreglarlo:** Describir el contenido sin esa palabra.

## 12. Aserción de tipo innecesaria (`typescript:S4325`)

**Dónde** (2):

- `frontend/src/app/core/auth.service.ts`: líneas 76, 78

**Por qué sale:** La aserción no cambia el tipo de la expresión.

**Cómo arreglarlo:** Eliminarla.

## 13. Usar ?? en lugar de || (`typescript:S6606`)

**Dónde** (1):

- `frontend/src/app/admin/user-edit/user-edit.ts`: línea 188

**Por qué sale:** «||» descarta también valores válidos como cadena vacía o 0.

**Cómo arreglarlo:** Usar «??», comprobando que la cadena vacía se trate como antes.

## 14. Comentario TODO pendiente (falso positivo) (`typescript:S1135`)

**Dónde** (8):

- `frontend/src/app/cliente/catalogo/catalogo.ts`: línea 191
- `frontend/src/app/cliente/metodos-pago/metodos-pago.ts`: línea 8
- `frontend/src/app/cliente/ver-carrito/ver-carrito.ts`: línea 50
- `frontend/src/app/core/busqueda.ts`: línea 8
- `frontend/src/app/login/login.ts`: línea 328
- `frontend/src/app/registro/registro-api.service.ts`: línea 22
- `frontend/src/app/registro/registro-validadores.ts`: línea 4
- `frontend/src/app/vendedor/pedido-vendedor.service.ts`: línea 10

**Por qué sale:** Sonar confunde la palabra española «todo» con la marca TODO.

**Cómo arreglarlo:** Reformular el comentario.

## 15. Comentario TODO pendiente en plantillas (falso positivo) (`Web:S1135`)

**Dónde** (4):

- `frontend/src/app/cliente/catalogo/catalogo.html`: líneas 10, 36
- `frontend/src/app/registro/registro.html`: línea 176
- `frontend/src/app/vendedor/detalle-producto/detalle-producto.html`: línea 110

**Por qué sale:** Sonar confunde la palabra española «todo» con la marca TODO.

**Cómo arreglarlo:** Reformular el comentario.
