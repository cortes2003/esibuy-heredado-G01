# HU-18 — Tarjetas (work item 298)

Implementación académica de pagos simulados. Usar exclusivamente números de prueba. El cifrado de un PAN no acredita cumplimiento PCI DSS: en un comercio real se recomienda tokenización mediante un proveedor de pagos.

## Arquitectura y decisiones

Se conserva controlador → servicio → repositorio y las rutas `/api/metodos-pago`, `/api/pago` y de suscripción. El cliente autenticado sigue procediendo de `Authentication`, y las consultas exigen simultáneamente ID y propietario. No se cambian sesiones, roles ni CSRF.

Antes, `MetodoPago` guardaba únicamente titular, terminación y caducidad. La selección ya utilizaba el `_id`, pero `Pago` y `PagoSuscripcion` perdían esa referencia. Ahora:

- Cada alta asigna un ObjectId antes de cifrar. Dos tarjetas con la misma terminación tienen IDs independientes; no se deduplican por terminación.
- `numeroCifrado` almacena `v1:Base64(nonce):Base64(cifrado+tag)`, AES-256-GCM, nonce aleatorio de 12 bytes y tag de 128 bits. La AAD incluye el dominio, versión e ID de tarjeta. Cambiar el ID o manipular el cifrado invalida la autenticación.
- `v1` identifica el formato y la generación de clave actual. No hay rotación automática. Conservar la clave original; cambiarla sin migrar los cifrados impide descifrarlos. Una futura rotación debe introducir una nueva versión y conservar acceso controlado a la anterior.
- No se persiste CVV. Los DTO de salida solo contienen datos de presentación e ID, nunca cifrado, nonce o clave. El DTO de entrada oculta PAN y CVV incluso si se serializa accidentalmente; su `toString` los redacta. Las excepciones de escritura Mongo se sustituyen por un error sin causa para no registrar documentos rechazados.
- `Pago.idPedido` enlaza el pedido y `Pago.idMetodoPago` identifica la tarjeta elegida. No se duplica esta relación dentro de `Pedido` ni se cambia su API. Premium también conserva `idMetodoPago`.
- Los justificantes anteriores sin ID permanecen como estaban: una terminación no permite reconstruir de manera fiable su tarjeta. No se inventan asociaciones.
- La ausencia de cifrado o `pendienteRegistro=true` bloquea cualquier nuevo pago, incluso antes de migrar. Listar tarjetas antiguas sigue funcionando.
- Volver a registrar significa añadir una tarjeta nueva, con ID nuevo. La antigua conserva su identidad y los justificantes su información. Se puede retirar desde la acción de eliminación existente; no se alteran pagos ni pedidos. Se mantiene el límite de diez métodos por cliente.
- El frontend presenta `**** **** **** 1234`, titular, caducidad y referencia completa. Las tarjetas pendientes tienen aviso y radio deshabilitado; tampoco se preseleccionan ni se aceptan al enviar. No se guardan PAN/CVV en almacenamiento del navegador. Se limpian tras el alta o un error de alta.

## Configuración

Nueva variable: `ESIBUY_TARJETAS_ENCRYPTION_KEY`, Base64 de **32 bytes aleatorios**, independiente de `ESIBUY_PEPPER` y de la clave TOTP. No hay valor predeterminado ni generación al arrancar.

Generar **una sola vez** en una terminal privada y conservar en el gestor de secretos del entorno:

```sh
openssl rand -base64 32
```

Inyectar el valor conservado como variable de entorno en el proceso del backend. En PowerShell: `$env:ESIBUY_TARJETAS_ENCRYPTION_KEY = '<valor conservado>'`. En shell: `export ESIBUY_TARJETAS_ENCRYPTION_KEY='<valor conservado>'`. No compartirlo, registrarlo ni versionarlo. No generar un valor nuevo cada vez que se usan estos comandos. No se ha modificado `.env` ni Docker Compose.

Sin clave, el histórico y los pagos simulados con tarjetas ya registradas siguen disponibles, pero las altas fallan de forma cerrada y sin persistir. Una clave configurada con formato o tamaño incorrecto impide construir el componente. No se descifra ningún número para listar ni pagar; el método de descifrado está probado y no tiene endpoint.

## Migración manual

Archivo: `backend/scripts_auxiliares/migracion-tarjetas-hu18.js`. Nunca se ejecuta al arrancar. **No ejecutar estos comandos contra Atlas compartido.** Primero revisar con una copia local aislada:

```sh
# Desde la raíz; simulación por defecto, sin escrituras
mongosh 'mongodb://localhost:27018/hu18_copia' --file backend/scripts_auxiliares/migracion-tarjetas-hu18.js
# Aplicación explícita exclusivamente sobre esa copia
mongosh 'mongodb://localhost:27018/hu18_copia' --eval 'globalThis.HU18_APLICAR=true' --file backend/scripts_auxiliares/migracion-tarjetas-hu18.js
```

Detecta terminaciones de cuatro cifras sin cifrado (campo ausente, nulo o vacío), y solo añade `pendienteRegistro=true` donde todavía no lo esté. Muestra contadores detectados, pendientes de modificar y modificados. Repetir la ejecución modifica cero registros. No lee ni escribe pedidos/pagos, no borra documentos y no modifica IDs, índices ni validadores. Un esquema personalizado que prohíba nuevos campos debe revisarse en la copia antes de desplegar; el esquema versionado no define esa restricción para estas colecciones.

## Prueba manual

1. Con backend configurado y Mongo local, entrar como cliente y abrir Métodos de pago.
2. Añadir `4242424242424242` y `5555555555554242`, titular `Prueba`, caducidad futura y CVV ficticio `123`. La validación existente es de formato y caducidad, no Luhn ni verificación bancaria.
3. Comprobar dos referencias distintas, igual máscara y ausencia de PAN/CVV/cifrado en la respuesta HTTP. El PAN solo debe aparecer en la petición de alta.
4. Comprar seleccionando la segunda tarjeta. En la base local, el justificante debe tener su `idMetodoPago` y el `idPedido` del pedido creado. Repetir con la primera y comprobar el ID.
5. Con otro cliente, intentar pagar con el ID anterior: respuesta 404, sin pedido nuevo. Una petición modificadora sin CSRF debe rechazarse.
6. En una copia local, insertar una tarjeta antigua con cuatro dígitos y sin cifrado. Debe mostrarse pendiente y no poder pagarse con ella ni desde checkout ni desde Premium, incluso sin migrar.
7. Ejecutar simulación, aplicación y repetición de la migración local; comparar documentos históricos e IDs antes/después. Registrar de nuevo la tarjeta y usar la nueva referencia.
8. Inspeccionar el documento nuevo solo en la base de prueba: contiene `numeroCifrado`, no PAN en claro ni CVV. Evitar copiar cifrados a logs o capturas.

## Tareas y cobertura

| Tarea | Implementación | Pruebas |
|---|---|---|
| T18.1 | `seguridad/CifradorTarjetas`, `modelo/MetodoPago`, `ServicioMetodoPago` | `CifradorTarjetasTest` CP-TAR-01/03, `ServicioMetodoPagoTest` CP-TAR-04, `TarjetasHu18MongoTest` CP-TAR-09 |
| T18.2 | `Pago`, `PagoSuscripcion`, `ServicioPago`, `ServicioSuscripcion` | `ServicioPagoTest` CP-TAR-07/08/17 y autorización existente; `ServicioSuscripcionTest` CP-TAR-14 |
| T18.3 | `migracion-tarjetas-hu18.js`, lectura tolerante de `MetodoPago` | `TarjetasHu18MongoTest` CP-TAR-10 (dry-run, idempotencia e históricos); CP-TAR-05 |
| T18.4 | `metodo-pago.service.ts`, pantallas `metodos-pago`, `pagar`, `pago-premium` | `metodos-pago.spec.ts` CP-TAR-11/12, `pagar-tarjetas.spec.ts` CP-TAR-13, `pago-premium.spec.ts` CP-TAR-16 |
| T18.5 | Pruebas JUnit/Mockito, Mongo Testcontainers y Angular Vitest | Cifrado, manipulación/AAD, persistencia, duplicidad de terminaciones, referencias, propietario, legado y JSON |
| T18.6 | DTO de alta con campos solo de entrada, DTO seguro, `JsonIgnore`, errores sin documento/cifrado; controladores y seguridad conservados | CP-TAR-06/15, `ControladorMetodoPagoTest`, `ControladorPagoTest` (autenticación, roles y CSRF) |

## Límites

La persistencia de pedido y justificante sigue el flujo anterior, sin una transacción conjunta: un fallo de escritura del justificante después de crear el pedido conserva el riesgo previo de inconsistencia. No se ha ampliado el alcance a rediseñar checkout, transacciones ni HU-17. Tampoco se han inferido tarjetas para pagos históricos que solo tenían cuatro dígitos.

La clave requiere custodia y copia de seguridad fuera de Mongo. El formato tiene versión, pero la rotación operativa con varias claves queda para un trabajo posterior. El número se mantiene brevemente en memoria al recibirlo/cifrarlo: Java/JavaScript no garantizan borrar cadenas inmutables.

## Inventario de archivos

Modificados:

- `CLAUDE.md`
- `README.md`
- `backend/src/main/java/com/esibuy/esibuy_backend/dto/MetodoPagoAltaDTO.java`
- `backend/src/main/java/com/esibuy/esibuy_backend/dto/MetodoPagoDTO.java`
- `backend/src/main/java/com/esibuy/esibuy_backend/modelo/MetodoPago.java`
- `backend/src/main/java/com/esibuy/esibuy_backend/modelo/Pago.java`
- `backend/src/main/java/com/esibuy/esibuy_backend/modelo/PagoSuscripcion.java`
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/ServicioMetodoPago.java`
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/ServicioPago.java`
- `backend/src/main/java/com/esibuy/esibuy_backend/servicio/ServicioSuscripcion.java`
- `backend/src/test/java/com/esibuy/esibuy_backend/controlador/ControladorMetodoPagoTest.java`
- `backend/src/test/java/com/esibuy/esibuy_backend/servicio/ServicioMetodoPagoTest.java`
- `backend/src/test/java/com/esibuy/esibuy_backend/servicio/ServicioPagoTest.java`
- `backend/src/test/java/com/esibuy/esibuy_backend/servicio/ServicioSuscripcionTest.java`
- `frontend/src/app/cliente/metodo-pago.service.ts`
- `frontend/src/app/cliente/metodos-pago/metodos-pago.html`
- `frontend/src/app/cliente/metodos-pago/metodos-pago.ts`
- `frontend/src/app/cliente/pagar/pagar.html`
- `frontend/src/app/cliente/pagar/pagar.ts`
- `frontend/src/app/perfil/pago-premium/pago-premium.html`
- `frontend/src/app/perfil/pago-premium/pago-premium.ts`

Creados:

- `backend/scripts_auxiliares/migracion-tarjetas-hu18.js`
- `backend/src/main/java/com/esibuy/esibuy_backend/seguridad/CifradorTarjetas.java`
- `backend/src/test/java/com/esibuy/esibuy_backend/integracion/TarjetasHu18MongoTest.java`
- `backend/src/test/java/com/esibuy/esibuy_backend/seguridad/CifradorTarjetasTest.java`
- `docs/HU-18-tarjetas.md`
- `frontend/src/app/cliente/metodos-pago/metodos-pago.spec.ts`
- `frontend/src/app/cliente/pagar/pagar-tarjetas.spec.ts`
- `frontend/src/app/perfil/pago-premium/pago-premium.spec.ts`

## Resultado de verificación — 23 de noviembre de 2026

- Backend fuera de `integracion/`: **2.347 pruebas**, cero fallos, errores u omisiones.
- Backend `integracion/`: **372 pruebas**, cero fallos, errores u omisiones. MongoDB 7.0 en contenedores nuevos y datos aislados; incluye las dos pruebas HU-18 de persistencia y migración reales. Total backend: **2.719 pruebas**.
- Frontend: **367 pruebas**, 33 archivos, todas superadas.
- Compilación Angular de producción: correcta. Aviso de presupuesto inicial: 749,37 kB frente a 500 kB; no supera el límite de error de 1 MB.
- `git diff --check`: correcto. Revisados `git diff` y `git status`; 21 archivos modificados y 8 nuevos. Sin cambios en `.env`, Docker Compose, dependencias ni archivos de autenticación. Sin commit, push, merge ni acceso a Atlas.
- TDD aplicado al cifrador: primera ejecución falló por ausencia de la clase; las pruebas pasaron después de implementarla. Se ampliaron las pruebas de servicios, controladores y frontend existentes.

Comandos utilizados (desde cada subdirectorio):

```sh
# backend: sustituir <ruta-mockito-core.jar> por el JAR de Mockito instalado por Maven.
# La URI fuerza una base local de prueba; las pruebas Mongo la sustituyen por la URI del contenedor.
MONGODB_URI=mongodb://127.0.0.1:27018/hu18_pruebas bash mvnw -B \
  '-DargLine=-javaagent:<ruta-mockito-core.jar>' '-Dtest=!**/integracion/**' test
MONGODB_URI=mongodb://127.0.0.1:27018/hu18_pruebas bash mvnw -B \
  '-DargLine=-javaagent:<ruta-mockito-core.jar>' '-Dtest=**/integracion/*Test' test
# frontend
npm test -- --watch=false
NG_BUILD_MAX_WORKERS=2 npm run build
```

Incidencias de entorno resueltas: Mockito no podía auto-adjuntar su agente y se cargó explícitamente; la ejecución restringida impedía puertos SMTP y Docker, por lo que se repitió con acceso local. Esbuild se bloqueó dentro de la restricción y compiló correctamente fuera de ella con dos workers. Una prueba adicional con la imagen local MongoDB 8.0 no logró mantener el contenedor iniciado; no se considera superada esa comprobación. La configuración final utiliza MongoDB 7.0, como las demás pruebas del proyecto. No se afirma validación de integración sobre MongoDB 8.0.

Los informes JaCoCo acumulados de los intentos previos mostraron advertencias de clases distintas; no se han utilizado para afirmar cobertura ni un porcentaje. Los resultados anteriores proceden de las ejecuciones de tests, que sí terminaron correctamente.
