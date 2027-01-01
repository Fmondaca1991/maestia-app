package cl.maestria.app

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.lifecycleScope
import cl.maestria.app.ui.GruposPorSubir
import cl.maestria.app.ui.PantallaElegirGrupo
import cl.maestria.app.ui.TemaMaestria
import cl.maestria.app.widget.PorSubirWidget
import cl.maestria.nucleo.calcularResumen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Se abre al agregar un widget "Por subir", y después al reconfigurarlo, para elegir qué grupo muestra. */
class ElegirGrupoActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val numero = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val resultado = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, numero)
        // Si se sale sin elegir, el launcher no agrega el widget.
        setResult(Activity.RESULT_CANCELED, resultado)
        val esMio = AppWidgetManager.getInstance(this).getAppWidgetInfo(numero)?.provider?.packageName == packageName
        if (!esMio) return finish()
        val widget = GlanceAppWidgetManager(this).getGlanceIdBy(numero)

        enableEdgeToEdge()
        setContent {
            var grupos by remember { mutableStateOf<GruposPorSubir?>(null) }
            LaunchedEffect(Unit) { grupos = withContext(Dispatchers.IO) { cargar(widget) } }
            TemaMaestria {
                PantallaElegirGrupo(grupos) { elegido ->
                    lifecycleScope.launch {
                        PorSubirWidget.elegirGrupo(this@ElegirGrupoActivity, widget, elegido)
                        setResult(Activity.RESULT_OK, resultado)
                        finish()
                    }
                }
            }
        }
    }

    private suspend fun cargar(widget: GlanceId): GruposPorSubir {
        val app = application as MaestriaApp
        val objetos = app.catalogo()?.objetos.orEmpty()
        val datos = app.repositorio.leer().datos
        val porSubir = calcularResumen(objetos, datos.progresos, datos.puntosExtra).porSubir.groupingBy { it.objeto.grupo }.eachCount()
        return GruposPorSubir(
            cantidades = objetos.map { it.grupo }.distinct().associateWith { porSubir[it] ?: 0 },
            actual = PorSubirWidget.grupo(this, widget),
        )
    }
}
