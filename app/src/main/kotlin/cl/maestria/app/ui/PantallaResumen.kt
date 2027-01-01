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
import androidx.compose.foundation.layout.wrapContentHeight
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import cl.maestria.app.R
import cl.maestria.app.formatear
import cl.maestria.app.nombreRango
import cl.maestria.app.textoAvance
import cl.maestria.nucleo.Objeto
import cl.maestria.nucleo.ParaUnir
import cl.maestria.nucleo.PorSubir
import cl.maestria.nucleo.Resumen
import cl.maestria.nucleo.SeccionZona
import cl.maestria.nucleo.ZONA_MERCADO
import cl.maestria.nucleo.ZonaDeFarmeo
import cl.maestria.nucleo.etiquetaRango

private const val OBJETOS_VISIBLES = 5
private const val ZONAS_VISIBLES = 3

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PantallaResumen(
    resumen: Resumen,
    zonas: List<ZonaDeFarmeo>,
    nuevos: List<Objeto>,
    porUnir: List<ParaUnir>,
    vacio: Boolean,
    alMarcarVistos: () -> Unit,
    alUnir: (ParaUnir) -> Unit,
    alAbrir: (String) -> Unit,
    alAbrirZona: (ZonaDeFarmeo) -> Unit,
    alVerFarmeo: () -> Unit,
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
        if (nuevos.isNotEmpty()) {
            Tarjeta(pluralStringResource(R.plurals.objetos_nuevos, nuevos.size, nuevos.size)) {
                for (objeto in nuevos.take(OBJETOS_VISIBLES)) {
                    Text(
                        objeto.nombre,
                        Modifier.fillMaxWidth().clickable { alAbrir(objeto.id) }.heightIn(min = 48.dp).wrapContentHeight(),
                    )
                }
                val resto = nuevos.size - OBJETOS_VISIBLES
                if (resto > 0) Text(pluralStringResource(R.plurals.y_mas, resto, resto))
                TextButton(alMarcarVistos) { Text(stringResource(R.string.entendido)) }
            }
        }
        for (par in porUnir) TarjetaUnir(par, alUnir)
        Tarjeta(stringResource(R.string.para_llegar_a, etiquetaRango(resumen.rango + 1))) {
            Faltante(resumen, alAbrir)
            if (resumen.porSubir.isNotEmpty()) TextButton(alVerListos) { Text(stringResource(R.string.ver_listos)) }
        }
        val mejores = zonas.filter { it.seccion == SeccionZona.JUGAR }.take(ZONAS_VISIBLES)
        val comprar = zonas.filter { it.seccion == SeccionZona.COMPRAR }
        if (mejores.isNotEmpty() || comprar.isNotEmpty()) {
            Tarjeta(stringResource(R.string.titulo_farmeo)) {
                for (zona in mejores) {
                    Text(
                        pluralStringResource(R.plurals.zona_con_pendientes, zona.objetos.size, zona.nombre, zona.objetos.size),
                        Modifier.fillMaxWidth().clickable { alAbrirZona(zona) }.heightIn(min = 48.dp).wrapContentHeight(),
                    )
                }
                for (zona in comprar) {
                    val texto = if (zona.nombre == ZONA_MERCADO) R.plurals.tambien_comprar else R.plurals.tambien_investigar
                    Text(
                        pluralStringResource(texto, zona.objetos.size, zona.objetos.size, zona.nombre),
                        Modifier.fillMaxWidth().clickable { alAbrirZona(zona) }.heightIn(min = 48.dp).wrapContentHeight(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(alVerFarmeo) { Text(stringResource(R.string.ver_zonas)) }
            }
        }
        Tarjeta(stringResource(R.string.subiendo_todo)) {
            if (resumen.porSubir.isEmpty()) {
                Text(stringResource(R.string.nada_por_subir))
            } else {
                Text(
                    stringResource(
                        R.string.llegarias_a,
                        LocalResources.current.nombreRango(resumen.rangoProyectado),
                        resumen.porcentajeProyectado,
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
    var conPuntos by rememberSaveable { mutableStateOf(false) }
    val accion = stringResource(if (conPuntos) R.string.ocultar_puntos else R.string.ver_puntos)
    Column(
        Modifier.fillMaxWidth().clickable(onClickLabel = accion) { conPuntos = !conPuntos },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.rango_de_maestria), style = MaterialTheme.typography.titleMedium)
        Text(
            etiquetaRango(resumen.rango),
            style = MaterialTheme.typography.displayLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(LocalResources.current.textoAvance(resumen.rango, resumen.porcentaje), style = MaterialTheme.typography.titleLarge)
        BarraDoble(resumen, siguiente)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Leyenda(MaterialTheme.colorScheme.primary, stringResource(R.string.leyenda_ganado))
            Leyenda(MaterialTheme.colorScheme.tertiary, stringResource(R.string.leyenda_equipo))
        }
        if (conPuntos) {
            Text(stringResource(R.string.puntos_para_siguiente, formatear(resumen.puntosParaSiguiente), siguiente))
            Text(stringResource(R.string.puntos_totales, formatear(resumen.puntos)))
            if (resumen.porSubir.isNotEmpty()) Text(stringResource(R.string.puntos_proyectados, formatear(resumen.puntosProyectados)))
        } else {
            Text(
                stringResource(R.string.toca_para_puntos),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Dos tonos: lo ganado encima de lo que sumaría el equipo. */
@Composable
private fun BarraDoble(resumen: Resumen, siguiente: String) {
    val descripcion = stringResource(
        R.string.barra_descripcion,
        siguiente,
        resumen.porcentaje,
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
