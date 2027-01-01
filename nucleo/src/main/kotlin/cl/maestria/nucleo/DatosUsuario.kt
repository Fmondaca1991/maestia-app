package cl.maestria.nucleo

import kotlinx.serialization.Serializable

/** Tope de los puntos extra, muy por sobre lo posible en el juego. Evita errores de tipeo absurdos. */
const val PUNTOS_EXTRA_MAX = 99_999_999L

/**
 * Todo lo que guarda la app sobre el usuario. Los progresos van por id de objeto.
 *
 * @property propios objetos agregados a mano, por id.
 */
data class DatosUsuario(
    val progresos: Map<String, Progreso> = emptyMap(),
    val puntosExtra: Long = 0,
    val propios: Map<String, Objeto> = emptyMap(),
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
 * @property propios objeto agregado a mano que había, por id; null si no estaba. Falta en los cambios de versiones antiguas.
 */
@Serializable
data class Cambio(val progresos: Map<String, Progreso?>, val puntosExtra: Long?, val propios: Map<String, Objeto?> = emptyMap())

/** Lo necesario para volver de [despues] a [antes], o null si son iguales. */
fun cambioEntre(antes: DatosUsuario, despues: DatosUsuario): Cambio? {
    if (antes == despues) return null
    return Cambio(
        progresos = anteriores(antes.progresos, despues.progresos),
        puntosExtra = antes.puntosExtra.takeIf { it != despues.puntosExtra },
        propios = anteriores(antes.propios, despues.propios),
    )
}

/** Valor previo de cada clave que cambió; null si no estaba. */
private fun <T> anteriores(antes: Map<String, T>, despues: Map<String, T>): Map<String, T?> =
    (antes.keys + despues.keys).filter { antes[it] != despues[it] }.associateWith { antes[it] }

fun DatosUsuario.revertir(cambio: Cambio) = DatosUsuario(
    progresos = progresos.reponer(cambio.progresos),
    puntosExtra = cambio.puntosExtra ?: puntosExtra,
    propios = propios.reponer(cambio.propios),
)

private fun <T> Map<String, T>.reponer(previos: Map<String, T?>): Map<String, T> {
    val resultado = toMutableMap()
    for ((id, previo) in previos) if (previo == null) resultado.remove(id) else resultado[id] = previo
    return resultado
}
