package cl.maestria.nucleo

/**
 * Lo que el usuario lleva de un objeto. [tengo] y [rangoAlcanzado] son independientes:
 * vender un objeto cambia el primero y nunca el segundo.
 */
data class Progreso(
    val tengo: Boolean = false,
    val rangoAlcanzado: Int = 0,
    val tienePiezas: Boolean = false,
)

enum class Estado { FALTA, EN_PIEZAS, LISTO_PARA_SUBIR, MASTERIZADO }

val Objeto.puntosMaximos: Long
    get() = puntosPorRango.toLong() * rangoMax

fun Objeto.puntosGanados(progreso: Progreso): Long =
    puntosPorRango.toLong() * progreso.rangoAlcanzado.coerceIn(0, rangoMax)

fun Objeto.puntosPendientes(progreso: Progreso): Long = puntosMaximos - puntosGanados(progreso)

fun Objeto.estado(progreso: Progreso): Estado = when {
    progreso.rangoAlcanzado >= rangoMax -> Estado.MASTERIZADO
    progreso.tengo -> Estado.LISTO_PARA_SUBIR
    progreso.tienePiezas -> Estado.EN_PIEZAS
    else -> Estado.FALTA
}
