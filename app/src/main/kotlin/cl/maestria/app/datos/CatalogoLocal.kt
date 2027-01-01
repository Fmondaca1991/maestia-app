package cl.maestria.app.datos

import android.content.Context
import android.util.AtomicFile
import androidx.core.content.edit
import cl.maestria.nucleo.Catalogo
import cl.maestria.nucleo.CatalogoInvalido
import cl.maestria.nucleo.leerCatalogo
import cl.maestria.nucleo.revisarActualizacion
import java.io.File
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** @property nuevos ids que llegaron con una actualización y que el usuario todavía no marca como vistos. */
data class CatalogoEnUso(val catalogo: Catalogo, val nuevos: Set<String>)

/**
 * El catálogo en uso: el que trae la APK o el descargado, según cuál sea más nuevo.
 * Vive en un archivo aparte de la base, así que cambiarlo nunca toca el progreso.
 */
class CatalogoLocal(private val contexto: Context) {
    private val archivo = File(contexto.filesDir, "catalogo.json")
    private val preferencias = contexto.getSharedPreferences("catalogo", Context.MODE_PRIVATE)
    private val turno = Mutex()
    private val enUso = MutableStateFlow<CatalogoEnUso?>(null)

    /** Emite el actual y después cada cambio. Es null solo si tampoco se pudo leer el de la APK. */
    val cambios: Flow<CatalogoEnUso?> = flow {
        actual()
        emitAll(enUso)
    }

    /** Se lee del disco una sola vez. */
    suspend fun actual(): CatalogoEnUso? = turno.withLock { cargar() }

    /**
     * Reemplaza el catálogo por [texto] si sirve. Si no, lanza [CatalogoInvalido] y todo queda como estaba.
     *
     * @return cuántos objetos nuevos trae, o null si ya se tenía esa versión.
     */
    suspend fun actualizar(texto: String): Int? = turno.withLock {
        val anterior = cargar() ?: throw CatalogoInvalido("no hay un catálogo anterior con qué compararlo")
        val nuevo = revisarActualizacion(texto, anterior.catalogo) ?: return@withLock null
        guardar(texto)
        enUso.value = conNuevos(nuevo)
        val conocidos = anterior.catalogo.objetos.mapTo(HashSet()) { it.id }
        nuevo.objetos.count { it.id !in conocidos }
    }

    suspend fun marcarVistos() = turno.withLock {
        preferencias.edit { remove(NUEVOS) }
        enUso.value = enUso.value?.copy(nuevos = emptySet())
    }

    private fun cargar(): CatalogoEnUso? {
        enUso.value?.let { return it }
        val incluido = leer { contexto.assets.open(archivo.name).bufferedReader().use { it.readText() } }
        val descargado = if (archivo.exists()) leer { AtomicFile(archivo).readFully().decodeToString() } else null
        // Una versión nueva de la app puede traer un catálogo más reciente que el descargado.
        val mejor = listOfNotNull(incluido, descargado).maxByOrNull { it.version } ?: return null
        return conNuevos(mejor).also { enUso.value = it }
    }

    private fun leer(texto: () -> String): Catalogo? = try {
        leerCatalogo(texto())
    } catch (_: CatalogoInvalido) {
        null
    } catch (_: IOException) {
        null
    }

    /** Escribe todo o nada: si se corta a la mitad, queda el archivo anterior. */
    private fun guardar(texto: String) {
        val destino = AtomicFile(archivo)
        val salida = destino.startWrite()
        try {
            salida.write(texto.encodeToByteArray())
        } catch (e: IOException) {
            destino.failWrite(salida)
            throw e
        }
        destino.finishWrite(salida)
    }

    /** Compara con los ids ya conocidos. La primera vez ninguno es novedad. */
    private fun conNuevos(catalogo: Catalogo): CatalogoEnUso {
        val ids = catalogo.objetos.mapTo(HashSet()) { it.id }
        val conocidos = preferencias.getStringSet(CONOCIDOS, null)
        val anteriores = preferencias.getStringSet(NUEVOS, null).orEmpty()
        val nuevos = if (conocidos == null) emptySet() else ((ids - conocidos) + anteriores).intersect(ids)
        preferencias.edit {
            putStringSet(CONOCIDOS, ids)
            putStringSet(NUEVOS, nuevos)
        }
        return CatalogoEnUso(catalogo, nuevos)
    }

    private companion object {
        const val CONOCIDOS = "conocidos"
        const val NUEVOS = "nuevos"
    }
}
