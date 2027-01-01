package cl.maestria.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import cl.maestria.app.R
import cl.maestria.nucleo.DatosUsuario
import cl.maestria.nucleo.Objeto
import cl.maestria.nucleo.ObjetoPorFarmear
import cl.maestria.nucleo.Pieza
import cl.maestria.nucleo.SeccionZona
import cl.maestria.nucleo.ZonaDeFarmeo
import cl.maestria.nucleo.cantidadDe

/** "Dónde farmear": primero las zonas para jugar, después lo que se compra o investiga y al final bóveda y eventos. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PantallaFarmeo(zonas: List<ZonaDeFarmeo>, alAbrirZona: (ZonaDeFarmeo) -> Unit) {
    if (zonas.isEmpty()) return ListaVacia(stringResource(R.string.vacio_farmeo))
    val secciones = zonas.groupBy { it.seccion }
    LazyColumn(Modifier.fillMaxSize()) {
        for (seccion in SeccionZona.entries) {
            val suyas = secciones[seccion] ?: continue
            val titulo = when (seccion) {
                SeccionZona.JUGAR -> null
                SeccionZona.COMPRAR -> R.string.zonas_comprar
                SeccionZona.NO_DISPONIBLE -> R.string.zonas_aparte
            }
            if (titulo != null) stickyHeader(key = seccion.name) { TituloGrupo(stringResource(titulo)) }
            items(suyas, key = { "$seccion:${it.nombre}" }) {
                FilaZona(it, alAbrirZona)
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun FilaZona(zona: ZonaDeFarmeo, alAbrir: (ZonaDeFarmeo) -> Unit) {
    Column(Modifier.fillMaxWidth().clickable { alAbrir(zona) }.padding(16.dp)) {
        Text(zona.nombre, style = MaterialTheme.typography.titleMedium)
        Text(
            pluralStringResource(R.plurals.objetos_pendientes, zona.objetos.size, zona.objetos.size),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val casi = zona.objetos.count { it.seCompleta }
        if (casi > 0) {
            Text(
                pluralStringResource(R.plurals.se_completan, casi, casi),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** Lo que falta en una zona. Las reliquias van separadas por era. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PantallaZona(
    zona: ZonaDeFarmeo?,
    datos: DatosUsuario,
    alAbrir: (String) -> Unit,
    alCambiarPieza: (Objeto, Pieza, Int) -> Unit,
) {
    if (zona == null) return ListaVacia(stringResource(R.string.vacio_zona))
    LazyColumn(Modifier.fillMaxSize()) {
        for (parte in zona.partes.ifEmpty { listOf(zona) }) {
            if (zona.partes.isNotEmpty()) {
                stickyHeader(key = "parte:${parte.nombre}") {
                    TituloGrupo(stringResource(R.string.grupo_con_cantidad, parte.nombre, parte.objetos.size.toString()))
                }
            }
            items(parte.objetos, key = { "${parte.nombre}:${it.objeto.id}" }) { item ->
                Column(Modifier.animateItem()) {
                    FilaPorFarmear(item, datos, alAbrir, alCambiarPieza)
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun FilaPorFarmear(
    item: ObjetoPorFarmear,
    datos: DatosUsuario,
    alAbrir: (String) -> Unit,
    alCambiarPieza: (Objeto, Pieza, Int) -> Unit,
) {
    val objeto = item.objeto
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(
            Modifier.fillMaxWidth().clickable { alAbrir(objeto.id) }.heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(objeto.nombre, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            if (item.seCompleta) {
                Text(
                    stringResource(R.string.ultima_pieza),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        for ((pieza, _, detalles) in item.piezas) {
            FilaPieza(pieza, cantidadDe(pieza, datos.progreso(objeto.id)), donde = detalles.joinToString("\n")) {
                alCambiarPieza(objeto, pieza, it)
            }
        }
    }
}
