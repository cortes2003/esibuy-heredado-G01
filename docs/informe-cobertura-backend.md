# Cobertura del backend por clase

Origen: JaCoCo, `mvn clean verify` del 29-11-2026 (3526 pruebas, 0 fallos). Sonar da 94.3 % (antes de añadir tests: 92,0 %). Ordenado de menor a mayor cobertura total (líneas + ramas, la misma fórmula que usa Sonar). Las clases internas suman en su clase principal. «Cambio» compara con el código del 19-11-2026.

Global: 94,3 % total; líneas 96,3 % (240 sin cubrir de 6481); ramas 89,7 % (292 sin cubrir de 2847). Clases: 340.

| Grupo | Clases | Cobertura total | Elementos sin cubrir |
|---|---|---|---|
| Nueva | 73 | 92,8 % | 143 |
| Modificada | 46 | 94,5 % | 173 |
| Sin cambios | 221 | 94,8 % | 216 |

| # | Clase | Paquete | Total | Líneas | Ramas | Líneas sin cubrir | Ramas sin cubrir | Cambio |
|---|---|---|---|---|---|---|---|---|
| 1 | BusquedaCliente | modelo | 0,0 % | 0,0 % | — | 6 | 0 | Nueva |
| 2 | RespuestaPremiumDTO | dto | 0,0 % | 0,0 % | — | 3 | 0 | Modificada |
| 3 | SolicitudAltaAdministradorDTO | dto | 0,0 % | 0,0 % | — | 2 | 0 |  |
| 4 | ContactoDTO | dto | 0,0 % | 0,0 % | — | 1 | 0 |  |
| 5 | HomeInfoDTO | dto | 0,0 % | 0,0 % | — | 1 | 0 |  |
| 6 | PrecioPremiumDTO | dto | 0,0 % | 0,0 % | — | 1 | 0 |  |
| 7 | RespuestaBajaPremiumDTO | dto | 0,0 % | 0,0 % | — | 1 | 0 |  |
| 8 | SolicitudPremiumDTO | dto | 0,0 % | 0,0 % | — | 1 | 0 |  |
| 9 | ControladorSuscripcion | controlador | 30,8 % | 30,8 % | — | 9 | 0 | Modificada |
| 10 | EsibuyBackendApplication |  | 33,3 % | 33,3 % | — | 2 | 0 |  |
| 11 | ServicioHome | servicio | 33,3 % | 33,3 % | — | 2 | 0 |  |
| 12 | ControladorProductoAdmin | controlador | 50,0 % | 50,0 % | — | 3 | 0 |  |
| 13 | SolicitudBusquedaDTO | dto | 50,0 % | 50,0 % | — | 1 | 0 | Nueva |
| 14 | ServicioHistorialBusquedas | servicio | 61,5 % | 63,6 % | 50,0 % | 4 | 1 | Nueva |
| 15 | PagoSuscripcion | modelo | 66,7 % | 73,1 % | 25,0 % | 7 | 3 | Modificada |
| 16 | SolicitudRegistroVendedorDTO | dto | 66,7 % | 66,7 % | — | 2 | 0 | Modificada |
| 17 | CodificadorContrasenaConPepper | seguridad | 70,6 % | 75,0 % | 64,3 % | 5 | 5 |  |
| 18 | TokenRecuperacion | modelo | 70,6 % | 70,6 % | — | 5 | 0 |  |
| 19 | ServicioAlertasDisponibilidad | servicio | 73,5 % | 81,8 % | 56,3 % | 6 | 7 | Nueva |
| 20 | EventoSeguimiento | modelo | 75,0 % | 75,0 % | — | 2 | 0 |  |
| 21 | ControladorHome | controlador | 75,0 % | 75,0 % | — | 1 | 0 |  |
| 22 | MetodoPagoAltaDTO | dto | 75,0 % | 75,0 % | — | 1 | 0 | Modificada |
| 23 | Carrito | modelo | 76,2 % | 76,2 % | — | 5 | 0 |  |
| 24 | AltaDosFactores | servicio | 76,6 % | 85,7 % | 50,0 % | 5 | 6 |  |
| 25 | Valoracion | modelo | 76,9 % | 76,9 % | — | 3 | 0 |  |
| 26 | LimiteTamanoCuerpoPeticion | controlador | 77,1 % | 80,0 % | 70,0 % | 5 | 3 |  |
| 27 | ControladorCategoria | controlador | 77,8 % | 77,8 % | — | 2 | 0 |  |
| 28 | ServicioAlertasNuevosProductos | servicio | 78,0 % | 82,8 % | 66,7 % | 10 | 8 | Nueva |
| 29 | LineaCarrito | modelo | 80,0 % | 80,0 % | — | 2 | 0 |  |
| 30 | PendienteRegistroTercerFactor | seguridad | 81,8 % | 100,0 % | 66,7 % | 0 | 2 | Nueva |
| 31 | CifradorContactosPago | seguridad | 82,0 % | 88,9 % | 64,3 % | 4 | 5 | Nueva |
| 32 | PlantillasCorreo | servicio | 83,1 % | 91,5 % | 73,8 % | 4 | 11 | Modificada |
| 33 | Pago | modelo | 83,3 % | 84,6 % | 75,0 % | 4 | 1 | Modificada |
| 34 | ControladorSesion | controlador | 83,3 % | 91,7 % | 66,7 % | 1 | 2 | Modificada |
| 35 | LineaPedido | modelo | 83,3 % | 83,3 % | — | 2 | 0 |  |
| 36 | ServicioRecomendaciones | servicio | 83,3 % | 83,3 % | — | 1 | 0 | Nueva |
| 37 | CifradoDniMongo | configuracion | 84,1 % | 92,9 % | 68,8 % | 2 | 5 | Nueva |
| 38 | ReglasCampos | servicio | 85,1 % | 90,5 % | 79,3 % | 6 | 12 | Modificada |
| 39 | ServicioConfiguracionFactores | servicio | 85,7 % | 89,0 % | 79,5 % | 9 | 9 | Nueva |
| 40 | DireccionEnvio | modelo | 85,7 % | 85,7 % | — | 2 | 0 |  |
| 41 | ServicioMetodoPago | servicio | 86,2 % | 93,9 % | 77,1 % | 5 | 16 | Modificada |
| 42 | NormalizadorBusqueda | servicio | 86,3 % | 90,9 % | 82,8 % | 2 | 5 | Nueva |
| 43 | DiccionarioContrasenasLocal | servicio | 87,0 % | 88,2 % | 83,3 % | 2 | 1 |  |
| 44 | FiltroLimitePeticionesRegistro | configuracion | 87,1 % | 94,7 % | 75,0 % | 2 | 6 |  |
| 45 | ServicioCarrito | servicio | 87,9 % | 92,3 % | 76,9 % | 10 | 12 |  |
| 46 | CifradorTarjetas | seguridad | 88,0 % | 94,4 % | 71,4 % | 2 | 4 | Nueva |
| 47 | ClientePwnedPasswords | servicio | 88,2 % | 91,7 % | 80,0 % | 2 | 2 |  |
| 48 | ControladorFactoresCuenta | controlador | 88,2 % | 92,3 % | 75,0 % | 2 | 2 | Nueva |
| 49 | ParametrosCodigo | seguridad | 88,2 % | 100,0 % | 80,0 % | 0 | 2 | Nueva |
| 50 | ServicioCatalogo | servicio | 88,6 % | 97,5 % | 72,7 % | 3 | 18 | Modificada |
| 51 | GeneradorTokens | servicio | 88,9 % | 85,7 % | 100,0 % | 2 | 0 |  |
| 52 | ServicioPerfil | servicio | 89,2 % | 93,3 % | 84,2 % | 3 | 6 |  |
| 53 | Direccion | modelo | 90,0 % | 92,9 % | 50,0 % | 2 | 1 |  |
| 54 | FiltroCatalogoCliente | servicio | 90,0 % | 100,0 % | 85,0 % | 0 | 3 |  |
| 55 | ServicioFactoresCuenta | servicio | 90,4 % | 92,0 % | 85,7 % | 7 | 4 | Nueva |
| 56 | ServicioProductoAdmin | servicio | 90,5 % | 100,0 % | 73,1 % | 0 | 14 |  |
| 57 | GeneradorTotp | servicio | 90,8 % | 92,5 % | 88,2 % | 4 | 4 |  |
| 58 | Favorito | modelo | 90,9 % | 90,9 % | — | 1 | 0 |  |
| 59 | ManejadorExcepciones | controlador | 91,0 % | 93,4 % | 83,3 % | 5 | 4 | Modificada |
| 60 | GeneradorCodigoTercerFactor | servicio | 91,3 % | 89,3 % | 94,4 % | 3 | 1 | Nueva |
| 61 | ServicioDireccion | servicio | 91,6 % | 96,5 % | 80,8 % | 2 | 5 | Modificada |
| 62 | PropiedadesAvatares | servicio | 91,7 % | 100,0 % | 80,0 % | 0 | 2 |  |
| 63 | ControladorAlertas | controlador | 91,7 % | 91,7 % | — | 1 | 0 | Nueva |
| 64 | PoliticaFactores | servicio | 91,7 % | 100,0 % | 87,5 % | 0 | 1 | Nueva |
| 65 | ServicioFavoritos | servicio | 92,0 % | 96,9 % | 83,3 % | 1 | 3 |  |
| 66 | ResolutorIpCliente | servicio | 92,3 % | 93,8 % | 90,0 % | 1 | 1 |  |
| 67 | ServicioRestablecimiento | servicio | 92,8 % | 96,8 % | 85,3 % | 2 | 5 |  |
| 68 | CifradorSecretos | servicio | 92,9 % | 94,4 % | 90,5 % | 4 | 4 |  |
| 69 | ServicioDestinatariosBajadaPrecio | servicio | 92,9 % | 100,0 % | 87,5 % | 0 | 6 | Nueva |
| 70 | ControladorPerfil | controlador | 94,1 % | 100,0 % | 50,0 % | 0 | 1 |  |
| 71 | Pedido | modelo | 94,2 % | 92,5 % | 100,0 % | 3 | 0 |  |
| 72 | GeneradorCodigosRecuperacion | servicio | 94,3 % | 92,7 % | 96,0 % | 4 | 2 |  |
| 73 | Producto | modelo | 94,3 % | 98,4 % | 50,0 % | 1 | 3 |  |
| 74 | ControladorCarrito | controlador | 94,4 % | 100,0 % | 50,0 % | 0 | 1 |  |
| 75 | ServicioAlertas | servicio | 94,7 % | 95,7 % | 92,9 % | 2 | 2 | Nueva |
| 76 | ServicioSuscripcion | servicio | 94,7 % | 96,6 % | 88,9 % | 2 | 2 | Modificada |
| 77 | ServicioTokensRecuperacion | servicio | 94,8 % | 94,4 % | 95,7 % | 3 | 1 |  |
| 78 | PropiedadesCorreo | servicio | 95,3 % | 98,0 % | 93,4 % | 1 | 5 |  |
| 79 | ServicioProductoImpl | servicio | 95,3 % | 96,6 % | 93,7 % | 6 | 8 | Modificada |
| 80 | GestorConfiguracionFactores | seguridad | 95,5 % | 100,0 % | 88,5 % | 0 | 3 | Nueva |
| 81 | ServicioAlertasBajadaPrecio | servicio | 95,6 % | 100,0 % | 83,3 % | 0 | 3 | Nueva |
| 82 | ServicioGestionUsuarios | servicio | 95,7 % | 97,6 % | 90,6 % | 4 | 6 | Modificada |
| 83 | GestorRegistroTercerFactor | seguridad | 95,7 % | 97,1 % | 91,7 % | 1 | 1 | Nueva |
| 84 | VentanasDeslizantes | servicio | 95,8 % | 100,0 % | 92,9 % | 0 | 1 |  |
| 85 | GestorDesafioTercerFactor | seguridad | 95,9 % | 98,0 % | 90,9 % | 1 | 2 | Nueva |
| 86 | ServicioPedidoVendedor | servicio | 96,4 % | 100,0 % | 86,7 % | 0 | 4 |  |
| 87 | ServicioSeguimientoPedido | servicio | 96,6 % | 100,0 % | 93,2 % | 0 | 3 |  |
| 88 | ListaProductos | modelo | 96,7 % | 96,2 % | 100,0 % | 1 | 0 |  |
| 89 | LimitadorRestablecimiento | servicio | 97,1 % | 100,0 % | 90,0 % | 0 | 1 |  |
| 90 | RepositorioRecomendaciones | repositorio | 97,2 % | 98,9 % | 90,0 % | 1 | 2 | Nueva |
| 91 | ControladorLogin | controlador | 97,2 % | 100,0 % | 90,0 % | 0 | 1 | Modificada |
| 92 | ServicioPedido | servicio | 97,3 % | 100,0 % | 92,4 % | 0 | 5 | Modificada |
| 93 | ControladorDosFactores | controlador | 97,4 % | 100,0 % | 87,5 % | 0 | 1 | Modificada |
| 94 | LimitadorIntentosLogin | servicio | 97,4 % | 99,1 % | 95,0 % | 1 | 4 |  |
| 95 | ValidadorContrasena | servicio | 97,5 % | 98,7 % | 95,5 % | 1 | 2 |  |
| 96 | CifradorDni | servicio | 97,8 % | 100,0 % | 95,0 % | 0 | 1 | Nueva |
| 97 | FiltroSesionTrasCambioContrasena | configuracion | 97,9 % | 100,0 % | 94,1 % | 0 | 1 |  |
| 98 | MetodoPago | modelo | 98,0 % | 100,0 % | 91,7 % | 0 | 1 | Modificada |
| 99 | ServicioCategoriasFavoritas | servicio | 98,2 % | 100,0 % | 94,4 % | 0 | 1 | Nueva |
| 100 | ServicioDosFactores | servicio | 98,2 % | 98,2 % | 98,1 % | 3 | 1 | Modificada |
| 101 | LimitadorDosFactores | servicio | 98,2 % | 100,0 % | 92,9 % | 0 | 1 |  |
| 102 | LimitadorRecuperacionEnMemoria | servicio | 98,3 % | 100,0 % | 95,0 % | 0 | 1 |  |
| 103 | ServicioBajaCuenta | servicio | 98,3 % | 100,0 % | 87,5 % | 0 | 1 |  |
| 104 | Usuario | modelo | 98,4 % | 100,0 % | 94,4 % | 0 | 1 | Modificada |
| 105 | ServicioAutenticacion | servicio | 98,5 % | 97,6 % | 100,0 % | 2 | 0 | Modificada |
| 106 | PerfilUsuario | modelo | 98,6 % | 98,5 % | 100,0 % | 1 | 0 | Modificada |
| 107 | ServicioRegistro | servicio | 98,7 % | 99,1 % | 97,2 % | 1 | 1 | Modificada |
| 108 | GestorDesafioSegundoFactor | seguridad | 98,7 % | 100,0 % | 96,9 % | 0 | 1 | Modificada |
| 109 | FiltroCatalogo | servicio | 98,7 % | 100,0 % | 98,0 % | 0 | 1 |  |
| 110 | ValidadorDireccion | servicio | 98,9 % | 100,0 % | 97,5 % | 0 | 1 | Nueva |
| 111 | PropiedadesDosFactores | servicio | 99,0 % | 100,0 % | 97,7 % | 0 | 1 |  |
| 112 | AuditoriaSeguridad | servicio | 99,3 % | 100,0 % | 98,1 % | 0 | 2 | Modificada |
| 113 | Alerta | modelo | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Nueva |
| 114 | AlertaDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 115 | AlertasDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 116 | AnadirCarritoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 117 | BajadaPrecioProducto | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Nueva |
| 118 | Base32 | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 119 | CalculadoraEntrega | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 120 | CantidadCarritoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 121 | CantidadNoValidaException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 122 | CarritoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 123 | CatalogoAvataresImpl | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 124 | Categoria | modelo | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 125 | CategoriaConProductosException | excepcion | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 126 | CategoriaDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 127 | CategoriaDuplicadaException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 128 | CategoriaNoEncontradaException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 129 | CategoriasFavoritasDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 130 | CodigoError | excepcion | 100,0 % | 100,0 % | — | 0 | 0 | Modificada |
| 131 | ComprobadorUsoDireccionMongo | servicio | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 132 | ConfiguracionAplicacion | configuracion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 133 | ConfiguracionContrasena | seguridad | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 134 | ConfiguracionCorreo | configuracion | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 135 | ConfiguracionDosFactores | configuracion | 100,0 % | 100,0 % | — | 0 | 0 | Modificada |
| 136 | ConfiguracionFiltros | configuracion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 137 | ConfiguracionLogin | configuracion | 100,0 % | 100,0 % | — | 0 | 0 | Modificada |
| 138 | ConfiguracionMongo | configuracion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 139 | ConfiguracionRecuperacion | configuracion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 140 | ConfiguracionRestablecimiento | configuracion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 141 | ConfiguracionSeguridad | seguridad | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 142 | ConfiguracionTareasProgramadas | configuracion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 143 | ConflictoNegocioException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 144 | ContextoPeticion | servicio | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 145 | ControladorAuth | controlador | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Modificada |
| 146 | ControladorBusquedas | controlador | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 147 | ControladorCatalogo | controlador | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 148 | ControladorCategoriasFavoritas | controlador | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 149 | ControladorConfiguracionFactores | controlador | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Nueva |
| 150 | ControladorDireccion | controlador | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 151 | ControladorEstadisticasAdmin | controlador | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 152 | ControladorEstadisticasVendedor | controlador | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 153 | ControladorFavoritos | controlador | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 154 | ControladorFormularioRegistro | controlador | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 155 | ControladorGestionUsuarios | controlador | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 156 | ControladorJustificantePago | controlador | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 157 | ControladorListas | controlador | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 158 | ControladorMetodoPago | controlador | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 159 | ControladorPago | controlador | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 160 | ControladorPedido | controlador | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 161 | ControladorPedidoVendedor | controlador | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 162 | ControladorProducto | controlador | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 163 | ControladorRecomendaciones | controlador | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 164 | ControladorRecuperacion | controlador | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 165 | ControladorRegistroDosFactores | controlador | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 166 | ControladorRegistroTercerFactor | controlador | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Nueva |
| 167 | ControladorRestablecimiento | controlador | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 168 | ControladorSeguimientoPedido | controlador | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 169 | ControladorSegundoFactorLogin | controlador | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Modificada |
| 170 | ControladorTercerFactorLogin | controlador | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Nueva |
| 171 | CredencialesInvalidasException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 172 | CuentaEnRevisionException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 173 | CuerpoDemasiadoGrandeException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 174 | DatosDireccionInvalidosException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 175 | DatosDosFactoresInvalidosException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 176 | DatosInvalidosException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 177 | DatosLoginInvalidosException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 178 | DatosPersonalesContrasena | servicio | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 179 | DatosRecuperacionInvalidosException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 180 | DatosRegistroInvalidosException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 181 | DatosRestablecimientoInvalidosException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 182 | DemasiadosIntentosDosFactoresException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 183 | DemasiadosIntentosRestablecimientoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 184 | DesafioConfiguracionFactores | seguridad | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 185 | DesafioSegundoFactor | seguridad | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 186 | DesafioTercerFactor | seguridad | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 187 | DiccionarioContrasenasCompuesto | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 188 | DireccionDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 189 | DireccionEnvioDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 190 | Disponibilidad | dto | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 191 | DniProtegido | dto | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Nueva |
| 192 | DosFactores | modelo | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 193 | EnmascaradorDatosLog | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 194 | EnviadorCorreoSmtp | servicio | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 195 | ErroresValidacion | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Modificada |
| 196 | EstablecedorSesion | seguridad | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 197 | EstadisticasAdminDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 198 | EstadisticasProductosVendidosDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 199 | EstadoConfiguracionFactoresDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 200 | EstadoDosFactoresDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 201 | EstadoFactoresDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 202 | EstadoPedido | modelo | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 203 | EstadoPedidoNoPermitidoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 204 | EstadoProductoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 205 | EstadoToken | modelo | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 206 | EstadoUsuario | modelo | 100,0 % | 100,0 % | — | 0 | 0 | Modificada |
| 207 | FalloEnvioCorreoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 208 | FavoritoNoEncontradoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 209 | FavoritoRepetidoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 210 | FiltroCaducidadSesion | configuracion | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 211 | FiltroCorrelacionId | configuracion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 212 | FiltroNoValidoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 213 | GestorActivacionTercerFactor | seguridad | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 214 | GestorRegistroDosFactores | seguridad | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 215 | HistorialPedidosDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 216 | JustificantePagoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 217 | LineaCarritoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 218 | LineaPedidoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 219 | LineaPedidoRecibidoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 220 | ListaDetalleDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 221 | ListaDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 222 | LoginBloqueadoTemporalmenteException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 223 | MensajeCorreo | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 224 | MetodoPagoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Modificada |
| 225 | MetodoPagoInvalidoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 226 | MetodoPagoNoEncontradoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 227 | ModoTls | servicio | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 228 | MotivoFalloDosFactores | servicio | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 229 | MotivoFalloLogin | servicio | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 230 | MotivoLimiteRecuperacion | servicio | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 231 | Normalizador | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 232 | NotificadorCorreo | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 233 | OperacionNoPermitidaException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 234 | PagarDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 235 | PaginaDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 236 | PasoSeguimientoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 237 | PausadorReal | servicio | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 238 | PedidoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 239 | PedidoInvalidoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 240 | PedidoNoEncontradoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 241 | PedidoRecibidoDetalleDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 242 | PedidoRecibidoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 243 | PendienteRegistroDosFactores | seguridad | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 244 | PerfilDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Modificada |
| 245 | PersistenciaModificacionProducto | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Nueva |
| 246 | PoliticaSesion | seguridad | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 247 | PrecioProducto | modelo | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 248 | PreparacionRegistroDosFactores | servicio | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 249 | ProductoAdminDetalleDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 250 | ProductoAdminDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 251 | ProductoAltaDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 252 | ProductoCatalogoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 253 | ProductoClienteDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 254 | ProductoDetalleDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 255 | ProductoEnListaDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 256 | ProductoInvalidoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 257 | ProductoNoDisponibleException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 258 | ProductoNoEnCarritoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 259 | ProductoNoEncontradoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 260 | ProductoNoEnPedidoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 261 | ProductoSoloPremiumException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 262 | ProductoYaValoradoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 263 | PropiedadesRecuperacion | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 264 | PropiedadesRestablecimiento | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 265 | RealizarPedidoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 266 | RecursoNoEncontradoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 267 | RegistroNoCompletadoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 268 | RepositorioBusquedaCliente | repositorio | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 269 | RepositorioDosFactores | repositorio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Modificada |
| 270 | RepositorioTercerFactor | repositorio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Nueva |
| 271 | RepositorioValoracion | repositorio | 100,0 % | 100,0 % | — | 0 | 0 | Modificada |
| 272 | RepositorioVentasVendedor | repositorio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Nueva |
| 273 | RespuestaActivacionDosFactoresDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 274 | RespuestaCodigosRecuperacionDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 275 | RespuestaConfiguracionFactoresRequeridaDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 276 | RespuestaLoginDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 277 | RespuestaRankingValoracionesDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 278 | RespuestaRecuperacionDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 279 | RespuestaRegistroDosFactoresDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 280 | RespuestaRegistroDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 281 | RespuestaRestablecimientoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 282 | RespuestaSegundoFactorRequeridoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 283 | RespuestaTercerFactorRequeridoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 284 | ResultadoAutenticacion | servicio | 100,0 % | 100,0 % | — | 0 | 0 | Modificada |
| 285 | ResultadoBajaPremium | servicio | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 286 | ResultadoPagoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Modificada |
| 287 | ResultadoPremium | servicio | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 288 | ResultadoToken | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 289 | Rol | modelo | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 290 | SeguimientoPedidoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 291 | SegundoFactorNoVigenteException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 292 | ServicioActivacionTercerFactor | servicio | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 293 | ServicioCategoriaImpl | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Modificada |
| 294 | ServicioEstadisticasAdmin | servicio | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 295 | ServicioEstadisticasValoraciones | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Nueva |
| 296 | ServicioEstadisticasVendedor | servicio | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 297 | ServicioJustificantePago | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Nueva |
| 298 | ServicioListas | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 299 | ServicioNoDisponibleException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 300 | ServicioPago | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Modificada |
| 301 | ServicioRecuperacion | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 302 | ServicioRegistroDosFactores | servicio | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 303 | ServicioRegistroTercerFactor | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Nueva |
| 304 | ServicioTercerFactor | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Nueva |
| 305 | ServicioValoracion | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 306 | SolicitudActivacionDosFactoresDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 307 | SolicitudCambioEstadoPedidoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 308 | SolicitudCategoriasFavoritasDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 309 | SolicitudConfirmacionDosFactoresDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 310 | SolicitudDireccionDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Modificada |
| 311 | SolicitudListaDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 312 | SolicitudLoginDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 313 | SolicitudModificacionPerfilDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 314 | SolicitudModificacionUsuarioDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 315 | SolicitudRecuperacionDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 316 | SolicitudRegistroClienteDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Modificada |
| 317 | SolicitudRegistroDosFactoresDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 318 | SolicitudRestablecimientoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 319 | SolicitudSegundoFactorLoginDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 320 | SolicitudTercerFactorLoginDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 321 | SolicitudVerificacionDosFactoresDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 322 | StockInsuficienteException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 323 | StockModificadoException | excepcion | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 324 | StockProductoDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 325 | TareaCarritosCaducados | servicio | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 326 | TercerFactor | modelo | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 327 | TipoAlerta | modelo | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 328 | TipoCuenta | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 329 | TipoMetodoPago | modelo | 100,0 % | 100,0 % | — | 0 | 0 | Nueva |
| 330 | TokenEmitido | servicio | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 331 | UriOtpauth | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 332 | UsuarioActualDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 333 | UsuarioConProductosException | excepcion | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 334 | UsuarioDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 | Modificada |
| 335 | UsuarioNoEncontradoException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 336 | ValidacionAlta | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Nueva |
| 337 | ValidadorDominioEmailMx | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 |  |
| 338 | ValidadorSesionUsuario | servicio | 100,0 % | 100,0 % | 100,0 % | 0 | 0 | Modificada |
| 339 | ValoracionDTO | dto | 100,0 % | 100,0 % | — | 0 | 0 |  |
| 340 | ValoracionInvalidaException | excepcion | 100,0 % | 100,0 % | — | 0 | 0 |  |
