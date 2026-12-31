package cl.maestria.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import cl.maestria.nucleo.Catalogo
import cl.maestria.nucleo.leerCatalogo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { TemaMaestria { PantallaInicio(cargar = { leerCatalogoIncluido(applicationContext) }) } }
    }
}

/** Lee la copia del catálogo que viene dentro de la APK. */
suspend fun leerCatalogoIncluido(contexto: Context): Catalogo = withContext(Dispatchers.IO) {
    leerCatalogo(contexto.assets.open("catalogo.json").bufferedReader().use { it.readText() })
}
