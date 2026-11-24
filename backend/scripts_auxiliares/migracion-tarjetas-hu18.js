/* HU-18: ejecutar manualmente con mongosh. Simulacion por defecto.
 * Aplicar: mongosh <URI LOCAL> --eval 'globalThis.HU18_APLICAR=true' --file <este archivo>
 * No invocar desde el arranque ni ejecutar sobre Atlas compartido.
 * No reconstruye numeros ni asociaciones historicas ambiguas.
 */
(() => {
  const coleccion = db.getCollection('metodosPago');
  const heredadas = {
    tipo: { $in: [null, 'TARJETA'] },
    ultimosDigitos: { $type: 'string', $regex: /^[0-9]{4}$/ },
    $or: [{ numeroCifrado: { $exists: false } }, { numeroCifrado: null }, { numeroCifrado: '' }]
  };
  const pendientes = { $and: [heredadas, { pendienteRegistro: { $ne: true } }] };
  const detectadas = coleccion.countDocuments(heredadas);
  const porModificar = coleccion.countDocuments(pendientes);
  const aplicar = globalThis.HU18_APLICAR === true;
  const modificadas = aplicar
    ? coleccion.updateMany(pendientes, { $set: { pendienteRegistro: true } }).modifiedCount : 0;
  print(JSON.stringify({ simulacion: !aplicar, detectadas, porModificar, modificadas }));
})();
