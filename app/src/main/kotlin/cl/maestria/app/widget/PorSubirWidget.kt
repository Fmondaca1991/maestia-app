package cl.maestria.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import cl.maestria.app.MaestriaApp
import cl.maestria.app.MainActivity
import cl.maestria.app.R
import cl.maestria.app.datos.UltimoCambio
import cl.maestria.app.formatear
import cl.maestria.nucleo.PorSubir
import kotlinx.coroutines.flow.first

/**
 * Desde Android 12L la lista viaja completa en un mensaje al launcher, que admite unos 500 KB.
 * Cada fila pesa cerca de 5,5 KB, así que se acota con holgura. WidgetTest mide el total.
 */
const val FILAS_MAXIMAS = 60

/** Último cambio hecho desde esta copia. Solo ese se ofrece deshacer aquí, nunca uno hecho en otra parte. */
private val claveCambio = longPreferencesKey("cambio")

/** Grupo del catálogo que muestra esta copia. Sin valor, muestra todos. */
private val claveGrupo = stringPreferencesKey("grupo")

/** "Por subir": lista de objetos por subir, de todos los grupos o de uno. Cada copia recuerda el suyo. */
class PorSubirWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val estados = estadosWidget(context)
        val inicial = estados.first()
        provideContent {
            val estado by estados.collectAsState(inicial)
            val propio = currentState<Preferences>()
            TemaWidget {
                ContenidoPorSubir(estado, propio[claveGrupo], estado?.ultimoCambio?.takeIf { it.id == propio[claveCambio] })
            }
        }
    }

    companion object {
        suspend fun grupo(contexto: Context, id: GlanceId): String? =
            getAppWidgetState(contexto, PreferencesGlanceStateDefinition, id)[claveGrupo]

        /** Fija el grupo de una copia; null para todos. */
        suspend fun elegirGrupo(contexto: Context, id: GlanceId, grupo: String?) {
            updateAppWidgetState(contexto, id) { if (grupo == null) it.remove(claveGrupo) else it[claveGrupo] = grupo }
            PorSubirWidget().update(contexto, id)
        }
    }

    class Masterizar : ActionCallback {
        override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
            val app = context.applicationContext as MaestriaApp
            val objeto = app.catalogo()?.objetos?.find { it.id == parameters[OBJETO] } ?: return
            val descripcion = context.getString(R.string.cambio_masterizado, objeto.nombre)
            // Es null si ya estaba masterizado, por ejemplo con un doble toque: se conserva el "Deshacer" del primero.
            val cambio = app.repositorio.modificar(descripcion) { it.masterizar(objeto) } ?: return
            updateAppWidgetState(context, glanceId) { it[claveCambio] = cambio.id }
            PorSubirWidget().update(context, glanceId)
        }

        companion object {
            val OBJETO = ActionParameters.Key<String>("objeto")
        }
    }

    class Deshacer : ActionCallback {
        override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
            val app = context.applicationContext as MaestriaApp
            parameters[CAMBIO]?.let { app.repositorio.deshacer(it) }
            updateAppWidgetState(context, glanceId) { it.remove(claveCambio) }
            PorSubirWidget().update(context, glanceId)
        }

        companion object {
            val CAMBIO = ActionParameters.Key<Long>("cambio")
        }
    }
}

class PorSubirWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = PorSubirWidget()
}

@Composable
private fun ContenidoPorSubir(estado: EstadoWidget?, grupo: String?, deshacer: UltimoCambio?) = Marco {
    val contexto = LocalContext.current
    if (estado == null) return@Marco Texto(contexto.getString(R.string.error_catalogo), lineas = 3)

    val lista = estado.resumen.porSubir.filter { grupo == null || it.objeto.grupo == grupo }
    Column(GlanceModifier.fillMaxSize()) {
        Texto(
            contexto.getString(R.string.widget_titulo_lista, grupo ?: contexto.getString(R.string.widget_por_subir), lista.size),
            GlanceModifier.fillMaxWidth(),
            color = GlanceTheme.colors.primary,
            peso = FontWeight.Bold,
        )
        if (deshacer != null) FilaDeshacer(deshacer) else Spacer(GlanceModifier.height(4.dp))
        if (lista.isEmpty()) {
            val vacio = if (grupo == null) R.string.widget_vacio else R.string.widget_vacio_grupo
            return@Column Texto(contexto.getString(vacio), lineas = 3, color = GlanceTheme.colors.onSurfaceVariant)
        }
        LazyColumn(GlanceModifier.fillMaxWidth().defaultWeight()) {
            items(lista.take(FILAS_MAXIMAS)) { Fila(it) }
            val resto = lista.size - FILAS_MAXIMAS
            if (resto > 0) {
                item {
                    Texto(
                        contexto.resources.getQuantityString(R.plurals.widget_mas, resto, resto),
                        GlanceModifier.fillMaxWidth().padding(vertical = 14.dp).clickable(actionStartActivity(MainActivity.intent(contexto))),
                        color = GlanceTheme.colors.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun Fila(item: PorSubir) {
    val contexto = LocalContext.current
    val objeto = item.objeto
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(
            GlanceModifier
                .defaultWeight()
                .padding(vertical = 6.dp)
                .clickable(actionStartActivity(MainActivity.intent(contexto, objeto.id))),
        ) {
            Texto(objeto.nombre, peso = FontWeight.Medium)
            val rango = objeto.rangoMax - (item.puntosPendientes / objeto.puntosPorRango).toInt()
            Texto(
                contexto.getString(R.string.widget_pendiente, formatear(item.puntosPendientes), rango, objeto.rangoMax),
                tamano = 12.sp,
                color = GlanceTheme.colors.onSurfaceVariant,
            )
        }
        Box(
            GlanceModifier
                .size(48.dp)
                .clickable(actionRunCallback<PorSubirWidget.Masterizar>(actionParametersOf(PorSubirWidget.Masterizar.OBJETO to objeto.id))),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                ImageProvider(R.drawable.ic_listo),
                contentDescription = contexto.getString(R.string.masterizar_nombre, objeto.nombre),
                modifier = GlanceModifier.size(24.dp),
                colorFilter = ColorFilter.tint(GlanceTheme.colors.primary),
            )
        }
    }
}

@Composable
private fun FilaDeshacer(cambio: UltimoCambio) {
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Texto(cambio.descripcion, GlanceModifier.defaultWeight(), tamano = 12.sp)
        Texto(
            LocalContext.current.getString(R.string.deshacer),
            GlanceModifier
                .padding(horizontal = 12.dp, vertical = 14.dp)
                .clickable(actionRunCallback<PorSubirWidget.Deshacer>(actionParametersOf(PorSubirWidget.Deshacer.CAMBIO to cambio.id))),
            color = GlanceTheme.colors.primary,
            peso = FontWeight.Bold,
        )
    }
}
