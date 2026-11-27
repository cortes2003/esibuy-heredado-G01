const NOMBRE = 'alertas';
const regla = {
   $jsonSchema: {
      bsonType: 'object',
      required: ['idCliente', 'idProducto', 'tipo', 'mensaje', 'fecha', 'leida'],
      properties: {
         _id: { bsonType: 'objectId' },
         idCliente: { bsonType: 'objectId' },
         idProducto: { bsonType: 'objectId' },
         tipo: { bsonType: 'string', enum: ['BAJADA_PRECIO', 'NUEVO_PRODUCTO', 'DISPONIBILIDAD'] },
         mensaje: { bsonType: 'string', minLength: 1, maxLength: 500, pattern: '\\S' },
         fecha: { bsonType: 'date' },
         leida: { bsonType: 'bool' },
         idCambioPrecio: { bsonType: 'string', minLength: 36, maxLength: 36 },
         precioAnterior: { bsonType: ['double', 'int', 'long', 'decimal'], minimum: 0, maximum: Number.MAX_VALUE },
         precioNuevo: { bsonType: ['double', 'int', 'long', 'decimal'], minimum: 0, maximum: Number.MAX_VALUE }
      },
      dependencies: { idCambioPrecio: ['precioAnterior', 'precioNuevo'] }
   }
};
const indices = [
   { clave: { idCliente: 1, fecha: -1, _id: -1 }, nombre: 'alertas_cliente_fecha' },
   { clave: { idCliente: 1, leida: 1 }, nombre: 'alertas_cliente_leida' },
   { clave: { idCliente: 1, idProducto: 1, idCambioPrecio: 1 }, nombre: 'alertas_cliente_producto_cambio',
      unico: true, parcial: { idCambioPrecio: { $type: 'string' } } }
];

function iguales(primero, segundo) {
   return JSON.stringify(primero) === JSON.stringify(segundo);
}

function contieneRegla(validador) {
   return iguales(validador, regla)
      || (Array.isArray(validador.$and) && validador.$and.some(contieneRegla));
}

db = db.getSiblingDB('ESIBuy');
const informacion = db.getCollectionInfos({ name: NOMBRE })[0];
const coleccion = db.getCollection(NOMBRE);
const existentes = informacion ? coleccion.getIndexes() : [];

for (const indice of indices) {
   const existente = existentes.find(actual => iguales(actual.key, indice.clave));
   if (existente && (!!existente.unique !== !!indice.unico || existente.sparse
         || !iguales(existente.partialFilterExpression, indice.parcial))) {
      throw new Error('Hay un indice incompatible en alertas. No se ha cambiado nada.');
   }
   if (!existente && existentes.some(actual => actual.name === indice.nombre)) {
      throw new Error('El nombre de un indice de alertas ya esta en uso. No se ha cambiado nada.');
   }
}

if (informacion && coleccion.findOne({ $nor: [regla] }, { _id: 1 })) {
   throw new Error('Hay alertas que no cumplen el nuevo esquema. Revisalas antes de migrar. No se ha cambiado nada.');
}
if (informacion && coleccion.aggregate([
   { $match: { idCambioPrecio: { $type: 'string' } } },
   { $group: { _id: { cliente: '$idCliente', producto: '$idProducto', cambio: '$idCambioPrecio' }, total: { $sum: 1 } } },
   { $match: { total: { $gt: 1 } } },
   { $limit: 1 }
]).hasNext()) {
   throw new Error('Hay alertas duplicadas del mismo cambio. No se ha cambiado nada.');
}

if (!informacion) {
   db.createCollection(NOMBRE, { validator: regla, validationLevel: 'strict', validationAction: 'error' });
} else {
   const actual = (informacion.options && informacion.options.validator) || {};
   let validador = regla;
   if (Object.keys(actual).length > 0) {
      validador = contieneRegla(actual) ? actual : { $and: [actual, regla] };
   }
   const resultado = db.runCommand({
      collMod: NOMBRE,
      validator: validador,
      validationLevel: 'strict',
      validationAction: 'error'
   });
   if (resultado.ok !== 1) {
      throw new Error('No se ha podido actualizar el validador de alertas.');
   }
}

for (const indice of indices) {
   if (!existentes.some(actual => iguales(actual.key, indice.clave))) {
      const opciones = { name: indice.nombre };
      if (indice.unico) opciones.unique = true;
      if (indice.parcial) opciones.partialFilterExpression = indice.parcial;
      coleccion.createIndex(indice.clave, opciones);
   }
}
print('Coleccion alertas preparada con validador e indices. Se conservan los documentos y las demas colecciones.');
