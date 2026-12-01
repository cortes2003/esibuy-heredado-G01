// HU-13, T13.1, CP-LOG-31: amplia el validador de usuarios para admitir el estado EN_REVISION.
// No modifica documentos, indices ni otras colecciones. Se puede ejecutar varias veces.
// Conserva el resto de reglas y propiedades del validador actual (collMod lo sustituye entero).
//
// Desde la raiz del repositorio, con mongosh instalado:
// mongosh "mongodb://localhost:27018/ESIBuy" --file backend/scripts_auxiliares/migracion-estado-en-revision.js
// Para una base compartida (Atlas), utiliza antes el procedimiento de copia de seguridad del equipo.
// No utilices init-esibuy.js sobre una base existente: ese script borra colecciones.

const BASE_DE_DATOS = 'ESIBuy';
const NOMBRE = 'usuarios';
const ESTADO_NUEVO = 'EN_REVISION';
const ESTADOS_COMPLETOS = ['ACTIVO', 'BLOQUEADO', 'DESACTIVADO', ESTADO_NUEVO];

db = db.getSiblingDB(BASE_DE_DATOS);
const informacion = db.getCollectionInfos({ name: NOMBRE })[0];
if (!informacion) {
   throw new Error('No existe la coleccion usuarios en ESIBuy. Comprueba la conexion. No se ha cambiado nada.');
}

const validadorActual = (informacion.options && informacion.options.validator) || {};
const esquema = validadorActual.$jsonSchema || { bsonType: 'object' };
esquema.properties = esquema.properties || {};
const estado = esquema.properties.estado || {};
// Si ya hay una lista de estados se conserva y solo se anade el nuevo (sin duplicarlo).
const estados = Array.isArray(estado.enum) ? estado.enum.slice() : ESTADOS_COMPLETOS.slice();
if (!estados.includes(ESTADO_NUEVO)) {
   estados.push(ESTADO_NUEVO);
}
esquema.properties.estado = Object.assign({}, estado, { enum: estados });
const validadorNuevo = Object.assign({}, validadorActual, { $jsonSchema: esquema });

const resultado = db.runCommand({ collMod: NOMBRE, validator: validadorNuevo });
if (resultado.ok !== 1) {
   throw new Error('No se ha podido actualizar el validador de usuarios. Revisa los permisos y el estado de MongoDB.');
}
print('Validador de usuarios actualizado: estado admite EN_REVISION. No se han modificado documentos ni indices.');
