# Cobertura del backend por clase

Origen: JaCoCo, `mvn clean verify` del 29-11-2026, ya sin `MigracionDni` (3386 pruebas, 0 fallos). Sonar da 92.0 %. Ordenado de menor a mayor cobertura total (líneas + ramas, la misma fórmula que usa Sonar). Las clases internas suman en su clase principal. «Cambio» compara con el código del 19-11-2026.

Global: 92,0 % total; líneas 94,5 % (356 sin cubrir de 6495); ramas 86,2 % (396 sin cubrir de 2863). Clases: 338.

| Grupo | Clases | Cobertura total | Elementos sin cubrir |
|---|---|---|---|
| Nueva | 71 | 92,5 % | 147 |
| Modificada | 46 | 91,7 % | 266 |
| Sin cambios | 221 | 91,9 % | 339 |

| # | Clase | Paquete | Total | Líneas | Ramas | Líneas sin cubrir | Ramas sin cubrir | Cambio |
|---|---|---|---|---|---|---|---|---|
| 1 | BusquedaCliente | modelo | 0,0 % | 0,0 % | — | 6 | 0 | Nueva |
| 2 | UsuarioConProductosException | excepcion | 0,0 % | 0,0 % | 0,0 % | 3 | 2 |  |
| 3 | RespuestaPremiumDTO | dto | 0,0 % | 0,0 % | — | 3 | 0 | Modificada |
| 4 | SolicitudAltaAdministradorDTO | dto | 0,0 % | 0,0 % | — | 2 | 0 |  |
| 5 | ContactoDTO | dto | 0,0 % | 0,0 % | — | 1 | 0 |  |
| 6 | HomeInfoDTO | dto | 0,0 % | 0,0 % | — | 1 | 0 |  |
| 7 | ListaDetalleDTO | dto | 0,0 % | 0,0 % | — | 1 | 0 |  |
| 8 | PrecioPremiumDTO | dto | 0,0 % | 0,0 % | — | 1 | 0 |  |
| 9 | ProductoEnListaDTO | dto | 0,0 % | 0,0 % | — | 1 | 0 |  |
| 10 | RespuestaBajaPremiumDTO | dto | 0,0 % | 0,0 % | — | 1 | 0 |  |
| 11 | SolicitudListaDTO | dto | 0,0 % | 0,0 % | — | 1 | 0 |  |
| 12 | SolicitudPremiumDTO | dto | 0,0 % | 0,0 % | — | 1 | 0 |  |
| 13 | ControladorListas | controlador | 28,6 % | 28,6 % | — | 10 | 0 |  |
| 14 | ControladorGestionUsuarios | controlador | 30,0 % | 30,0 % | — | 7 | 0 |  |
| 15 | ControladorSuscripcion | controlador | 30,8 % | 30,8 % | — | 9 | 0 | Modificada |
| 16 | EsibuyBackendApplication |  | 33,3 % | 33,3 % | — | 2 | 0 |  |
| 17 | ServicioHome | servicio | 33,3 % | 33,3 % | — | 2 | 0 |  |
| 18 | ControladorDireccion | controlador | 50,0 % | 50,0 % | — | 5 | 0 |  |
| 19 | ControladorProductoAdmin | controlador | 50,0 % | 50,0 % | — | 3 | 0 |  |
| 20 | SolicitudBusquedaDTO | dto | 50,0 % | 50,0 % | — | 1 | 0 | Nueva |
| 21 | ServicioListas | servicio | 56,5 % | 59,8 % | 47,6 % | 45 | 22 |  |
| 22 | ServicioHistorialBusquedas | servicio | 61,5 % | 63,6 % | 50,0 % | 4 | 1 | Nueva |
| 23 | ValidadorDominioEmailMx | servicio | 65,7 % | 61,0 % | 73,1 % | 16 | 7 |  |
| 24 | PagoSuscripcion | modelo | 66,7 % | 73,1 % | 25,0 % | 7 | 3 | Modificada |
| 25 | SolicitudRegistroVendedorDTO | dto | 66,7 % | 66,7 % | — | 2 | 0 | Modificada |
| 26 | CodificadorContrasenaConPepper | seguridad | 70,6 % | 75,0 % | 64,3 % | 5 | 5 |  |
| 27 | TokenRecuperacion | modelo | 70,6 % | 70,6 % | — | 5 | 0 |  |
| 28 | ServicioAlertasDisponibilidad | servicio | 73,5 % | 81,8 % | 56,3 % | 6 | 7 | Nueva |
| 29 | EventoSeguimiento | modelo | 75,0 % | 75,0 % | — | 2 | 0 |  |
| 30 | ControladorHome | controlador | 75,0 % | 75,0 % | — | 1 | 0 |  |
| 31 | MetodoPagoAltaDTO | dto | 75,0 % | 75,0 % | — | 1 | 0 | Modificada |
| 32 | Carrito | modelo | 76,2 % | 76,2 % | — | 5 | 0 |  |
| 33 | AltaDosFactores | servicio | 76,6 % | 85,7 % | 50,0 % | 5 | 6 |  |
| 34 | Valoracion | modelo | 76,9 % | 76,9 % | — | 3 | 0 |  |
| 35 | LimiteTamanoCuerpoPeticion | controlador | 77,1 % | 80,0 % | 70,0 % | 5 | 3 |  |
| 36 | ControladorCategoria | controlador | 77,8 % | 77,8 % | — | 2 | 0 |  |
| 37 | ServicioAlertasNuevosProductos | servicio | 78,0 % | 82,8 % | 66,7 % | 10 | 8 | Nueva |
| 38 | LineaCarrito | modelo | 80,0 % | 80,0 % | — | 2 | 0 |  |
| 39 | ServicioGestionUsuarios | servicio | 80,2 % | 87,6 % | 61,4 % | 22 | 27 | Modificada |
| 40 | AuditoriaSeguridad | servicio | 80,8 % | 96,7 % | 53,7 % | 6 | 50 | Modificada |
| 41 | PendienteRegistroTercerFactor | seguridad | 81,8 % | 100,0 % | 66,7 % | 0 | 2 | Nueva |
| 42 | CifradorContactosPago | seguridad | 82,0 % | 88,9 % | 64,3 % | 4 | 5 | Nueva |
| 43 | PlantillasCorreo | servicio | 83,1 % | 91,5 % | 73,8 % | 4 | 11 | Modificada |
| 44 | Pago | modelo | 83,3 % | 84,6 % | 75,0 % | 4 | 1 | Modificada |
| 45 | ControladorSesion | controlador | 83,3 % | 91,7 % | 66,7 % | 1 | 2 | Modificada |
| 46 | LineaPedido | modelo | 83,3 % | 83,3 % | — | 2 | 0 |  |
| 47 | ServicioRecomendaciones | servicio | 83,3 % | 83,3 % | — | 1 | 0 | Nueva |
| 48 | CifradoDniMongo | configuracion | 84,1 % | 92,9 % | 68,8 % | 2 | 5 | Nueva |
| 49 | ReglasCampos | servicio | 85,1 % | 90,5 % | 79,3 % | 6 | 12 | Modificada |
| 50 | ServicioConfiguracionFactores | servicio | 85,7 % | 89,0 % | 79,5 % | 9 | 9 | Nueva |
| 51 | DireccionEnvio | modelo | 85,7 % | 85,7 % | — | 2 | 0 |  |
| 52 | ServicioMetodoPago | servicio | 86,2 % | 93,9 % | 77,1 % | 5 | 16 | Modificada |
| 53 | NormalizadorBusqueda | servicio | 86,3 % | 90,9 % | 82,8 % | 2 | 5 | Nueva |
| 54 | ListaProductos | modelo | 86,7 % | 88,5 % | 75,0 % | 3 | 1 |  |
| 55 | DiccionarioContrasenasLocal | servicio | 87,0 % | 88,2 % | 83,3 % | 2 | 1 |  |
| 56 | FiltroLimitePeticionesRegistro | configuracion | 87,1 % | 94,7 % | 75,0 % | 2 | 6 |  |
| 57 | ServicioCarrito | servicio | 87,9 % | 92,3 % | 76,9 % | 10 | 12 |  |
| 58 | CifradorTarjetas | seguridad | 88,0 % | 94,4 % | 71,4 % | 2 | 4 | Nueva |
| 59 | ClientePwnedPasswords | servicio | 88,2 % | 91,7 % | 80,0 % | 2 | 2 |  |
| 60 | ControladorFactoresCuenta | controlador | 88,2 % | 92,3 % | 75,0 % | 2 | 2 | Nueva |
| 61 | ServicioCatalogo | servicio | 88,6 % | 97,5 % | 72,7 % | 3 | 18 | Modificada |
| 62 | GeneradorTokens | servicio | 88,9 % | 85,7 % | 100,0 % | 2 | 0 |  |
| 63 | ServicioPerfil | servicio | 89,2 % | 93,3 % | 84,2 % | 3 | 6 |  |
| 64 | Direccion | modelo | 90,0 % | 92,9 % | 50,0 % | 2 | 1 |  |
| 65 | FiltroCatalogoCliente | servicio | 90,0 % | 100,0 % | 85,0 % | 0 | 3 |  |
| 66 | ServicioFactoresCuenta | servicio | 90,4 % | 92,0 % | 85,7 % | 7 | 4 | Nueva |
| 67 | ServicioProductoAdmin | servicio | 90,5 % | 100,0 % | 73,1 % | 0 | 14 |  |
| 68 | GeneradorTotp | servicio | 90,8 % | 92,5 % | 88,2 % | 4 | 4 |  |
| 69 | Favorito | modelo | 90,9 % | 90,9 % | — | 1 | 0 |  |
| 70 | ManejadorExcepciones | controlador | 91,0 % | 93,4 % | 83,3 % | 5 | 4 | Modificada |
| 71 | GeneradorCodigoTercerFactor | servicio | 91,3 % | 89,3 % | 94,4 % | 3 | 1 | Nueva |
| 72 | ServicioDireccion | servicio | 91,6 % | 96,5 % | 80,8 % | 2 | 5 | Modificada |
| 73 | PropiedadesAvatares | servicio | 91,7 % | 100,0 % | 80,0 % | 0 | 2 |  |
| 74 | ControladorAlertas | controlador | 91,7 % | 91,7 % | — | 1 | 0 | Nueva |
| 75 | PoliticaFactores | servicio | 91,7 % | 100,0 % | 87,5 % | 0 | 1 | Nueva |
| 76 | ServicioFavoritos | servicio | 92,0 % | 96,9 % | 83,3 % | 1 | 3 |  |
| 77 | GestorDesafioTercerFactor | seguridad | 92,0 % | 96,4 % | 84,4 % | 2 | 5 | Nueva |
| 78 | ResolutorIpCliente | servicio | 92,3 % | 93,8 % | 90,0 % | 1 | 1 |  |
| 79 | ServicioRestablecimiento | servicio | 92,8 % | 96,8 % | 85,3 % | 2 | 5 |  |
| 80 | CifradorSecretos | servicio | 92,9 % | 94,4 % | 90,5 % | 4 | 4 |  |
| 81 | ServicioDestinatariosBajadaPrecio | servicio | 92,9 % | 100,0 % | 87,5 % | 0 | 6 | Nueva |
| 82 | GestorRegistroTercerFactor | seguridad | 93,4 % | 97,4 % | 86,4 % | 1 | 3 | Nueva |
| 83 | ControladorPerfil | controlador | 94,1 % | 100,0 % | 50,0 % | 0 | 1 |  |
| 84 | Pedido | modelo | 94,2 % | 92,5 % | 100,0 % | 3 | 0 |  |
| 85 | GeneradorCodigosRecuperacion | servicio | 94,3 % | 92,7 % | 96,0 % | 4 | 2 |  |
| 86 | Producto | modelo | 94,3 % | 98,4 % | 50,0 % | 1 | 3 |  |
| 87 | ControladorCarrito | controlador | 94,4 % | 100,0 % | 50,0 % | 0 | 1 |  |
| 88 | ServicioAlertas | servicio | 94,7 % | 95,7 % | 92,9 % | 2 | 2 | Nueva |
| 89 | ServicioSuscripcion | servicio | 94,7 % | 96,6 % | 88,9 % | 2 | 2 | Modificada |
| 90 | ServicioTokensRecuperacion | servicio | 94,8 % | 94,4 % | 95,7 % | 3 | 1 |  |
| 91 | PropiedadesCorreo | servicio | 95,3 % | 98,0 % | 93,4 % | 1 | 5 |  |
| 92 | ServicioProductoImpl | servicio | 95,3 % | 96,6 % | 93,7 % | 6 | 8 | Modificada |
| 93 | GestorConfiguracionFactores | seguridad | 95,5 % | 100,0 % | 88,5 % | 0 | 3 | Nueva |
| 94 | ServicioAlertasBajadaPrecio | servicio | 95,6 % | 100,0 % | 83,3 % | 0 | 3 | Nueva |
| 95 | VentanasDeslizantes | servicio | 95,8 % | 100,0 % | 92,9 % | 0 | 1 |  |
| 96 | ServicioPedidoVendedor | servicio | 96,4 % | 100,0 % | 86,7 % | 0 | 4 |  |
| 97 | ServicioSeguimientoPedido | servicio | 96,6 % | 100,0 % | 93,2 % | 0 | 3 |  |
| 98 | LimitadorRestablecimiento | servicio | 97,1 % | 100,0 % | 90,0 % | 0 | 1 |  |
| 99 | RepositorioRecomendaciones | repositorio | 97,2 % | 98,9 % | 90,0 % | 1 | 2 | Nueva |
| 100 | ControladorLogin | controlador | 97,2 % | 100,0 % | 90,0 % | 0 | 1 | Modificada |
| 101 | ServicioPedido | servicio | 97,3 % | 100,0 % | 92,4 % | 0 | 5 | Modificada |
| 102 | ControladorDosFactores | controlador | 97,4 % | 100,0 % | 87,5 % | 0 | 1 | Modificada |
| 103 | LimitadorIntentosLogin | servicio | 97,4 % | 99,1 % | 95,0 % | 1 | 4 |  |
| 104 | ValidadorContrasena | servicio | 97,5 % | 98,7 % | 95,5 % | 1 | 2 |  |
| 105 | CifradorDni | servicio | 97,8 % | 100,0 % | 95,0 % | 0 | 1 | Nueva |
| 106 | FiltroSesionTrasCambioContrasena | configuracion | 97,9 % | 100,0 % | 94,1 % | 0 | 1 |  |
| 107 | MetodoPago | modelo | 98,0 % | 100,0 % | 91,7 % | 0 | 1 | Modificada |
| 108 | ServicioCategoriasFavoritas | servicio | 98,2 % | 100,0 % | 94,4 % | 0 | 1 | Nueva |
| 109 | ServicioDosFactores | servicio | 98,2 % | 98,2 % | 98,1 % | 3 | 1 | Modificada |
| 110 | LimitadorDosFactores | servicio | 98,2 % | 100,0 % | 92,9 % | 0 | 1 |  |
| 111 | LimitadorRecuperacionEnMemoria | servicio | 98,3 % | 100,0 % | 95,0 % | 0 | 1 |  |
| 112 | ServicioBajaCuenta | servicio | 98,3 % | 100,0 % | 87,5 % | 0 | 1 |  |
| 113 | Usuario | modelo | 98,4 % | 100,0 % | 94,4 % | 0 | 1 | Modificada |
| 114 | ServicioAutenticacion | servicio | 98,5 % | 97,6 % | 100,0 % | 2 | 0 | Modificada |
| 115 | PerfilUsuario | modelo | 98,6 % | 98,5 % | 100,0 % | 1 | 0 | Modificada |
| 116 | GestorDesafioSegundoFactor | seguridad | 98,7 % | 100,0 % | 96,9 % | 0 | 1 | Modificada |
| 117 | FiltroCatalogo | servicio | 98,7 % | 100,0 % | 98,0 % | 0 | 1 |  |
| 118 | ServicioRegistro | servicio | 98,8 % | 99,2 % | 97,6 % | 1 | 1 | Modificada |
| 119 | ValidadorDireccion | servicio | 98,9 % | 100,0 % | 97,5 % | 0 | 1 | Nueva |
| 120 | PropiedadesDosFactores | servicio | 99,0 % | 100,0 % | 97,7 % | 0 | 1 |  |
| 121 | Alerta | modelo | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Nueva |
| 122 | AlertaDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 123 | AlertasDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 124 | AnadirCarritoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 125 | BajadaPrecioProducto | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Nueva |
| 126 | Base32 | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 127 | CalculadoraEntrega | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 128 | CantidadCarritoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 129 | CantidadNoValidaException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 130 | CarritoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 131 | CatalogoAvataresImpl | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 132 | Categoria | modelo | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 133 | CategoriaConProductosException | excepcion | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 134 | CategoriaDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 135 | CategoriaDuplicadaException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 136 | CategoriaNoEncontradaException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 137 | CategoriasFavoritasDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 138 | CodigoError | excepcion | 100,0 % | 100,0 % | — | 0 | 0 | Modificada |
| 139 | ComprobadorUsoDireccionMongo | servicio | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 140 | ConfiguracionAplicacion | configuracion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 141 | ConfiguracionContrasena | seguridad | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 142 | ConfiguracionCorreo | configuracion | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 143 | ConfiguracionDosFactores | configuracion | 100,0 % | 100,0 % | — | 0 | 0 | Modificada |
| 144 | ConfiguracionFiltros | configuracion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 145 | ConfiguracionLogin | configuracion | 100,0 % | 100,0 % | — | 0 | 0 | Modificada |
| 146 | ConfiguracionMongo | configuracion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 147 | ConfiguracionRecuperacion | configuracion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 148 | ConfiguracionRestablecimiento | configuracion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 149 | ConfiguracionSeguridad | seguridad | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 150 | ConfiguracionTareasProgramadas | configuracion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 151 | ConflictoNegocioException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 152 | ContextoPeticion | servicio | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 153 | ControladorAuth | controlador | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Modificada |
| 154 | ControladorBusquedas | controlador | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 155 | ControladorCatalogo | controlador | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 156 | ControladorCategoriasFavoritas | controlador | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 157 | ControladorConfiguracionFactores | controlador | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Nueva |
| 158 | ControladorEstadisticasAdmin | controlador | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 159 | ControladorEstadisticasVendedor | controlador | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 160 | ControladorFavoritos | controlador | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 161 | ControladorFormularioRegistro | controlador | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 162 | ControladorJustificantePago | controlador | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 163 | ControladorMetodoPago | controlador | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 164 | ControladorPago | controlador | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 165 | ControladorPedido | controlador | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 166 | ControladorPedidoVendedor | controlador | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 167 | ControladorProducto | controlador | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 168 | ControladorRecomendaciones | controlador | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 169 | ControladorRecuperacion | controlador | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 170 | ControladorRegistroDosFactores | controlador | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 171 | ControladorRegistroTercerFactor | controlador | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Nueva |
| 172 | ControladorRestablecimiento | controlador | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 173 | ControladorSeguimientoPedido | controlador | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 174 | ControladorSegundoFactorLogin | controlador | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Modificada |
| 175 | ControladorTercerFactorLogin | controlador | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Nueva |
| 176 | CredencialesInvalidasException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 177 | CuentaEnRevisionException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 178 | CuerpoDemasiadoGrandeException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 179 | DatosDireccionInvalidosException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 180 | DatosDosFactoresInvalidosException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 181 | DatosInvalidosException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 182 | DatosLoginInvalidosException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 183 | DatosPersonalesContrasena | servicio | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 184 | DatosRecuperacionInvalidosException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 185 | DatosRegistroInvalidosException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 186 | DatosRestablecimientoInvalidosException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 187 | DemasiadosIntentosDosFactoresException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 188 | DemasiadosIntentosRestablecimientoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 189 | DesafioConfiguracionFactores | seguridad | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 190 | DesafioSegundoFactor | seguridad | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 191 | DesafioTercerFactor | seguridad | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 192 | DiccionarioContrasenasCompuesto | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 193 | DireccionDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 194 | DireccionEnvioDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 195 | Disponibilidad | dto | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 196 | DniProtegido | dto | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Nueva |
| 197 | DosFactores | modelo | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 198 | EnmascaradorDatosLog | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 199 | EnviadorCorreoSmtp | servicio | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 200 | ErroresValidacion | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Modificada |
| 201 | EstablecedorSesion | seguridad | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 202 | EstadisticasAdminDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 203 | EstadisticasProductosVendidosDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 204 | EstadoConfiguracionFactoresDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 205 | EstadoDosFactoresDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 206 | EstadoFactoresDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 207 | EstadoPedido | modelo | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 208 | EstadoPedidoNoPermitidoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 209 | EstadoProductoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 210 | EstadoToken | modelo | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 211 | EstadoUsuario | modelo | 100,0 % | 100,0 % | — | 0 | 0 | Modificada |
| 212 | FalloEnvioCorreoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 213 | FavoritoNoEncontradoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 214 | FavoritoRepetidoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 215 | FiltroCaducidadSesion | configuracion | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 216 | FiltroCorrelacionId | configuracion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 217 | FiltroNoValidoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 218 | GestorActivacionTercerFactor | seguridad | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 219 | GestorRegistroDosFactores | seguridad | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 220 | HistorialPedidosDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 221 | JustificantePagoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 222 | LineaCarritoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 223 | LineaPedidoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 224 | LineaPedidoRecibidoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 225 | ListaDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 226 | LoginBloqueadoTemporalmenteException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 227 | MensajeCorreo | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 228 | MetodoPagoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Modificada |
| 229 | MetodoPagoInvalidoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 230 | MetodoPagoNoEncontradoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 231 | ModoTls | servicio | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 232 | MotivoFalloDosFactores | servicio | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 233 | MotivoFalloLogin | servicio | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 234 | MotivoLimiteRecuperacion | servicio | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 235 | Normalizador | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 236 | NotificadorCorreo | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 237 | OperacionNoPermitidaException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 238 | PagarDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 239 | PaginaDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 240 | PasoSeguimientoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 241 | PausadorReal | servicio | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 242 | PedidoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 243 | PedidoInvalidoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 244 | PedidoNoEncontradoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 245 | PedidoRecibidoDetalleDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 246 | PedidoRecibidoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 247 | PendienteRegistroDosFactores | seguridad | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 248 | PerfilDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Modificada |
| 249 | PersistenciaModificacionProducto | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Nueva |
| 250 | PoliticaSesion | seguridad | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 251 | PrecioProducto | modelo | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 252 | PreparacionRegistroDosFactores | servicio | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 253 | ProductoAdminDetalleDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 254 | ProductoAdminDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 255 | ProductoAltaDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 256 | ProductoCatalogoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 257 | ProductoClienteDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 258 | ProductoDetalleDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 259 | ProductoInvalidoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 260 | ProductoNoDisponibleException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 261 | ProductoNoEnCarritoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 262 | ProductoNoEncontradoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 263 | ProductoNoEnPedidoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 264 | ProductoSoloPremiumException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 265 | ProductoYaValoradoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 266 | PropiedadesRecuperacion | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 267 | PropiedadesRestablecimiento | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 268 | RealizarPedidoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 269 | RecursoNoEncontradoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 270 | RegistroNoCompletadoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 271 | RepositorioBusquedaCliente | repositorio | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 272 | RepositorioDosFactores | repositorio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Modificada |
| 273 | RepositorioTercerFactor | repositorio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Nueva |
| 274 | RepositorioValoracion | repositorio | 100,0 % | 100,0 % | — | 0 | 0 | Modificada |
| 275 | RepositorioVentasVendedor | repositorio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Nueva |
| 276 | RespuestaActivacionDosFactoresDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 277 | RespuestaCodigosRecuperacionDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 278 | RespuestaConfiguracionFactoresRequeridaDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 279 | RespuestaLoginDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 280 | RespuestaRankingValoracionesDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 281 | RespuestaRecuperacionDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 282 | RespuestaRegistroDosFactoresDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 283 | RespuestaRegistroDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 284 | RespuestaRestablecimientoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 285 | RespuestaSegundoFactorRequeridoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 286 | RespuestaTercerFactorRequeridoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 287 | ResultadoAutenticacion | servicio | 100,0 % | 100,0 % | — | 0 | 0 | Modificada |
| 288 | ResultadoBajaPremium | servicio | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 289 | ResultadoPagoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Modificada |
| 290 | ResultadoPremium | servicio | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 291 | ResultadoToken | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 292 | Rol | modelo | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 293 | SeguimientoPedidoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 294 | SegundoFactorNoVigenteException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 295 | ServicioActivacionTercerFactor | servicio | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 296 | ServicioCategoriaImpl | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Modificada |
| 297 | ServicioEstadisticasAdmin | servicio | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 298 | ServicioEstadisticasValoraciones | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Nueva |
| 299 | ServicioEstadisticasVendedor | servicio | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 300 | ServicioJustificantePago | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Nueva |
| 301 | ServicioNoDisponibleException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 302 | ServicioPago | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Modificada |
| 303 | ServicioRecuperacion | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 304 | ServicioRegistroDosFactores | servicio | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 305 | ServicioRegistroTercerFactor | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Nueva |
| 306 | ServicioTercerFactor | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Nueva |
| 307 | ServicioValoracion | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 308 | SolicitudActivacionDosFactoresDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 309 | SolicitudCambioEstadoPedidoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 310 | SolicitudCategoriasFavoritasDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 311 | SolicitudConfirmacionDosFactoresDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 312 | SolicitudDireccionDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Modificada |
| 313 | SolicitudLoginDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 314 | SolicitudModificacionPerfilDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 315 | SolicitudModificacionUsuarioDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 316 | SolicitudRecuperacionDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 317 | SolicitudRegistroClienteDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Modificada |
| 318 | SolicitudRegistroDosFactoresDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 319 | SolicitudRestablecimientoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 320 | SolicitudSegundoFactorLoginDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 321 | SolicitudTercerFactorLoginDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 322 | SolicitudVerificacionDosFactoresDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 323 | StockInsuficienteException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 324 | StockModificadoException | excepcion | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 325 | StockProductoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 326 | TareaCarritosCaducados | servicio | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 327 | TercerFactor | modelo | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 328 | TipoAlerta | modelo | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 329 | TipoCuenta | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 330 | TipoMetodoPago | modelo | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 331 | TokenEmitido | servicio | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 332 | UriOtpauth | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 333 | UsuarioActualDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 334 | UsuarioDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Modificada |
| 335 | UsuarioNoEncontradoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 336 | ValidadorSesionUsuario | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Modificada |
| 337 | ValoracionDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 338 | ValoracionInvalidaException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
