// HU-04, T4.1, CP-FAV-01: amplia el validador de usuarios con categoriasFavoritas.
// No modifica documentos, indices ni otras colecciones. Se puede ejecutar varias veces.
// Las cuentas antiguas sin el campo siguen siendo validas: no se anade a required.
// Los ids son ObjectId en BSON y String en Java, igual que Producto.idCategorias.
// La existencia de las categorias corresponde al servicio, no al esquema (T4.2).
//
// Desde la raiz del repositorio, con mongosh instalado:
// mongosh "mongodb://localhost:27018/ESIBuy" --file backend/scripts_auxiliares/migracion-categorias-favoritas.js
// Para una base compartida, utiliza el procedimiento de copia de seguridad del equipo antes de aplicarla.
// No utilices init-esibuy.js sobre una base existente: ese script borra colecciones.

const BASE_DE_DATOS = 'ESIBuy';
const NOMBRE = 'usuarios';

// Misma regla que en src/test/resources/mongo/init-esibuy.js.
const categoriasFavoritas = {
   bsonType: 'array',
   items: { bsonType: 'objectId' }
};

db = db.getSiblingDB(BASE_DE_DATOS);
const informacion = db.getCollectionInfos({ name: NOMBRE })[0];
if (!informacion) {
   throw new Error('No existe la coleccion usuarios en ESIBuy. Comprueba la conexion. No se ha cambiado nada.');
}

// collMod sustituye el validador entero: conservamos todas las reglas y propiedades anteriores.
const validadorActual = (informacion.options && informacion.options.validator) || {};
const esquema = validadorActual.$jsonSchema || { bsonType: 'object' };
esquema.properties = esquema.properties || {};
esquema.properties.categoriasFavoritas = categoriasFavoritas;
const validadorNuevo = Object.assign({}, validadorActual, { $jsonSchema: esquema });

const resultado = db.runCommand({ collMod: NOMBRE, validator: validadorNuevo });
if (resultado.ok !== 1) {
   throw new Error('No se ha podido actualizar el validador de usuarios. Revisa los permisos y el estado de MongoDB.');
}
print('Validador de usuarios actualizado con categoriasFavoritas. No se han modificado documentos ni indices.');
