package cl.maestria.nucleo

import kotlinx.serialization.Serializable

/**
 * Lo que el usuario lleva de un objeto. [tengo] y [rangoAlcanzado] son independientes:
 * vender un objeto cambia el primero y nunca el segundo.
 *
 * @property piezas cantidad que tengo de cada pieza, por nombre de pieza.
 */
@Serializable
data class Progreso(
    val tengo: Boolean = false,
    val rangoAlcanzado: Int = 0,
    val piezas: Map<String, Int> = emptyMap(),
)

enum class Estado { FALTA, EN_PIEZAS, LISTO_PARA_SUBIR, MASTERIZADO }

val Objeto.puntosMaximos: Long
    get() = puntosPorRango.toLong() * rangoMax

fun Objeto.puntosGanados(progreso: Progreso): Long =
    puntosPorRango.toLong() * progreso.rangoAlcanzado.coerceIn(0, rangoMax)

fun Objeto.puntosPendientes(progreso: Progreso): Long = puntosMaximos - puntosGanados(progreso)

/** Cuántas unidades tengo de [pieza], sin contar las que sobran. */
fun cantidadDe(pieza: Pieza, progreso: Progreso): Int =
    (progreso.piezas[pieza.nombre] ?: 0).coerceIn(0, pieza.cantidad)

fun Objeto.estado(progreso: Progreso): Estado = when {
    progreso.rangoAlcanzado >= rangoMax -> Estado.MASTERIZADO
    progreso.tengo -> Estado.LISTO_PARA_SUBIR
    piezas.any { cantidadDe(it, progreso) > 0 } -> Estado.EN_PIEZAS
    else -> Estado.FALTA
}

/** Unidades de piezas: un arma que pide dos cañones cuenta dos. */
data class AvancePiezas(val tengo: Int, val total: Int) {
    val faltan: Int get() = total - tengo
    val completo: Boolean get() = faltan == 0
}

fun Objeto.avancePiezas(progreso: Progreso) =
    AvancePiezas(tengo = piezas.sumOf { cantidadDe(it, progreso) }, total = piezas.sumOf { it.cantidad })

/** Si todavía necesito conseguir [pieza]. Las piezas de un objeto que ya tengo o mastericé no me faltan. */
fun Objeto.meFalta(pieza: Pieza, progreso: Progreso): Boolean =
    estado(progreso) in setOf(Estado.FALTA, Estado.EN_PIEZAS) && cantidadDe(pieza, progreso) < pieza.cantidad
