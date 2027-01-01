package cl.maestria.app.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import cl.maestria.app.EstadoApp
import cl.maestria.app.MaestriaViewModel
import cl.maestria.app.R
import cl.maestria.app.datos.ListaFiltrable
import cl.maestria.nucleo.ZonaDeFarmeo
import kotlinx.coroutines.flow.collectLatest
import kotlinx.serialization.Serializable

@Serializable data object RutaResumen
@Serializable data object RutaListos
@Serializable data object RutaPiezas
@Serializable data object RutaFaltan
@Serializable data object RutaFarmeo
@Serializable data object RutaAjustes
@Serializable data object RutaAgregar
@Serializable data class RutaZona(val nombre: String, val seccion: String)
@Serializable data class RutaDetalle(val objetoId: String)

private enum class Seccion(val ruta: Any, @param:StringRes val nombre: Int, @param:StringRes val titulo: Int, @param:DrawableRes val icono: Int) {
    RESUMEN(RutaResumen, R.string.nav_resumen, R.string.nav_resumen, R.drawable.ic_resumen),
    LISTOS(RutaListos, R.string.nav_listos, R.string.titulo_listos, R.drawable.ic_listos),
    PIEZAS(RutaPiezas, R.string.nav_piezas, R.string.nav_piezas, R.drawable.ic_piezas),
    FALTAN(RutaFaltan, R.string.nav_faltan, R.string.nav_faltan, R.drawable.ic_faltan),
    FARMEO(RutaFarmeo, R.string.nav_farmeo, R.string.titulo_farmeo, R.drawable.ic_lugar),
}

@Composable
fun AppMaestria(modelo: MaestriaViewModel) {
    val estado by modelo.estado.collectAsStateWithLifecycle()
    when (val actual = estado) {
        EstadoApp.Cargando -> Mensaje(stringResource(R.string.cargando))
        EstadoApp.Fallo -> Mensaje(stringResource(R.string.error_catalogo))
        is EstadoApp.Listo -> Contenido(actual, modelo)
    }
}

@Composable
private fun Mensaje(texto: String) {
    Scaffold { margen ->
        Box(Modifier.fillMaxSize().padding(margen).padding(24.dp), Alignment.Center) {
            Text(texto, textAlign = TextAlign.Center)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Contenido(estado: EstadoApp.Listo, modelo: MaestriaViewModel) {
    val nav = rememberNavController()
    val entrada by nav.currentBackStackEntryAsState()
    val destino = entrada?.destination
    val seccion = Seccion.entries.find { destino?.hasRoute(it.ruta::class) == true }
    val avisos = remember { SnackbarHostState() }
    val textoDeshacer = stringResource(R.string.deshacer)

    MostrarAvisos(modelo, avisos)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val titulo = when {
                        seccion != null -> stringResource(seccion.titulo)
                        destino?.hasRoute<RutaDetalle>() == true ->
                            entrada?.toRoute<RutaDetalle>()?.let { estado.porId[it.objetoId]?.objeto?.nombre }.orEmpty()
                        destino?.hasRoute<RutaZona>() == true -> entrada?.toRoute<RutaZona>()?.nombre.orEmpty()
                        destino?.hasRoute<RutaAjustes>() == true -> stringResource(R.string.ajustes)
                        destino?.hasRoute<RutaAgregar>() == true -> stringResource(R.string.agregar_titulo)
                        else -> ""
                    }
                    Text(titulo, maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                navigationIcon = {
                    if (destino != null && seccion == null) {
                        BotonIcono(R.drawable.ic_volver, stringResource(R.string.volver)) { nav.popBackStack() }
                    }
                },
                actions = {
                    BotonIcono(R.drawable.ic_deshacer, textoDeshacer, activo = estado.ultimoCambio != null) {
                        estado.ultimoCambio?.let(modelo::deshacer)
                    }
                    if (seccion != null) {
                        BotonIcono(R.drawable.ic_ajustes, stringResource(R.string.ajustes)) {
                            nav.navigate(RutaAjustes) { launchSingleTop = true }
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (seccion != null) {
                val tamano = tamanoPestana()
                NavigationBar {
                    for (opcion in Seccion.entries) {
                        NavigationBarItem(
                            selected = opcion == seccion,
                            onClick = { nav.irASeccion(opcion.ruta) },
                            icon = { Icon(painterResource(opcion.icono), contentDescription = null) },
                            label = {
                                Text(stringResource(opcion.nombre), fontSize = tamano, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                        )
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(avisos) },
    ) { margen ->
        Pantallas(nav, estado, modelo, Modifier.padding(margen).consumeWindowInsets(margen).imePadding())
    }

    val importacion by modelo.importacion.collectAsStateWithLifecycle()
    importacion?.let {
        DialogoImportacion(
            importacion = it,
            estado = estado,
            alConfirmar = modelo::confirmarImportacion,
            alCancelar = modelo::cancelarImportacion,
        )
    }
}

@Composable
fun MostrarAvisos(modelo: MaestriaViewModel, avisos: SnackbarHostState) {
    val textoDeshacer = stringResource(R.string.deshacer)
    // collectLatest reemplaza el aviso anterior: "Deshacer" siempre corresponde al último cambio.
    LaunchedEffect(modelo) {
        modelo.avisos.collectLatest { aviso ->
            val resultado = avisos.showSnackbar(
                message = aviso.texto,
                actionLabel = textoDeshacer.takeIf { aviso.cambio != null },
                duration = if (aviso.cambio != null) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (resultado == SnackbarResult.ActionPerformed) aviso.cambio?.let(modelo::deshacer)
        }
    }
}

/** Con letra grande en una pantalla angosta los nombres no cabrían: crecen solo hasta llenar su pestaña. */
@Composable
private fun tamanoPestana(): TextUnit {
    val normal = MaterialTheme.typography.labelMedium.fontSize
    val ancho = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    // La barra reparte el ancho entre las pestañas, con 8 dp de separación. "Resumen" ocupa unas 4,6 veces su letra.
    val cabe = (ancho / Seccion.entries.size - 8.dp) / 4.6f
    return with(LocalDensity.current) { minOf(normal.toDp(), cabe).toSp() }
}

@Composable
private fun Pantallas(nav: NavHostController, estado: EstadoApp.Listo, modelo: MaestriaViewModel, modifier: Modifier) {
    // Sin launchSingleTop: reemplazaría un detalle por otro y Volver se saltaría el primero.
    val abrir = { id: String -> if (nav.detalleActual() != id) nav.navigate(RutaDetalle(id)) }
    val abrirZona = { zona: ZonaDeFarmeo -> nav.navigate(RutaZona(zona.nombre, zona.seccion.name)) { launchSingleTop = true } }
    val filtros by modelo.filtros.collectAsStateWithLifecycle()
    NavHost(nav, startDestination = RutaResumen, modifier = modifier) {
        composable<RutaResumen> {
            PantallaResumen(
                resumen = estado.resumen,
                zonas = estado.zonas,
                nuevos = estado.nuevos,
                porUnir = estado.porUnir,
                alMarcarVistos = modelo::marcarVistos,
                alUnir = modelo::unir,
                vacio = estado.datos.progresos.isEmpty() && estado.datos.puntosExtra == 0L,
                alAbrir = abrir,
                alAbrirZona = abrirZona,
                alVerFarmeo = { nav.irASeccion(RutaFarmeo) },
                alVerListos = { nav.irASeccion(RutaListos) },
                alVerFaltan = { nav.irASeccion(RutaFaltan) },
                alVerAjustes = { nav.navigate(RutaAjustes) { launchSingleTop = true } },
            )
        }
        composable<RutaListos> {
            PantallaListos(
                estado = estado,
                filtro = filtros.getValue(ListaFiltrable.LISTOS),
                alFiltrar = { modelo.filtrar(ListaFiltrable.LISTOS, it) },
                alAbrir = abrir,
                alCambiarRango = modelo::cambiarRango,
                alMasterizar = modelo::masterizar,
            )
        }
        composable<RutaPiezas> {
            PantallaPiezas(estado, filtros.getValue(ListaFiltrable.PIEZAS), { modelo.filtrar(ListaFiltrable.PIEZAS, it) }, abrir)
        }
        composable<RutaFaltan> {
            PantallaFaltan(
                estado = estado,
                filtroLista = filtros.getValue(ListaFiltrable.FALTAN),
                alFiltrar = { modelo.filtrar(ListaFiltrable.FALTAN, it) },
                alAbrir = abrir,
                alTener = { modelo.cambiarTengo(it, true) },
            )
        }
        composable<RutaFarmeo> { PantallaFarmeo(estado.zonas, abrirZona) }
        composable<RutaZona> { entrada ->
            val ruta = entrada.toRoute<RutaZona>()
            PantallaZona(
                zona = estado.zonas.find { it.nombre == ruta.nombre && it.seccion.name == ruta.seccion },
                datos = estado.datos,
                alAbrir = abrir,
                alCambiarPieza = { objeto, pieza, cantidad -> modelo.cambiarPieza(objeto, pieza, cantidad, ruta.nombre) },
            )
        }
        composable<RutaDetalle> { entrada ->
            val id = entrada.toRoute<RutaDetalle>().objetoId
            PantallaDetalle(
                item = estado.porId[id],
                porId = estado.porId,
                alAbrir = abrir,
                alCambiarTengo = modelo::cambiarTengo,
                alCambiarRango = modelo::cambiarRango,
                alMasterizar = modelo::masterizar,
                alCambiarPieza = { objeto, pieza, cantidad -> modelo.cambiarPieza(objeto, pieza, cantidad) },
                porUnir = estado.porUnir.find { it.propio.id == id },
                // El objeto agregado a mano deja de existir: se cambia su pantalla por la del catálogo.
                alUnir = {
                    modelo.unir(it)
                    nav.popBackStack()
                    abrir(it.delCatalogo.id)
                },
                alQuitar = {
                    modelo.quitarPropio(it)
                    nav.popBackStack()
                },
            )
        }
        composable<RutaAjustes> {
            val actualizando by modelo.actualizando.collectAsStateWithLifecycle()
            PantallaAjustes(
                estado = estado,
                actualizando = actualizando,
                alGuardarPuntos = modelo::cambiarPuntosExtra,
                alImportar = modelo::abrirArchivo,
                alExportar = modelo::exportar,
                alActualizar = modelo::actualizarCatalogo,
                alAgregar = { nav.navigate(RutaAgregar) { launchSingleTop = true } },
            )
        }
        composable<RutaAgregar> {
            PantallaAgregar(estado.catalogo.objetos) {
                modelo.agregarPropio(it)
                nav.popBackStack()
            }
        }
    }

    // Va después de NavHost, que es quien define los destinos.
    val pedido by modelo.detallePedido.collectAsStateWithLifecycle()
    LaunchedEffect(pedido) {
        pedido?.let {
            abrir(it)
            modelo.detalleMostrado()
        }
    }
}

private fun NavController.detalleActual(): String? =
    currentBackStackEntry?.takeIf { it.destination.hasRoute<RutaDetalle>() }?.toRoute<RutaDetalle>()?.objetoId

private fun NavController.irASeccion(ruta: Any) = navigate(ruta) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
fun BotonIcono(@DrawableRes icono: Int, descripcion: String, modifier: Modifier = Modifier, activo: Boolean = true, alTocar: () -> Unit) {
    IconButton(onClick = alTocar, modifier = modifier, enabled = activo) {
        Icon(painterResource(icono), contentDescription = descripcion)
    }
}

@Composable
fun ListaVacia(texto: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), Alignment.Center) {
        Text(texto, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
