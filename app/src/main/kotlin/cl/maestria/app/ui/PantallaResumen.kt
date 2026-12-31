package cl.maestria.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import cl.maestria.app.R
import cl.maestria.app.formatear
import cl.maestria.nucleo.PorSubir
import cl.maestria.nucleo.Resumen
import cl.maestria.nucleo.etiquetaRango

private const val OBJETOS_VISIBLES = 5

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PantallaResumen(
    resumen: Resumen,
    vacio: Boolean,
    alAbrir: (String) -> Unit,
    alVerListos: () -> Unit,
    alVerFaltan: () -> Unit,
    alVerAjustes: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Encabezado(resumen)
        if (vacio) {
            Tarjeta(stringResource(R.string.inicio_titulo)) {
                Text(stringResource(R.string.inicio_texto))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(alVerFaltan) { Text(stringResource(R.string.ir_a_faltan)) }
                    OutlinedButton(alVerAjustes) { Text(stringResource(R.string.ir_a_ajustes)) }
                }
            }
        }
        Tarjeta(stringResource(R.string.para_llegar_a, etiquetaRango(resumen.rango + 1))) {
            Faltante(resumen, alAbrir)
            if (resumen.porSubir.isNotEmpty()) TextButton(alVerListos) { Text(stringResource(R.string.ver_listos)) }
        }
        Tarjeta(stringResource(R.string.subiendo_todo)) {
            if (resumen.porSubir.isEmpty()) {
                Text(stringResource(R.string.nada_por_subir))
            } else {
                Text(
                    stringResource(
                        R.string.llegarias_a,
                        etiquetaRango(resumen.rangoProyectado),
                        formatear(resumen.puntosProyectados),
                    ),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Encabezado(resumen: Resumen) {
    val siguiente = etiquetaRango(resumen.rango + 1)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.rango_de_maestria), style = MaterialTheme.typography.titleMedium)
        Text(
            etiquetaRango(resumen.rango),
            style = MaterialTheme.typography.displayLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        BarraDoble(resumen, siguiente)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Leyenda(MaterialTheme.colorScheme.primary, stringResource(R.string.leyenda_ganado))
            Leyenda(MaterialTheme.colorScheme.tertiary, stringResource(R.string.leyenda_equipo))
        }
        Text(stringResource(R.string.puntos_para_siguiente, formatear(resumen.puntosParaSiguiente), siguiente))
        Text(
            stringResource(R.string.puntos_totales, formatear(resumen.puntos)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Dos tonos: lo ganado encima de lo que sumaría el equipo. */
@Composable
private fun BarraDoble(resumen: Resumen, siguiente: String) {
    val descripcion = stringResource(
        R.string.barra_descripcion,
        siguiente,
        (resumen.avance * 100).toInt(),
        (resumen.avanceProyectado * 100).toInt(),
    )
    Box(
        Modifier
            .fillMaxWidth()
            .height(16.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .semantics { contentDescription = descripcion },
    ) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(resumen.avanceProyectado).background(MaterialTheme.colorScheme.tertiary))
        Box(Modifier.fillMaxHeight().fillMaxWidth(resumen.avance).background(MaterialTheme.colorScheme.primary))
    }
}

@Composable
private fun Leyenda(color: Color, texto: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(10.dp).background(color, CircleShape))
        Text(texto, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun Faltante(resumen: Resumen, alAbrir: (String) -> Unit) {
    val (objetos, armas) = resumen.faltante
    when {
        armas == 0 -> {
            Text(pluralStringResource(R.plurals.objetos_bastan, objetos, objetos))
            for (item in resumen.porSubir.take(minOf(objetos, OBJETOS_VISIBLES))) FilaPorSubir(item, alAbrir)
            val resto = objetos - OBJETOS_VISIBLES
            if (resto > 0) Text(pluralStringResource(R.plurals.y_mas, resto, resto))
        }
        objetos == 0 -> Text(pluralStringResource(R.plurals.armas_sin_inventario, armas, armas))
        else -> {
            Text(pluralStringResource(R.plurals.objetos_no_alcanzan, objetos, objetos))
            Text(pluralStringResource(R.plurals.armas_adicionales, armas, armas))
        }
    }
}

@Composable
private fun FilaPorSubir(item: PorSubir, alAbrir: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { alAbrir(item.objeto.id) }.heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(item.objeto.nombre, Modifier.weight(1f))
        Text(
            stringResource(R.string.puntos, formatear(item.puntosPendientes)),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
fun Tarjeta(titulo: String, contenido: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium)
            contenido()
        }
    }
}
