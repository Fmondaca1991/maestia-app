package cl.maestria.nucleo

import kotlinx.serialization.Serializable

/** Tope de los puntos extra, muy por sobre lo posible en el juego. Evita errores de tipeo absurdos. */
const val PUNTOS_EXTRA_MAX = 99_999_999L

/** Todo lo que guarda la app sobre el usuario. Los progresos van por id de objeto. */
data class DatosUsuario(
    val progresos: Map<String, Progreso> = emptyMap(),
    val puntosExtra: Long = 0,
) {
    fun progreso(id: String): Progreso = progresos[id] ?: Progreso()

    /** Cambia el progreso de un objeto. Uno vacío no se guarda. */
    fun con(id: String, progreso: Progreso): DatosUsuario {
        val limpio = progreso.copy(piezas = progreso.piezas.filterValues { it > 0 })
        return copy(progresos = if (limpio == Progreso()) progresos - id else progresos + (id to limpio))
    }

    /** Lleva [objeto] a su rango máximo, sin cambiar si lo tengo. */
    fun masterizar(objeto: Objeto): DatosUsuario {
        val actual = progreso(objeto.id)
        return con(objeto.id, actual.copy(rangoAlcanzado = maxOf(actual.rangoAlcanzado, objeto.rangoMax)))
    }
}

/**
 * Valores anteriores de lo que tocó una acción: basta para deshacerla.
 *
 * @property progresos progreso previo por id; null si el objeto no tenía.
 * @property puntosExtra valor previo, o null si la acción no los cambió.
 */
@Serializable
data class Cambio(val progresos: Map<String, Progreso?>, val puntosExtra: Long?)

/** Lo necesario para volver de [despues] a [antes], o null si son iguales. */
fun cambioEntre(antes: DatosUsuario, despues: DatosUsuario): Cambio? {
    if (antes == despues) return null
    val ids = (antes.progresos.keys + despues.progresos.keys).filter { antes.progresos[it] != despues.progresos[it] }
    return Cambio(
        progresos = ids.associateWith { antes.progresos[it] },
        puntosExtra = antes.puntosExtra.takeIf { it != despues.puntosExtra },
    )
}

fun DatosUsuario.revertir(cambio: Cambio): DatosUsuario {
    val anteriores = progresos.toMutableMap()
    for ((id, previo) in cambio.progresos) {
        if (previo == null) anteriores.remove(id) else anteriores[id] = previo
    }
    return DatosUsuario(anteriores, cambio.puntosExtra ?: puntosExtra)
}
