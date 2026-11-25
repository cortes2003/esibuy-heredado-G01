// HU-14, T14.4, CP-3FA-83 a CP-3FA-90: prepara una base de datos existente para el tercer factor (3FA) y para los factores
// obligatorios por rol (ADMIN y VENDEDOR: 2FA y 3FA).
//
//  1. Amplia el validador de usuarios con el subdocumento "tercerFactor" ({ activo, activadoEn }). Conserva el resto de reglas
//     y propiedades del validador actual (collMod lo sustituye entero). La definicion de abajo debe ser identica a la de la
//     propiedad tercerFactor de src/test/resources/mongo/init-esibuy.js (lo comprueba un test).
//  2. Solo INFORMA de las cuentas ADMIN y VENDEDOR que todavia no tienen todos los factores obligatorios. No las modifica ni
//     cambia su estado: en su proximo inicio de sesion, con la contrasena correcta, la aplicacion no les da sesion y les pide
//     configurar los factores que faltan (ControladorLogin: "configuracionRequerida"). Asi nadie queda bloqueado por la migracion
//     ni hay que intervenir cuenta por cuenta, y tampoco se desactiva ninguna cuenta.
//
// No modifica documentos, indices ni otras colecciones. Se puede ejecutar varias veces.
//
// Desde la raiz del repositorio, con mongosh instalado:
// mongosh "mongodb://localhost:27018/ESIBuy" --file backend/scripts_auxiliares/migracion-factores-hu14.js
// Para una base compartida (Atlas), utiliza antes el procedimiento de copia de seguridad del equipo. No ejecutar sobre Atlas
// sin avisar al equipo. No utilices init-esibuy.js sobre una base existente: ese script borra colecciones.

const BASE_DE_DATOS = 'ESIBuy';
const NOMBRE = 'usuarios';
const ROLES_CON_FACTORES_OBLIGATORIOS = ['ADMIN', 'VENDEDOR'];

// Tercer factor (3FA, codigo por correo). Sin secretos: cada codigo es efimero y solo vive, como hash, en la sesion del login.
const TERCER_FACTOR = {
   bsonType: 'object',
   required: ['activo'],
   additionalProperties: false,
   properties: {
      activo: { bsonType: 'bool' },
      activadoEn: { bsonType: 'date' }
   },
   // Un 3FA activo siempre tiene fecha de activacion
   anyOf: [
      { properties: { activo: { enum: [false] } } },
      { required: ['activadoEn'], properties: { activo: { enum: [true] } } }
   ]
};

db = db.getSiblingDB(BASE_DE_DATOS);
const informacion = db.getCollectionInfos({ name: NOMBRE })[0];
if (!informacion) {
   throw new Error('No existe la coleccion usuarios en ESIBuy. Comprueba la conexion. No se ha cambiado nada.');
}

const validadorActual = (informacion.options && informacion.options.validator) || {};
const esquema = validadorActual.$jsonSchema || { bsonType: 'object' };
esquema.properties = esquema.properties || {};
esquema.properties.tercerFactor = TERCER_FACTOR;
const validadorNuevo = Object.assign({}, validadorActual, { $jsonSchema: esquema });

const resultado = db.runCommand({ collMod: NOMBRE, validator: validadorNuevo });
if (resultado.ok !== 1) {
   throw new Error('No se ha podido actualizar el validador de usuarios. Revisa los permisos y el estado de MongoDB.');
}
print('Validador de usuarios actualizado: admite tercerFactor. No se han modificado documentos ni indices.');

// Informe (solo lectura): cuentas con rol privilegiado a las que les faltan factores obligatorios.
const privilegiadas = { rol: { $in: ROLES_CON_FACTORES_OBLIGATORIOS } };
const sinDosFactores = { $or: [{ 'dosFactores.activo': { $ne: true } }] };
const sinTercerFactor = { $or: [{ 'tercerFactor.activo': { $ne: true } }] };
const total = db[NOMBRE].countDocuments(privilegiadas);
const faltaDos = db[NOMBRE].countDocuments({ $and: [privilegiadas, sinDosFactores] });
const faltaTres = db[NOMBRE].countDocuments({ $and: [privilegiadas, sinTercerFactor] });
const faltaAlguno = db[NOMBRE].countDocuments({ $and: [privilegiadas, { $or: [sinDosFactores, sinTercerFactor] }] });
print('Cuentas ADMIN y VENDEDOR: ' + total);
print('  sin 2FA activo:    ' + faltaDos);
print('  sin 3FA activo:    ' + faltaTres);
print('  deberan configurar algun factor en su proximo inicio de sesion: ' + faltaAlguno);
