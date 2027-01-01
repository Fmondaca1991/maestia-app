package cl.maestria.app.datos

import android.content.Context
import androidx.core.content.edit
import cl.maestria.nucleo.FiltroLista
import cl.maestria.nucleo.TipoEquipo

/** Listas que se filtran por tipo y ubicación. Cada una recuerda su propia selección. */
enum class ListaFiltrable { LISTOS, PIEZAS, FALTAN, BUSCADOR }

/** Guarda los filtros elegidos. Son una preferencia de pantalla: no van en el respaldo ni en el historial de deshacer. */
class FiltrosGuardados(contexto: Context) {
    private val preferencias = contexto.getSharedPreferences("filtros", Context.MODE_PRIVATE)

    fun leer(): Map<ListaFiltrable, FiltroLista> = ListaFiltrable.entries.associateWith { lista ->
        FiltroLista(
            tipos = conjunto("$lista.tipos").mapNotNullTo(mutableSetOf()) { nombre -> TipoEquipo.entries.find { it.name == nombre } },
            zonas = conjunto("$lista.zonas"),
        )
    }

    fun guardar(lista: ListaFiltrable, filtro: FiltroLista) = preferencias.edit {
        putStringSet("$lista.tipos", filtro.tipos.mapTo(mutableSetOf()) { it.name })
        putStringSet("$lista.zonas", filtro.zonas)
    }

    private fun conjunto(clave: String): Set<String> = preferencias.getStringSet(clave, null).orEmpty().toSet()
}
