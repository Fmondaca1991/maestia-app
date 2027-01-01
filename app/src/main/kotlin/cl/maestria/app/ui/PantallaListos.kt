package cl.maestria.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import cl.maestria.app.EstadoApp
import cl.maestria.app.R
import cl.maestria.app.formatear
import cl.maestria.nucleo.FiltroLista
import cl.maestria.nucleo.Objeto
import cl.maestria.nucleo.zonas
import kotlin.math.roundToInt

@Composable
fun PantallaListos(
    estado: EstadoApp.Listo,
    filtro: FiltroLista,
    alFiltrar: (FiltroLista) -> Unit,
    alAbrir: (String) -> Unit,
    alCambiarRango: (Objeto, Int) -> Unit,
    alMasterizar: (Objeto) -> Unit,
) {
    val porSubir = estado.resumen.porSubir
    if (porSubir.isEmpty()) return ListaVacia(stringResource(R.string.vacio_listos))

    // Ya los tengo, así que no me falta ninguna pieza: aquí la ubicación es dónde se consigue el objeto.
    val lista = remember(porSubir, filtro) { filtro.aplicar(porSubir, { it.objeto }, { it.objeto.zonas() }) }
    var editando by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize()) {
        FilaFiltros(filtro, lista, alFiltrar)
        if (lista.visibles.isEmpty()) return@Column ListaVacia(stringResource(R.string.vacio_filtros))
        LazyColumn(Modifier.fillMaxSize()) {
            items(lista.visibles, key = { it.objeto.id }) { (objeto, pendientes) ->
                val rango = estado.datos.progreso(objeto.id).rangoAlcanzado
                Column(Modifier.animateItem()) {
                    Row(
                        Modifier.fillMaxWidth().clickable { alAbrir(objeto.id) }.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(objeto.nombre, style = MaterialTheme.typography.titleMedium)
                            Text(
                                stringResource(R.string.puntos_pendientes, formatear(pendientes)),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        val cambiar = stringResource(R.string.cambiar_rango_nombre, objeto.nombre, rango, objeto.rangoMax)
                        TextButton({ editando = objeto.id }, Modifier.semantics { contentDescription = cambiar }) {
                            Text(stringResource(R.string.rango_corto, rango, objeto.rangoMax))
                        }
                        BotonIcono(R.drawable.ic_listo, stringResource(R.string.masterizar_nombre, objeto.nombre)) { alMasterizar(objeto) }
                    }
                    HorizontalDivider()
                }
            }
        }
    }

    editando?.let { id ->
        val item = estado.porId[id]
        if (item != null) {
            DialogoRango(item.objeto, item.progreso.rangoAlcanzado, { editando = null }) {
                editando = null
                alCambiarRango(item.objeto, it)
            }
        }
    }
}

@Composable
fun DialogoRango(objeto: Objeto, actual: Int, alCerrar: () -> Unit, alGuardar: (Int) -> Unit) {
    var rango by rememberSaveable(objeto.id) { mutableIntStateOf(actual.coerceIn(0, objeto.rangoMax)) }
    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text(objeto.nombre) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.rango_de, rango, objeto.rangoMax), style = MaterialTheme.typography.titleLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BotonIcono(R.drawable.ic_menos, stringResource(R.string.bajar_uno), activo = rango > 0) { rango-- }
                    val descripcion = stringResource(R.string.cambiar_rango)
                    Slider(
                        value = rango.toFloat(),
                        onValueChange = { rango = it.roundToInt() },
                        valueRange = 0f..objeto.rangoMax.toFloat(),
                        modifier = Modifier.weight(1f).semantics { contentDescription = descripcion },
                    )
                    BotonIcono(R.drawable.ic_mas, stringResource(R.string.subir_uno), activo = rango < objeto.rangoMax) { rango++ }
                }
            }
        },
        confirmButton = { TextButton({ alGuardar(rango) }) { Text(stringResource(R.string.guardar)) } },
        dismissButton = { TextButton(alCerrar) { Text(stringResource(R.string.cancelar)) } },
    )
}
