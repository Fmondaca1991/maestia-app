package cl.maestria.app.widget

import android.content.Context
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import cl.maestria.app.R
import cl.maestria.app.formatear
import cl.maestria.nucleo.Resumen
import cl.maestria.nucleo.etiquetaRango
import kotlinx.coroutines.flow.first

/** "Mi rango": rango, barra en dos tonos y lo que falta para el siguiente. */
class RangoWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(MINIMO, FILA, PEQUENO, ALTO, ANCHO))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val estados = estadosWidget(context)
        val inicial = estados.first()
        provideContent {
            val estado by estados.collectAsState(inicial)
            TemaWidget { ContenidoRango(estado?.resumen) }
        }
    }

    companion object {
        // Una sola fila de la pantalla de inicio. En la más angosta no cabe lo que falta.
        val MINIMO = DpSize(110.dp, 40.dp)
        val FILA = DpSize(200.dp, 40.dp)
        val PEQUENO = DpSize(110.dp, 90.dp)
        val ALTO = DpSize(110.dp, 125.dp)
        val ANCHO = DpSize(220.dp, 90.dp)
    }
}

/** El sistema pide actualizar cada widget al agregarlo, al reiniciar el teléfono y al instalar una versión nueva. */
class RangoWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = RangoWidget()
}

@Composable
private fun ContenidoRango(resumen: Resumen?) {
    val contexto = LocalContext.current
    val tamano = LocalSize.current
    if (resumen == null) return Marco { Texto(contexto.getString(R.string.error_catalogo), lineas = 3) }

    when {
        tamano.height < RangoWidget.PEQUENO.height && tamano.width < RangoWidget.FILA.width -> Marco(vertical = 4.dp) {
            Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Rango(resumen, 18.sp)
                Barra(resumen)
            }
        }

        tamano.height < RangoWidget.PEQUENO.height -> Marco(vertical = 4.dp) {
            Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Rango(resumen, 20.sp)
                Spacer(GlanceModifier.width(10.dp))
                Column(GlanceModifier.defaultWeight()) {
                    Barra(resumen)
                    Texto(contexto.getString(R.string.widget_faltan_pts, formatear(resumen.puntosParaSiguiente)), tamano = 12.sp)
                }
            }
        }

        tamano.width >= RangoWidget.ANCHO.width -> Marco {
            Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Rango(resumen, 24.sp)
                    Spacer(GlanceModifier.defaultWeight())
                    Proyeccion(resumen)
                }
                Spacer(GlanceModifier.height(4.dp))
                Barra(resumen)
                Spacer(GlanceModifier.height(4.dp))
                val puntos = contexto.getString(R.string.widget_faltan_puntos, formatear(resumen.puntosParaSiguiente))
                Texto("$puntos · ${textoObjetos(contexto, resumen)}", tamano = 12.sp, lineas = 2)
            }
        }

        else -> Marco(horizontal = 10.dp, vertical = 6.dp) {
            Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Rango(resumen, 22.sp)
                Barra(resumen)
                Spacer(GlanceModifier.height(2.dp))
                Texto(contexto.getString(R.string.widget_faltan_pts, formatear(resumen.puntosParaSiguiente)), tamano = 12.sp)
                Texto(textoObjetos(contexto, resumen), tamano = 12.sp)
                if (tamano.height >= RangoWidget.ALTO.height) Proyeccion(resumen)
            }
        }
    }
}

@Composable
private fun Rango(resumen: Resumen, tamano: TextUnit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Texto(LocalContext.current.getString(R.string.widget_rango), tamano = 12.sp, color = GlanceTheme.colors.onSurfaceVariant)
        Spacer(GlanceModifier.width(6.dp))
        Texto(etiquetaRango(resumen.rango), tamano = tamano, color = GlanceTheme.colors.primary, peso = FontWeight.Bold)
    }
}

/** Glance no tiene una barra de dos tonos; la de Android sí, con su progreso secundario. */
@Composable
private fun Barra(resumen: Resumen) {
    val contexto = LocalContext.current
    val vistas = RemoteViews(contexto.packageName, R.layout.barra_widget).apply {
        setProgressBar(R.id.barra, 1000, (resumen.avance * 1000).toInt(), false)
        setInt(R.id.barra, "setSecondaryProgress", (resumen.avanceProyectado * 1000).toInt())
        setContentDescription(
            R.id.barra,
            contexto.getString(
                R.string.barra_descripcion,
                etiquetaRango(resumen.rango + 1),
                (resumen.avance * 100).toInt(),
                (resumen.avanceProyectado * 100).toInt(),
            ),
        )
    }
    AndroidRemoteViews(vistas, GlanceModifier.fillMaxWidth().height(10.dp))
}

@Composable
private fun Proyeccion(resumen: Resumen) = Texto(
    LocalContext.current.getString(R.string.widget_proyectado, etiquetaRango(resumen.rangoProyectado)),
    tamano = 12.sp,
    color = GlanceTheme.colors.onSurfaceVariant,
)

/** Los puntos que faltan, dichos en objetos: los que tengo por subir y, si no alcanzan, armas de 3.000 puntos. */
private fun textoObjetos(contexto: Context, resumen: Resumen): String {
    val (objetos, armas) = resumen.faltante
    val recursos = contexto.resources
    if (objetos == 0) return recursos.getQuantityString(R.plurals.widget_armas, armas, armas)
    val texto = recursos.getQuantityString(R.plurals.widget_objetos, objetos, objetos)
    return if (armas == 0) texto else recursos.getQuantityString(R.plurals.widget_armas_mas, armas, texto, armas)
}
