package cl.maestria.app

import android.app.Application
import androidx.room.Room
import androidx.work.WorkManager
import cl.maestria.app.datos.BaseDatos
import cl.maestria.app.datos.CatalogoLocal
import cl.maestria.app.datos.Repositorio
import cl.maestria.app.datos.descargarTexto
import cl.maestria.app.widget.actualizarWidgets
import cl.maestria.nucleo.CatalogoInvalido
import cl.maestria.nucleo.Objeto
import cl.maestria.nucleo.conPropios
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** En qué terminó una revisión del catálogo. Salvo en [Actualizado], sigue en uso el anterior. */
sealed interface ResultadoCatalogo {
    data class Actualizado(val version: Int, val nuevos: Int) : ResultadoCatalogo
    data object AlDia : ResultadoCatalogo
    data object SinConexion : ResultadoCatalogo
    data class Rechazado(val motivo: String) : ResultadoCatalogo
}

class MaestriaApp : Application() {
    // Vive tanto como el proceso: los widgets se actualizan aunque se cierre la pantalla que hizo el cambio.
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Sin migración destructiva: si falta una migración es preferible un error a borrar los datos.
    private val base by lazy { Room.databaseBuilder(this, BaseDatos::class.java, "maestria.db").build() }

    val repositorio by lazy {
        Repositorio(base, alCambiar = { alcance.launch { actualizarWidgets(this@MaestriaApp) } })
    }

    /** Catálogo que comparten las pantallas y los widgets. */
    val catalogo by lazy { CatalogoLocal(this) }

    /** Las pruebas la cambian para no salir a internet. */
    var direccionCatalogo: String = BuildConfig.DIRECCION_CATALOGO

    override fun onCreate() {
        super.onCreate()
        // WorkManager se inicia solo antes de llegar aquí, salvo en las pruebas.
        if (WorkManager.isInitialized()) alcance.launch { RevisionSemanal.programar(this@MaestriaApp) }
    }

    /** Objetos del catálogo y los agregados a mano; vacía si no se pudo leer el catálogo. */
    suspend fun objetos(): List<Objeto> = catalogo.actual()?.catalogo?.objetos.orEmpty().conPropios(repositorio.leer().datos)

    /** Descarga el catálogo y lo usa si sirve. Nunca toca el progreso. */
    suspend fun actualizarCatalogo(): ResultadoCatalogo = withContext(Dispatchers.IO) {
        try {
            val nuevos = catalogo.actualizar(descargarTexto(direccionCatalogo)) ?: return@withContext ResultadoCatalogo.AlDia
            actualizarWidgets(this@MaestriaApp)
            ResultadoCatalogo.Actualizado(catalogo.actual()?.catalogo?.version ?: 0, nuevos)
        } catch (_: IOException) {
            ResultadoCatalogo.SinConexion
        } catch (e: CatalogoInvalido) {
            ResultadoCatalogo.Rechazado(e.message.orEmpty())
        }
    }
}
