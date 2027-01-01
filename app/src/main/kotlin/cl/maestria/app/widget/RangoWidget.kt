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
import cl.maestria.app.nombreSiguiente
import cl.maestria.nucleo.Resumen
import cl.maestria.nucleo.etiquetaRango
import cl.maestria.nucleo.legendario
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
        // Una sola fila de la pantalla de inicio. En ninguna cabe cuántos objetos faltan.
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

    val recursos = contexto.resources
    val largo = recursos.getString(R.string.widget_avance, resumen.porcentaje, recursos.nombreSiguiente(resumen.rango))
    when {
        tamano.height < RangoWidget.PEQUENO.height && tamano.width < RangoWidget.FILA.width -> Marco(vertical = 4.dp) {
            Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                RangoCorto(resumen, 18.sp)
                Barra(resumen)
            }
        }

        tamano.height < RangoWidget.PEQUENO.height -> Marco(vertical = 4.dp) {
            Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                RangoYAvance(resumen, 18.sp, largo, lineas = 1)
                Barra(resumen)
            }
        }

        tamano.width >= RangoWidget.ANCHO.width -> Marco {
            Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                RangoYAvance(resumen, 24.sp, largo, lineas = 2)
                Spacer(GlanceModifier.height(4.dp))
                Barra(resumen)
                Spacer(GlanceModifier.height(4.dp))
                Row(GlanceModifier.fillMaxWidth()) {
                    Texto(textoObjetos(contexto, resumen), GlanceModifier.defaultWeight(), tamano = 12.sp, lineas = 2)
                    Spacer(GlanceModifier.width(8.dp))
                    Proyeccion(resumen)
                }
            }
        }

        else -> Marco(horizontal = 10.dp, vertical = 6.dp) {
            Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                RangoCorto(resumen, 22.sp)
                Barra(resumen)
                Spacer(GlanceModifier.height(2.dp))
                Texto(textoObjetos(contexto, resumen), tamano = 12.sp, lineas = 2)
                if (tamano.height >= RangoWidget.ALTO.height) Proyeccion(resumen)
            }
        }
    }
}

/** "30 + 76 %", para donde la frase completa no cabe. */
@Composable
private fun RangoCorto(resumen: Resumen, tamano: TextUnit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Texto(etiquetaRango(resumen.rango), tamano = tamano, color = GlanceTheme.colors.primary, peso = FontWeight.Bold)
        Spacer(GlanceModifier.width(6.dp))
        Texto(LocalContext.current.getString(R.string.widget_porcentaje, resumen.porcentaje), tamano = 14.sp)
    }
}

/** Se lee de corrido: "Rango 30 + 76 % para Legendario 1". */
@Composable
private fun RangoYAvance(resumen: Resumen, tamano: TextUnit, avance: String, lineas: Int) {
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Rango(resumen, tamano)
        Spacer(GlanceModifier.width(6.dp))
        Texto(avance, GlanceModifier.defaultWeight(), tamano = 12.sp, lineas = lineas)
    }
}

@Composable
private fun Rango(resumen: Resumen, tamano: TextUnit) {
    val legendario = legendario(resumen.rango)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Texto(
            LocalContext.current.getString(if (legendario != null) R.string.widget_legendario else R.string.widget_rango),
            tamano = 12.sp,
            color = GlanceTheme.colors.onSurfaceVariant,
        )
        Spacer(GlanceModifier.width(6.dp))
        Texto("${legendario ?: resumen.rango}", tamano = tamano, color = GlanceTheme.colors.primary, peso = FontWeight.Bold)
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
                resumen.porcentaje,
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

/** Cuántos objetos faltan para subir: los que tengo por subir y, si no alcanzan, armas de 3.000 puntos. */
private fun textoObjetos(contexto: Context, resumen: Resumen): String {
    val (objetos, armas) = resumen.faltante
    val recursos = contexto.resources
    if (objetos == 0) return recursos.getQuantityString(R.plurals.widget_armas, armas, armas)
    val texto = recursos.getQuantityString(R.plurals.widget_objetos, objetos, objetos)
    return if (armas == 0) texto else recursos.getQuantityString(R.plurals.widget_armas_mas, armas, texto, armas)
}
