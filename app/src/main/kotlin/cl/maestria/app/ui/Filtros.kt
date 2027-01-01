package cl.maestria.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import cl.maestria.app.ObjetoConProgreso
import cl.maestria.app.R
import cl.maestria.app.formatear
import cl.maestria.nucleo.FiltroLista
import cl.maestria.nucleo.ListaFiltrada
import cl.maestria.nucleo.TipoEquipo
import cl.maestria.nucleo.zonasPendientes

/** Fila con los filtros por tipo y ubicación. [otros] agrega los propios de cada pantalla. */
@Composable
fun FilaFiltros(filtro: FiltroLista, lista: ListaFiltrada<*>, alCambiar: (FiltroLista) -> Unit, otros: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val tipos = TipoEquipo.entries.filter { it != TipoEquipo.OTROS || it in lista.porTipo || it in filtro.tipos }
        SelectorVarios(
            titulo = stringResource(R.string.filtro_tipo),
            elegidos = filtro.tipos,
            opciones = tipos.map { Triple(it, stringResource(it.nombre), lista.porTipo[it] ?: 0) },
        ) { alCambiar(filtro.copy(tipos = it)) }

        val zonas = (lista.porZona.keys + filtro.zonas).sortedWith(compareByDescending<String> { lista.porZona[it] ?: 0 }.thenBy { it })
        SelectorVarios(
            titulo = stringResource(R.string.filtro_zona),
            elegidos = filtro.zonas,
            opciones = zonas.map { Triple(it, it, lista.porZona[it] ?: 0) },
        ) { alCambiar(filtro.copy(zonas = it)) }
        otros()
    }
}

/** Filtra contando en cada zona solo los objetos a los que les falta una pieza de ahí. */
fun FiltroLista.porPendientes(lista: List<ObjetoConProgreso>): ListaFiltrada<ObjetoConProgreso> =
    aplicar(lista, { it.objeto }, { it.objeto.zonasPendientes(it.progreso) })

/** Menú de varias opciones, cada una con su cantidad. Sigue abierto al marcar, para elegir más de una. */
@Composable
private fun <T> SelectorVarios(titulo: String, elegidos: Set<T>, opciones: List<Triple<T, String, Int>>, alElegir: (Set<T>) -> Unit) {
    var abierto by remember { mutableStateOf(false) }
    val nombres = opciones.filter { it.first in elegidos }.map { it.second }
    val etiqueta = when (nombres.size) {
        0 -> titulo
        1 -> nombres.single()
        else -> stringResource(R.string.filtro_varios, nombres.first(), nombres.size - 1)
    }
    Box {
        FilterChip(elegidos.isNotEmpty(), { abierto = true }, { Text(etiqueta) })
        DropdownMenu(abierto, { abierto = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.filtro_quitar)) },
                onClick = {
                    abierto = false
                    alElegir(emptySet())
                },
                enabled = elegidos.isNotEmpty(),
            )
            HorizontalDivider()
            for ((valor, nombre, cantidad) in opciones) {
                val elegido = valor in elegidos
                DropdownMenuItem(
                    text = { Text(nombre) },
                    onClick = { alElegir(if (elegido) elegidos - valor else elegidos + valor) },
                    modifier = Modifier.semantics {
                        role = Role.Checkbox
                        toggleableState = ToggleableState(elegido)
                    },
                    leadingIcon = { Checkbox(elegido, onCheckedChange = null) },
                    trailingIcon = { Text(formatear(cantidad)) },
                )
            }
        }
    }
}

private val TipoEquipo.nombre: Int
    get() = when (this) {
        TipoEquipo.WARFRAMES -> R.string.tipo_warframes
        TipoEquipo.PRIMARIAS -> R.string.tipo_primarias
        TipoEquipo.SECUNDARIAS -> R.string.tipo_secundarias
        TipoEquipo.CUERPO_A_CUERPO -> R.string.tipo_cuerpo_a_cuerpo
        TipoEquipo.COMPANEROS -> R.string.tipo_companeros
        TipoEquipo.ARCHWING -> R.string.tipo_archwing
        TipoEquipo.MODULARES -> R.string.tipo_modulares
        TipoEquipo.OTROS -> R.string.tipo_otros
    }
