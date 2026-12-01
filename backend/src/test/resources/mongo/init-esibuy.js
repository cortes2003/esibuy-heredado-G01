// 1. Seleccion la base de datos
db = db.getSiblingDB("ESIBuy");

// 2. Limpieza de colecciones previas
db.usuarios.drop();
db.categorias.drop();
db.productos.drop();
db.pedidos.drop();
db.valoraciones.drop();
db.incidencias.drop();
db.tokens_recuperacion.drop();
db.pagosSuscripcion.drop();
db.direcciones.drop();
db.listas.drop()
db.alertas.drop();

// ==========================================
// 1. COLECCIÓN: USUARIOS (users)
// ==========================================
db.createCollection("usuarios", {
   validator: {
      $jsonSchema: {
         bsonType: "object",
         required: [ "email", "password", "rol", "perfil" ],
         properties: {
            email: { bsonType: "string" },
            password: { bsonType: "string" },
            categoriasFavoritas: {
               bsonType: "array",
               items: { bsonType: "objectId" }
            },
            estado: { enum: [ "ACTIVO", "BLOQUEADO", "DESACTIVADO", "EN_REVISION" ] },
            rol: {
               bsonType: "array",
               items: { bsonType: "string", enum: [ "ADMIN", "VENDEDOR", "CLIENTE", "PREMIUM" ] },
               minItems: 1,
               maxItems: 1 // RESTRICCIÓN: Solo permite 1 rol por usuario
            },
            perfil: {
               bsonType: "object",
               required: ["nombre", "apellidos"],
               properties: {
                  nombre: { bsonType: "string" },
                  apellidos: { bsonType: "string" },
                  dni: { bsonType: "string" },
                  fechaNacimiento: { bsonType: "date" },
                  telefono: {
                     bsonType: "string",
                     pattern: "^[0-9]{9}$" // Exige 9 números exactos
                  },
                  imagen: { bsonType: "string" }, // Avatar
                  nombreComercial: { bsonType: "string" },
                  idCategoriaPrincipal: { bsonType: "objectId" },
                  sede: { bsonType: "string" },
                  fechaIncorporacion: { bsonType: "date" }
               }
            },
            // Segundo factor (2FA con TOTP). Debe ser idéntico a la propiedad dosFactores de
            // scripts_auxiliares/migracion-2fa.js (lo comprueba un test). Las cuentas sin el campo siguen siendo válidas.
            dosFactores: {
               bsonType: "object",
               required: [ "activo" ],
               additionalProperties: false, // por ejemplo, impide guardar un campo "secreto" con el valor en claro
               properties: {
                  activo: { bsonType: "bool" },
                  // "versión:base64url", el texto cifrado de CifradorSecretos; un secreto en claro (un Base32) no encaja
                  secretoCifrado: { bsonType: "string", pattern: "^[0-9]{1,9}:[A-Za-z0-9_-]+$" },
                  // Activación empezada y aún sin confirmar con el primer código
                  pendiente: {
                     bsonType: "object",
                     required: [ "secretoCifrado", "creadoEn" ],
                     additionalProperties: false,
                     properties: {
                        secretoCifrado: { bsonType: "string", pattern: "^[0-9]{1,9}:[A-Za-z0-9_-]+$" },
                        creadoEn: { bsonType: "date" }
                     }
                  },
                  // Último paso de tiempo (30 s) aceptado: impide reutilizar un código TOTP
                  ultimoPaso: { bsonType: [ "int", "long" ], minimum: 0 },
                  activadoEn: { bsonType: "date" },
                  codigosRecuperacion: {
                     bsonType: "array",
                     maxItems: 20,
                     items: {
                        bsonType: "object",
                        required: [ "hash", "usado" ],
                        additionalProperties: false,
                        properties: {
                           hash: { bsonType: "string", pattern: "^[0-9a-f]{64}$" }, // SHA-256 en hexadecimal minúscula
                           usado: { bsonType: "bool" },
                           usadoEn: { bsonType: "date" }
                        }
                     }
                  }
               },
               // Un 2FA activo siempre tiene secreto, fecha de activación y códigos de recuperación
               anyOf: [
                  { properties: { activo: { enum: [ false ] } } },
                  { required: [ "secretoCifrado", "activadoEn", "codigosRecuperacion" ], properties: { activo: { enum: [ true ] } } }
               ]
            },
            // Tercer factor (3FA, código por correo, HU-14). Debe ser idéntico a la propiedad tercerFactor de
            // scripts_auxiliares/migracion-factores-hu14.js (lo comprueba un test). Sin secretos: cada código es efímero.
            tercerFactor: {
               bsonType: "object",
               required: [ "activo" ],
               additionalProperties: false,
               properties: {
                  activo: { bsonType: "bool" },
                  activadoEn: { bsonType: "date" }
               },
               // Un 3FA activo siempre tiene fecha de activación
               anyOf: [
                  { properties: { activo: { enum: [ false ] } } },
                  { required: [ "activadoEn" ], properties: { activo: { enum: [ true ] } } }
               ]
            }
         }
      }
   }
});

db.usuarios.createIndex({ "email": 1 }, { unique: true });
// Unico sin distinguir mayusculas ("Tienda Norte" = "TIENDA NORTE"): collation espanola de fuerza 2.
// Debe coincidir con RepositorioUsuario.COLLATION_NOMBRE_COMERCIAL.
db.usuarios.createIndex({ "perfil.nombreComercial": 1 }, { unique: true, partialFilterExpression: { "perfil.nombreComercial": { $exists: true } }, collation: { locale: "es", strength: 2 } });

// ==========================================
// 2. COLECCIÓN: CATEGORÍAS (categories)
// ==========================================
db.createCollection("categorias", {
   validator: {
      $jsonSchema: {
         bsonType: "object",
         required: [ "nombre" ],
         properties: {
            nombre: { bsonType: "string" }
         }
      }
   }
});

// ==========================================
// 3. COLECCIÓN: PRODUCTOS (products)
// ==========================================
db.createCollection("productos", {
   validator: {
      $jsonSchema: {
         bsonType: "object",
         required: [ "idVendedor", "idCategorias", "nombre", "precio", "stock", "visible" ],
         properties: {
            idVendedor: { bsonType: "objectId" },
            nombre: { bsonType: "string" },
            descripcion: { bsonType: "string" },
            imagen: { bsonType: "string" },
            idCategorias: {
               bsonType: "array",
               items: { bsonType: "objectId" },
               minItems: 1
            },
            precio: {
               bsonType: "object",
               required: [ "base" ],
               properties: {
                  base: { bsonType: "number", minimum: 0 },
                  descuento: { bsonType: "number", minimum: 0, maximum: 100 },
                  descuentoPremium: { bsonType: "number", minimum: 0, maximum: 100 }
               }
            },
            stock: { bsonType: "int", minimum: 0 },
            visible: { bsonType: "bool" } // Equivalente a "active"
         }
      }
   }
});

db.productos.createIndex({ "idVendedor": 1 });
db.productos.createIndex({ "idCategorias": 1 });

// ==========================================
// 4. COLECCIÓN: PEDIDOS (orders)
// ==========================================
db.createCollection("pedidos", {
   validator: {
      $jsonSchema: {
         bsonType: "object",
         required: [ "idCliente", "estado", "precioTotal", "fecha", "direccionEnvio", "lineas" ],
         properties: {
            idCliente: { bsonType: "objectId" },
            estado: {
               enum: [ "PENDIENTE", "PAGADO", "EN_PREPARACION", "ENVIADO", "EN_REPARTO", "ENTREGADO", "FINALIZADO",
                       "CANCELADO" ]
            },
            precioTotal: { bsonType: "number", minimum: 0 },
            fecha: { bsonType: "date" },
            // Seguimiento del envio (Procesar estado del pedido y Estado del envio): ultimo cambio, fecha estimada
            // de entrega y cada estado por el que ha pasado el pedido con su fecha
            fechaActualizacion: { bsonType: "date" },
            fechaEntregaEstimada: { bsonType: "date" },
            seguimiento: {
               bsonType: "array",
               items: {
                  bsonType: "object",
                  required: [ "estado", "fecha" ],
                  properties: {
                     estado: {
                        enum: [ "PENDIENTE", "PAGADO", "EN_PREPARACION", "ENVIADO", "EN_REPARTO", "ENTREGADO",
                                "FINALIZADO", "CANCELADO" ]
                     },
                     fecha: { bsonType: "date" }
                  }
               }
            },
            direccionEnvio: { bsonType: "object" },
            lineas: { // Equivalente a items
               bsonType: "array",
               minItems: 1,
               items: {
                  bsonType: "object",
                  required: ["idProducto", "cantidad", "precioUnitario"]
               }
            }
         }
      }
   }
});

db.pedidos.createIndex({ "idCliente": 1 });
// Pedidos recibidos por cada vendedor, los mas recientes primero
db.pedidos.createIndex({ "idVendedor": 1, "fecha": -1 });

// ==========================================
// 5. COLECCIÓN: VALORACIONES (reviews)
// ==========================================
db.createCollection("valoraciones", {
   validator: {
      $jsonSchema: {
         bsonType: "object",
         required: [ "idProducto", "idCliente", "idPedido", "puntos" ],
         properties: {
            idProducto: { bsonType: "objectId" },
            idCliente: { bsonType: "objectId" },
            idPedido: { bsonType: "objectId" },
            puntos: {
               bsonType: "int",
               minimum: 1,
               maximum: 5
            }
         }
      }
   }
});

db.valoraciones.createIndex({ "idCliente": 1, "idProducto": 1, "idPedido": 1 }, { unique: true });

// ==========================================
// 6. COLECCIÓN: INCIDENCIAS (incidents)
// ==========================================
db.createCollection("incidencias", {
   validator: {
      $jsonSchema: {
         bsonType: "object",
         required: [ "idUsuario", "descripcion", "estado" ],
         properties: {
            idUsuario: { bsonType: "objectId" },
            estado: {
               enum: [ "ABIERTA", "EN_PROCESO", "RESUELTA" ]
            },
            descripcion: { bsonType: "string" }
         }
      }
   }
});

// ==========================================
// 7. COLECCIÓN: TOKENS_RECUPERACION (recuperación de contraseña)
// Debe ser idéntica a scripts_auxiliares/migracion-recuperacion-contrasena.js (lo comprueba un test).
// ==========================================
db.createCollection("tokens_recuperacion", {
   validator: {
      $jsonSchema: {
         bsonType: "object",
         required: [ "idUsuario", "hashToken", "estado", "creadoEn", "caducaEn" ],
         additionalProperties: false, // por ejemplo, impide guardar un campo "token" con el valor en claro
         properties: {
            _id: { bsonType: "objectId" },
            idUsuario: { bsonType: "objectId" },
            hashToken: { bsonType: "string", pattern: "^[0-9a-f]{64}$" }, // SHA-256 en hexadecimal minúscula
            estado: { enum: [ "VIGENTE", "USADO", "INVALIDADO" ] },
            creadoEn: { bsonType: "date" },
            caducaEn: { bsonType: "date" },
            usadoEn: { bsonType: "date" }
         }
      }
   }
});

db.tokens_recuperacion.createIndex({ "hashToken": 1 }, { unique: true });
// MongoDB borra el documento 24 h después de caducaEn (así un enlace ya usado reutilizado al día siguiente sigue
// identificándose como "ya usado")
db.tokens_recuperacion.createIndex({ "caducaEn": 1 }, { expireAfterSeconds: 86400 });
// Un solo token VIGENTE por usuario, garantizado por la base de datos aunque dos solicitudes coincidan
db.tokens_recuperacion.createIndex({ "idUsuario": 1, "estado": 1 }, { unique: true, partialFilterExpression: { "estado": "VIGENTE" } });


db.pagosSuscripcion.createIndex({"idCliente":1});

// ==========================================
// COLECCIÓN: DIRECCIONES (HU-25.x)
// ==========================================
db.direcciones.createIndex({ "idUsuario": 1 });
// Para el bloqueo: ¿hay un pedido en curso de este cliente con esta direccion?
db.pedidos.createIndex({ "idCliente": 1, "direccionEnvio.idDireccion": 1 });

// ==========================================
// 9. COLECCIÓN: LISTAS (listas de productos y Favoritos)
// ==========================================
// Nombre unico por cliente sin distinguir mayusculas. Debe coincidir con RepositorioListaProductos.COLLATION_NOMBRE
db.listas.createIndex({ "idUsuario": 1, "nombre": 1 }, { unique: true, collation: { locale: "es", strength: 2 } });
// Como mucho una lista por defecto (Favoritos) por cliente, aunque dos peticiones lleguen a la vez
db.listas.createIndex({ "idUsuario": 1 }, { unique: true, partialFilterExpression: { "porDefecto": true }, name: "favoritos_unica" });

db.createCollection("alertas", {
   validator: {
      $jsonSchema: {
         bsonType: "object",
         required: [ "idCliente", "idProducto", "tipo", "mensaje", "fecha", "leida" ],
         properties: {
            _id: { bsonType: "objectId" },
            idCliente: { bsonType: "objectId" },
            idProducto: { bsonType: "objectId" },
            tipo: { bsonType: "string", enum: [ "BAJADA_PRECIO", "NUEVO_PRODUCTO", "DISPONIBILIDAD" ] },
            mensaje: { bsonType: "string", minLength: 1, maxLength: 500, pattern: "\\S" },
            fecha: { bsonType: "date" },
            leida: { bsonType: "bool" },
            idCambioPrecio: { bsonType: "string", minLength: 36, maxLength: 36 },
            precioAnterior: { bsonType: [ "double", "int", "long", "decimal" ], minimum: 0, maximum: Number.MAX_VALUE },
            precioNuevo: { bsonType: [ "double", "int", "long", "decimal" ], minimum: 0, maximum: Number.MAX_VALUE }
         },
         dependencies: {
            idCambioPrecio: [ "precioAnterior", "precioNuevo" ]
         }
      }
   },
   validationLevel: "strict",
   validationAction: "error"
});

db.alertas.createIndex({ "idCliente": 1, "fecha": -1, "_id": -1 }, { name: "alertas_cliente_fecha" });
db.alertas.createIndex({ "idCliente": 1, "leida": 1 }, { name: "alertas_cliente_leida" });
db.alertas.createIndex({ "idCliente": 1, "idProducto": 1, "idCambioPrecio": 1 }, {
   name: "alertas_cliente_producto_cambio", unique: true,
   partialFilterExpression: { "idCambioPrecio": { $type: "string" } }
});

// HU-19: retencion de busquedas de 48 horas. La identidad determinista evita duplicados por cliente/terminos.
db.busquedasCliente.createIndex({ fecha: 1 }, { name: 'busquedas_ttl_48h', expireAfterSeconds: 172800 });
db.busquedasCliente.createIndex({ idCliente: 1, fecha: -1 }, { name: 'busquedas_cliente_fecha' });
