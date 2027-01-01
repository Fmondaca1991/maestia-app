package cl.maestria.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import cl.maestria.app.EstadoApp
import cl.maestria.app.ObjetoConProgreso
import cl.maestria.app.R
import cl.maestria.app.formatear
import cl.maestria.nucleo.Estado
import cl.maestria.nucleo.Filtro
import cl.maestria.nucleo.FiltroLista
import cl.maestria.nucleo.Objeto
import cl.maestria.nucleo.etiquetaRango

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PantallaFaltan(
    estado: EstadoApp.Listo,
    filtroLista: FiltroLista,
    alFiltrar: (FiltroLista) -> Unit,
    alAbrir: (String) -> Unit,
    alTener: (Objeto) -> Unit,
) {
    var texto by rememberSaveable { mutableStateOf("") }
    var prime by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var maestria by rememberSaveable { mutableStateOf<Int?>(null) }
    var noObtenibles by rememberSaveable { mutableStateOf(false) }

    val filtro = Filtro(texto, prime, maestria, noObtenibles)
    val lista = remember(estado.objetos, filtro, filtroLista) {
        filtroLista.porPendientes(estado.objetos.filter { it.estado == Estado.FALTA && filtro.acepta(it.objeto) })
    }
    val porGrupo = remember(lista) { lista.visibles.groupBy { it.objeto.grupo } }
    // Al buscar también se muestra lo que ya no falta: así se llega, por ejemplo, a un objeto masterizado.
    val enOtras = remember(estado.objetos, filtro) {
        if (texto.isBlank()) emptyList() else estado.objetos.filter { it.estado != Estado.FALTA && filtro.coincide(it.objeto) }
    }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = texto,
            onValueChange = { texto = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            label = { Text(stringResource(R.string.buscar)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            trailingIcon = {
                if (texto.isNotEmpty()) BotonIcono(R.drawable.ic_cerrar, stringResource(R.string.borrar_busqueda)) { texto = "" }
            },
        )
        FilaFiltros(filtroLista, lista, alFiltrar) {
            Selector(
                prime,
                listOf(
                    null to stringResource(R.string.filtro_prime),
                    true to stringResource(R.string.solo_prime),
                    false to stringResource(R.string.sin_prime),
                ),
            ) { prime = it }
            SelectorMaestria(estado, maestria) { maestria = it }
            FilterChip(noObtenibles, { noObtenibles = !noObtenibles }, { Text(stringResource(R.string.no_obtenibles)) })
        }
        if (porGrupo.isEmpty() && enOtras.isEmpty()) return@Column ListaVacia(stringResource(R.string.vacio_faltan))

        LazyColumn(Modifier.fillMaxSize()) {
            for ((nombre, objetos) in porGrupo) {
                stickyHeader(key = "grupo:$nombre") {
                    TituloGrupo(stringResource(R.string.grupo_con_cantidad, nombre, formatear(objetos.size)))
                }
                items(objetos, key = { it.objeto.id }) { FilaObjeto(it, alAbrir, alTener) }
            }
            if (enOtras.isNotEmpty()) {
                stickyHeader(key = "otras") { TituloGrupo(stringResource(R.string.en_otras_listas)) }
                items(enOtras, key = { it.objeto.id }) { FilaObjeto(it, alAbrir, alTener = null) }
            }
        }
    }
}

@Composable
private fun SelectorMaestria(estado: EstadoApp.Listo, elegida: Int?, alElegir: (Int?) -> Unit) {
    val niveles = remember(estado.catalogo) { estado.catalogo.objetos.map { it.maestriaRequerida }.distinct().sorted() }
    val rango = estado.resumen.rango
    val opciones = listOf(null to stringResource(R.string.filtro_maestria)) +
        listOf(rango to stringResource(R.string.maestria_mi_rango, etiquetaRango(rango))) +
        niveles.filter { it != rango }.map { it to stringResource(R.string.maestria_hasta, it) }
    // Si el rango cambió después de elegir, el valor puede no estar en la lista.
    val completas = if (opciones.any { it.first == elegida }) opciones else opciones + (elegida to stringResource(R.string.maestria_hasta, elegida ?: 0))
    Selector(elegida, completas, alElegir)
}

/** Filtro con menú. La opción null es "sin filtrar". */
@Composable
private fun <T> Selector(elegido: T?, opciones: List<Pair<T?, String>>, alElegir: (T?) -> Unit) {
    var abierto by remember { mutableStateOf(false) }
    Box {
        FilterChip(elegido != null, { abierto = true }, { Text(opciones.first { it.first == elegido }.second) })
        DropdownMenu(abierto, { abierto = false }) {
            for ((valor, nombre) in opciones) {
                DropdownMenuItem({ Text(nombre) }, {
                    abierto = false
                    alElegir(valor)
                })
            }
        }
    }
}

@Composable
fun TituloGrupo(texto: String) {
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer) {
        Text(
            texto,
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp).semantics { heading() },
            style = MaterialTheme.typography.titleSmall,
        )
    }
}

@Composable
private fun FilaObjeto(item: ObjetoConProgreso, alAbrir: (String) -> Unit, alTener: ((Objeto) -> Unit)?) {
    val objeto = item.objeto
    Row(
        Modifier.fillMaxWidth().clickable { alAbrir(objeto.id) }.heightIn(min = 56.dp).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(conNuevo(item), style = MaterialTheme.typography.bodyLarge)
            val detalles = listOfNotNull(
                stringResource(item.estado.nombre).takeIf { alTener == null },
                stringResource(R.string.maestria_requerida, objeto.maestriaRequerida).takeIf { objeto.maestriaRequerida > 0 },
                stringResource(R.string.rango_de, item.progreso.rangoAlcanzado.coerceAtMost(objeto.rangoMax), objeto.rangoMax)
                    .takeIf { item.progreso.rangoAlcanzado > 0 && item.estado != Estado.MASTERIZADO },
                stringResource(R.string.no_obtenible).takeIf { !objeto.obtenible },
            )
            if (detalles.isNotEmpty()) {
                Text(
                    detalles.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (alTener != null) {
            val descripcion = stringResource(R.string.lo_tengo_nombre, objeto.nombre)
            TextButton({ alTener(objeto) }, Modifier.semantics { contentDescription = descripcion }) {
                Text(stringResource(R.string.lo_tengo))
            }
        }
    }
    HorizontalDivider()
}

/** El nombre, con la marca "Nuevo" si llegó con la última actualización del catálogo. */
@Composable
fun conNuevo(item: ObjetoConProgreso): AnnotatedString {
    val marca = stringResource(R.string.nuevo)
    val color = MaterialTheme.colorScheme.tertiary
    return buildAnnotatedString {
        append(item.objeto.nombre)
        if (item.nuevo) withStyle(SpanStyle(color)) { append("  $marca") }
    }
}

val Estado.nombre: Int
    get() = when (this) {
        Estado.FALTA -> R.string.estado_falta
        Estado.EN_PIEZAS -> R.string.estado_en_piezas
        Estado.LISTO_PARA_SUBIR -> R.string.estado_listo
        Estado.MASTERIZADO -> R.string.estado_masterizado
    }
