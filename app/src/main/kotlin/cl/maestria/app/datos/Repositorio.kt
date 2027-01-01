package cl.maestria.app.datos

import androidx.room.withTransaction
import cl.maestria.nucleo.Cambio
import cl.maestria.nucleo.DatosUsuario
import cl.maestria.nucleo.Progreso
import cl.maestria.nucleo.cambioEntre
import cl.maestria.nucleo.objetoPropio
import cl.maestria.nucleo.revertir
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private const val CAMBIOS_GUARDADOS = 50

data class UltimoCambio(val id: Long, val descripcion: String)

data class Guardado(val datos: DatosUsuario, val ultimoCambio: UltimoCambio?)

/**
 * Único lugar que escribe los datos del usuario. Cada cambio es una transacción y queda en el historial.
 *
 * @param alCambiar se llama después de cada cambio ya guardado, venga de la app o del widget.
 */
class Repositorio(private val base: BaseDatos, private val alCambiar: () -> Unit = {}) {
    private val dao = base.dao()

    /** Emite al empezar y después de cada cambio. Lee todo en una transacción, así nunca muestra datos a medias. */
    val guardado: Flow<Guardado> =
        base.invalidationTracker.createFlow("progreso", "pieza", "propio", "ajustes", "historial")
            .conflate()
            .map { leer() }

    suspend fun leer(): Guardado = base.withTransaction {
        Guardado(leerDatos(), dao.ultimoCambio()?.let { UltimoCambio(it.id, it.descripcion) })
    }

    /**
     * Aplica [transformar] sobre los datos actuales. Si algo falla, no queda nada escrito.
     *
     * @return el cambio guardado, o null si los datos quedaron iguales.
     */
    suspend fun modificar(descripcion: String, transformar: (DatosUsuario) -> DatosUsuario): UltimoCambio? =
        base.withTransaction {
            val antes = leerDatos()
            val despues = transformar(antes)
            val cambio = cambioEntre(antes, despues) ?: return@withTransaction null
            escribir(cambio, despues)
            val id = dao.insertar(HistorialFila(descripcion = descripcion, cambio = Json.encodeToString(cambio)))
            dao.recortarHistorial(id, CAMBIOS_GUARDADOS)
            UltimoCambio(id, descripcion)
        }?.also { alCambiar() }

    /** Deshace el cambio [id] solo si sigue siendo el último, para no pisar uno posterior. */
    suspend fun deshacer(id: Long): UltimoCambio? = base.withTransaction {
        val fila = dao.ultimoCambio()?.takeIf { it.id == id } ?: return@withTransaction null
        val cambio = Json.decodeFromString<Cambio>(fila.cambio)
        escribir(cambio, leerDatos().revertir(cambio))
        dao.borrarCambio(fila.id)
        UltimoCambio(fila.id, fila.descripcion)
    }?.also { alCambiar() }

    private suspend fun leerDatos(): DatosUsuario {
        val piezas = dao.piezas().groupBy { it.objetoId }
        return DatosUsuario(
            progresos = dao.progresos().associate { fila ->
                val suyas = piezas[fila.objetoId].orEmpty().associate { it.nombre to it.cantidad }
                fila.objetoId to Progreso(fila.tengo, fila.rango, suyas)
            },
            puntosExtra = dao.ajustes()?.puntosExtra ?: 0,
            propios = dao.propios().associate { it.id to objetoPropio(it.id, it.nombre, it.grupo, it.puntosPorRango, it.rangoMax) },
        )
    }

    /** Escribe en la base solo lo que tocó [cambio], con los valores de [datos]. */
    private suspend fun escribir(cambio: Cambio, datos: DatosUsuario) {
        for (id in cambio.progresos.keys) {
            dao.borrarPiezas(id)
            val progreso = datos.progresos[id]
            if (progreso == null) {
                dao.borrarProgreso(id)
            } else {
                dao.guardar(ProgresoFila(id, progreso.tengo, progreso.rangoAlcanzado))
                dao.insertar(progreso.piezas.map { (nombre, cantidad) -> PiezaFila(id, nombre, cantidad) })
            }
        }
        for (id in cambio.propios.keys) {
            val propio = datos.propios[id]
            if (propio == null) {
                dao.borrarPropio(id)
            } else {
                dao.guardar(PropioFila(id, propio.nombre, propio.grupo, propio.puntosPorRango, propio.rangoMax))
            }
        }
        if (cambio.puntosExtra != null) dao.guardar(AjustesFila(puntosExtra = datos.puntosExtra))
    }
}
