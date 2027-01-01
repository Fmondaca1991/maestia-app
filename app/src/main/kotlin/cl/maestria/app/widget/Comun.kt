package cl.maestria.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import cl.maestria.app.MaestriaApp
import cl.maestria.app.MainActivity
import cl.maestria.app.R
import cl.maestria.app.datos.UltimoCambio
import cl.maestria.app.ui.Claro
import cl.maestria.app.ui.Oscuro
import cl.maestria.nucleo.Resumen
import cl.maestria.nucleo.calcularResumen
import cl.maestria.nucleo.conPropios
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn

data class EstadoWidget(val resumen: Resumen, val ultimoCambio: UltimoCambio?)

/**
 * Lo que muestran los widgets, al día con la base y el catálogo; null si no se pudo leer el catálogo.
 * Se observa porque Glance no vuelve a llamar a provideGlance mientras la sesión siga abierta.
 */
internal fun estadosWidget(contexto: Context): Flow<EstadoWidget?> {
    val app = contexto.applicationContext as MaestriaApp
    return combine(app.catalogo.cambios, app.repositorio.guardado) { enUso, (datos, ultimo) ->
        enUso?.let { EstadoWidget(calcularResumen(it.catalogo.objetos.conPropios(datos), datos.progresos, datos.puntosExtra), ultimo) }
    }.flowOn(Dispatchers.Default)
}

/** Actualiza todas las copias de los widgets que muestran datos. El buscador no muestra ninguno. */
suspend fun actualizarWidgets(contexto: Context) {
    RangoWidget().updateAll(contexto)
    PorSubirWidget().updateAll(contexto)
}

private val colores = ColorProviders(light = Claro, dark = Oscuro)

@Composable
internal fun TemaWidget(contenido: @Composable () -> Unit) = GlanceTheme(colores, contenido)

/** Fondo común. Tocar donde no hay otra acción abre la app. */
@Composable
internal fun Marco(horizontal: Dp = 12.dp, vertical: Dp = 10.dp, contenido: @Composable () -> Unit) {
    Box(
        GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(ImageProvider(R.drawable.fondo_widget))
            .clickable(actionStartActivity(MainActivity.intent(LocalContext.current)))
            .padding(horizontal, vertical),
        content = contenido,
    )
}

@Composable
internal fun Texto(
    texto: String,
    modifier: GlanceModifier = GlanceModifier,
    tamano: TextUnit = 14.sp,
    color: ColorProvider = GlanceTheme.colors.onSurface,
    peso: FontWeight = FontWeight.Normal,
    lineas: Int = 1,
) = Text(texto, modifier, TextStyle(color = color, fontSize = tamano, fontWeight = peso), maxLines = lineas)
