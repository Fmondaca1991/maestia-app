package cl.maestria.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import cl.maestria.app.EstadoApp
import cl.maestria.app.ObjetoConProgreso
import cl.maestria.app.R
import cl.maestria.nucleo.Estado
import cl.maestria.nucleo.FiltroLista
import cl.maestria.nucleo.cantidadDe

@Composable
fun PantallaPiezas(
    estado: EstadoApp.Listo,
    filtro: FiltroLista,
    alFiltrar: (FiltroLista) -> Unit,
    alAbrir: (String) -> Unit,
) {
    val enPiezas = remember(estado.objetos) {
        estado.objetos.filter { it.estado == Estado.EN_PIEZAS }.sortedBy { it.objeto.nombre }
    }
    if (enPiezas.isEmpty()) return ListaVacia(stringResource(R.string.vacio_piezas))

    val lista = remember(enPiezas, filtro) { filtro.porPendientes(enPiezas) }
    Column(Modifier.fillMaxSize()) {
        FilaFiltros(filtro, lista, alFiltrar)
        if (lista.visibles.isEmpty()) return@Column ListaVacia(stringResource(R.string.vacio_filtros))
        LazyColumn(Modifier.fillMaxSize()) {
            items(lista.visibles, key = { it.objeto.id }) { item ->
                FilaPiezas(item) { alAbrir(item.objeto.id) }
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun FilaPiezas(item: ObjetoConProgreso, alAbrir: () -> Unit) {
    val piezas = item.objeto.piezas.map { it to cantidadDe(it, item.progreso) }
    val tengo = piezas.filter { (_, cantidad) -> cantidad > 0 }.map { (pieza, cantidad) -> conCantidad(pieza.nombre, cantidad) }
    val faltan = piezas.filter { (pieza, cantidad) -> cantidad < pieza.cantidad }

    Column(
        Modifier.fillMaxWidth().clickable(onClick = alAbrir).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(item.objeto.nombre, style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(R.string.tengo_piezas, tengo.joinToString()),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        for ((pieza, cantidad) in faltan) {
            Column(Modifier.padding(top = 4.dp)) {
                Text(
                    stringResource(R.string.falta_pieza, conCantidad(pieza.nombre, pieza.cantidad - cantidad)),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(pieza.donde, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun conCantidad(nombre: String, cantidad: Int): String =
    if (cantidad == 1) nombre else stringResource(R.string.cantidad_por, nombre, cantidad)
