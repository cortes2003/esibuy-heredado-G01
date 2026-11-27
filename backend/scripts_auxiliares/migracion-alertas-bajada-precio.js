const base = db.getSiblingDB('ESIBuy');
const nombre = 'alertas';
const clave = { idCliente: 1, idProducto: 1, idCambioPrecio: 1 };
const parcial = { idCambioPrecio: { $type: 'string' } };
const nombreIndice = 'alertas_cliente_producto_cambio';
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
const informacion = base.getCollectionInfos({ name: nombre })[0];
const coleccion = base.getCollection(nombre);
const indices = informacion ? coleccion.getIndexes() : [];
const iguales = (a, b) => JSON.stringify(a) === JSON.stringify(b);
const contiene = validador => iguales(validador, regla)
   || (Array.isArray(validador.$and) && validador.$and.some(contiene));
const existente = indices.find(indice => iguales(indice.key, clave));
if (existente && (!existente.unique || existente.sparse || !iguales(existente.partialFilterExpression, parcial))) {
   throw new Error('Existe un indice incompatible para los cambios de precio. No se ha modificado la coleccion.');
}
if (!existente && indices.some(indice => indice.name === nombreIndice)) {
   throw new Error('El nombre del indice ya esta en uso. No se ha modificado la coleccion.');
}
if (informacion && coleccion.findOne({ $nor: [regla] }, { _id: 1 })) {
   throw new Error('Hay alertas incompatibles con los campos de precio. Revisa los datos antes de migrar.');
}
if (informacion && coleccion.aggregate([
   { $match: parcial },
   { $group: { _id: { cliente: '$idCliente', producto: '$idProducto', cambio: '$idCambioPrecio' }, total: { $sum: 1 } } },
   { $match: { total: { $gt: 1 } } },
   { $limit: 1 }
]).hasNext()) {
   throw new Error('Hay alertas duplicadas del mismo cambio. Revisa los datos antes de migrar.');
}
if (!informacion) {
   base.createCollection(nombre, { validator: regla, validationLevel: 'strict', validationAction: 'error' });
} else {
   const actual = informacion.options.validator || {};
   const validador = Object.keys(actual).length === 0 ? regla
      : contiene(actual) ? actual : { $and: [actual, regla] };
   const resultado = base.runCommand({ collMod: nombre, validator: validador,
      validationLevel: 'strict', validationAction: 'error' });
   if (resultado.ok !== 1) throw new Error('No se pudo actualizar el validador de alertas.');
}
if (!existente) coleccion.createIndex(clave, { name: nombreIndice, unique: true, partialFilterExpression: parcial });
print('Alertas preparadas para bajadas de precio. Se conservan las alertas y los indices anteriores.');
