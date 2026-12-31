package cl.maestria.app

import android.app.Application
import androidx.room.Room
import cl.maestria.app.datos.BaseDatos
import cl.maestria.app.datos.Repositorio
import cl.maestria.app.widget.actualizarWidgets
import cl.maestria.nucleo.Catalogo
import cl.maestria.nucleo.CatalogoInvalido
import cl.maestria.nucleo.leerCatalogo
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

class MaestriaApp : Application() {
    // Vive tanto como el proceso: los widgets se actualizan aunque se cierre la pantalla que hizo el cambio.
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Sin migración destructiva: si falta una migración es preferible un error a borrar los datos.
    private val base by lazy { Room.databaseBuilder(this, BaseDatos::class.java, "maestria.db").build() }

    val repositorio by lazy {
        Repositorio(base, alCambiar = { alcance.launch { actualizarWidgets(this@MaestriaApp) } })
    }

    private val catalogoIncluido = alcance.async(start = CoroutineStart.LAZY) {
        try {
            leerCatalogo(assets.open("catalogo.json").bufferedReader().use { it.readText() })
        } catch (_: CatalogoInvalido) {
            null
        } catch (_: IOException) {
            null
        }
    }

    /** Catálogo que comparten las pantallas y los widgets, o null si no se pudo leer. Se lee una sola vez. */
    suspend fun catalogo(): Catalogo? = catalogoIncluido.await()
}
