/* HU-19. Usar la BD seleccionada por la URI, nunca cambiarla implicitamente.
 * Simulacion por defecto. Aplicar explicitamente: --eval 'globalThis.HU19_APLICAR=true'
 * No ejecutar sobre Atlas compartido. No elimina documentos ni reemplaza indices incompatibles.
 */
(() => {
  const nombre = 'busquedasCliente';
  const existe = db.getCollectionInfos({ name: nombre })[0];
  const indices = existe ? db.getCollection(nombre).getIndexes() : [];
  const esperados = [
    { key: { fecha: 1 }, name: 'busquedas_ttl_48h', expireAfterSeconds: 172800 },
    { key: { idCliente: 1, fecha: -1 }, name: 'busquedas_cliente_fecha' }
  ];
  for (const esperado of esperados) {
    const actual = indices.find(i => i.name === esperado.name || JSON.stringify(i.key) === JSON.stringify(esperado.key));
    if (actual && (JSON.stringify(actual.key) !== JSON.stringify(esperado.key)
        || actual.expireAfterSeconds !== esperado.expireAfterSeconds || actual.unique || actual.sparse || actual.partialFilterExpression)) {
      throw new Error('Indice incompatible. Revisar manualmente; no se ha cambiado nada.');
    }
  }
  if (globalThis.HU19_APLICAR !== true) {
    print(JSON.stringify({ simulacion: true, coleccionExiste: !!existe, indicesEsperados: esperados.length }));
    return;
  }
  if (!existe) db.createCollection(nombre, { validator: { $jsonSchema: {
    bsonType: 'object', required: ['_id', 'idCliente', 'terminos', 'fecha'], additionalProperties: false,
    properties: { _id: { bsonType: 'string' }, idCliente: { bsonType: 'objectId' },
      terminos: { bsonType: 'string', minLength: 2, maxLength: 100 }, fecha: { bsonType: 'date' } }
  } } });
  for (const esperado of esperados) {
    if (!indices.some(i => JSON.stringify(i.key) === JSON.stringify(esperado.key))) {
      const { key, ...opciones } = esperado;
      db.getCollection(nombre).createIndex(key, opciones);
    }
  }
  print(JSON.stringify({ simulacion: false, indicesVerificados: esperados.length }));
})();
