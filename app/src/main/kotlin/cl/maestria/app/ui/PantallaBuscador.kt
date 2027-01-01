package cl.maestria.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.maestria.app.EstadoApp
import cl.maestria.app.MaestriaViewModel
import cl.maestria.app.ObjetoConProgreso
import cl.maestria.app.R
import cl.maestria.app.datos.ListaFiltrable
import cl.maestria.nucleo.DONDE_WIKI
import cl.maestria.nucleo.Hallazgo
import cl.maestria.nucleo.IndiceBusqueda
import cl.maestria.nucleo.ListaFiltrada
import cl.maestria.nucleo.Objeto
import cl.maestria.nucleo.Pieza
import cl.maestria.nucleo.avancePiezas
import cl.maestria.nucleo.cantidadDe
import cl.maestria.nucleo.meFalta
import cl.maestria.nucleo.zonasPendientes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class Resultado(val texto: String, val lista: ListaFiltrada<Hallazgo>)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaBuscador(modelo: MaestriaViewModel, alVolver: () -> Unit) {
    val estado by modelo.estado.collectAsStateWithLifecycle()
    var texto by rememberSaveable { mutableStateOf("") }
    val foco = remember { FocusRequester() }
    val teclado = LocalSoftwareKeyboardController.current
    val avisos = remember { SnackbarHostState() }
    MostrarAvisos(modelo, avisos)

    LaunchedEffect(Unit) {
        foco.requestFocus()
        teclado?.show()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { BotonIcono(R.drawable.ic_volver, stringResource(R.string.volver), alTocar = alVolver) },
                title = {
                    TextField(
                        value = texto,
                        onValueChange = { texto = it },
                        modifier = Modifier.fillMaxWidth().focusRequester(foco),
                        placeholder = { Text(stringResource(R.string.buscador_pista), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { teclado?.hide() }),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                        ),
                    )
                },
                actions = {
                    if (texto.isNotEmpty()) {
                        BotonIcono(R.drawable.ic_cerrar, stringResource(R.string.borrar_busqueda)) {
                            texto = ""
                            foco.requestFocus()
                            teclado?.show()
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(avisos, Modifier.imePadding()) },
    ) { margen ->
        Column(Modifier.fillMaxSize().padding(margen).consumeWindowInsets(margen).imePadding()) {
            when (val actual = estado) {
                EstadoApp.Cargando -> ListaVacia(stringResource(R.string.cargando))
                EstadoApp.Fallo -> ListaVacia(stringResource(R.string.error_catalogo))
                is EstadoApp.Listo -> Resultados(actual, texto, modelo)
            }
        }
    }
}

@Composable
private fun Resultados(estado: EstadoApp.Listo, texto: String, modelo: MaestriaViewModel) {
    val indice = remember(estado.catalogo) { lazy { IndiceBusqueda(estado.catalogo.objetos) } }
    val datos by rememberUpdatedState(estado.datos)
    val filtros by modelo.filtros.collectAsStateWithLifecycle()
    val filtro = filtros.getValue(ListaFiltrable.BUSCADOR)
    // Solo se vuelve a ordenar al cambiar el texto o el filtro: marcar una pieza no mueve la fila que estoy tocando.
    val resultado by produceState<Resultado?>(null, indice, texto, filtro) {
        val ahora = datos
        value = withContext(Dispatchers.Default) {
            val hallazgos = indice.value.buscar(texto, ahora)
            Resultado(texto, filtro.aplicar(hallazgos, { it.objeto }, { it.objeto.zonasPendientes(ahora.progreso(it.objeto.id)) }))
        }
    }
    val (buscado, lista) = resultado ?: return
    FilaFiltros(filtro, lista, { modelo.filtrar(ListaFiltrable.BUSCADOR, it) })
    val hallazgos = lista.visibles
    if (hallazgos.isEmpty()) {
        return ListaVacia(
            stringResource(
                when {
                    filtro.activo -> R.string.vacio_filtros
                    buscado.isBlank() -> R.string.buscador_inicio
                    else -> R.string.buscador_nada
                },
            ),
        )
    }

    var abierto by rememberSaveable { mutableStateOf<String?>(null) }
    // Una búsqueda nueva parte desde arriba; la clave evita perder el lugar al girar el teléfono.
    val posicion = key(buscado, filtro) { rememberLazyListState() }
    LazyColumn(Modifier.fillMaxSize(), posicion) {
        if (buscado.isBlank()) {
            item {
                Text(
                    stringResource(R.string.buscador_cerca),
                    Modifier.padding(16.dp),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(hallazgos, key = { it.objeto.id }) { hallazgo ->
            // Puede faltar un instante: por ejemplo, al deshacer un objeto agregado a mano.
            val item = estado.porId[hallazgo.objeto.id] ?: return@items
            val estaAbierto = abierto == hallazgo.objeto.id
            Cabecera(item, hallazgo.piezasDeAhi, estaAbierto) { abierto = if (estaAbierto) null else hallazgo.objeto.id }
            if (estaAbierto) Piezas(item, hallazgo.piezasDeAhi, { objeto, pieza, cantidad -> modelo.cambiarPieza(objeto, pieza, cantidad) }) { modelo.cambiarTengo(it, true) }
            HorizontalDivider()
        }
    }
}

@Composable
private fun Cabecera(item: ObjetoConProgreso, deAhi: Map<Pieza, String>, abierto: Boolean, alTocar: () -> Unit) {
    val descripcion = stringResource(if (abierto) R.string.desplegado else R.string.plegado)
    val (tengo, total) = item.objeto.avancePiezas(item.progreso)
    Column(
        Modifier.fillMaxWidth().clickable(onClick = alTocar).semantics { stateDescription = descripcion }.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(conNuevo(item), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(R.string.estado_y_piezas, stringResource(item.estado.nombre), tengo, total),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        if (abierto) return@Column
        for ((pieza, donde) in deAhi.filterKeys { item.objeto.meFalta(it, item.progreso) }) {
            val falta = pieza.cantidad - cantidadDe(pieza, item.progreso)
            Text(
                stringResource(R.string.falta_pieza, conCantidad(pieza.nombre, falta)) + " · " + donde,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Piezas(
    item: ObjetoConProgreso,
    deAhi: Map<Pieza, String>,
    alCambiarPieza: (Objeto, Pieza, Int) -> Unit,
    alTener: (Objeto) -> Unit,
) {
    val (objeto, progreso) = item
    // Las del lugar buscado van primero.
    val (tengo, faltan) = objeto.piezas.sortedBy { it !in deAhi }.partition { cantidadDe(it, progreso) >= it.cantidad }

    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp), Arrangement.spacedBy(4.dp)) {
        if (faltan.isEmpty() && tengo.isNotEmpty() && !progreso.tengo) {
            Text(stringResource(R.string.piezas_completas))
            Button({ alTener(objeto) }) { Text(stringResource(R.string.marcar_lo_tengo)) }
        }
        for ((titulo, piezas) in listOf(R.string.piezas_faltan to faltan, R.string.piezas_tengo to tengo)) {
            if (piezas.isEmpty()) continue
            Text(stringResource(titulo), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.titleSmall)
            for (pieza in piezas) {
                key(pieza.nombre) { FilaPieza(pieza, cantidadDe(pieza, progreso), deAhi[pieza] ?: pieza.donde) { alCambiarPieza(objeto, pieza, it) } }
            }
        }
        if (faltan.any { it.donde == DONDE_WIKI }) EnlaceWiki(objeto, destacado = false)
    }
}
