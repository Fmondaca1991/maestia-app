package cl.maestria.nucleo

/** Puntos de un arma común de rango 30, la unidad para decir cuánto falta fuera del inventario. */
const val PUNTOS_ARMA = 3_000L

/** Un objeto que el usuario tiene y todavía no llega a su rango máximo. */
data class PorSubir(val objeto: Objeto, val puntosPendientes: Long)

/**
 * @property objetosNecesarios cuántos de [Resumen.porSubir], en su orden, hay que subir al máximo.
 * @property armasAdicionales armas de [PUNTOS_ARMA] puntos que faltan además, si el inventario no alcanza.
 */
data class FaltanteSiguiente(val objetosNecesarios: Int, val armasAdicionales: Int)

/**
 * @property porSubir ordenados por puntos pendientes, de mayor a menor.
 * @property porcentaje de 0 a 99, redondeado hacia abajo: nunca dice 100 antes de subir de rango.
 * @property porcentajeProyectado lo mismo desde [rangoProyectado], si se sube todo [porSubir].
 * @property avance fracción ganada entre el rango actual y el siguiente, de 0 a 1.
 * @property avanceProyectado la misma fracción si se sube todo [porSubir]; llega como máximo a 1.
 */
data class Resumen(
    val puntos: Long,
    val rango: Int,
    val puntosParaSiguiente: Long,
    val porcentaje: Int,
    val porcentajeProyectado: Int,
    val avance: Float,
    val avanceProyectado: Float,
    val puntosProyectados: Long,
    val rangoProyectado: Int,
    val porSubir: List<PorSubir>,
    val faltante: FaltanteSiguiente,
)

/** Calcula todo a partir del progreso guardado por id. Sin progreso ni puntos extra, el rango es 0. */
fun calcularResumen(objetos: List<Objeto>, progresos: Map<String, Progreso>, puntosExtra: Long): Resumen {
    require(puntosExtra >= 0) { "Los puntos extra no pueden ser negativos: $puntosExtra" }

    var puntos = puntosExtra
    val porSubir = mutableListOf<PorSubir>()
    for (objeto in objetos) {
        val progreso = progresos[objeto.id] ?: continue
        puntos += objeto.puntosGanados(progreso)
        if (objeto.estado(progreso) == Estado.LISTO_PARA_SUBIR) {
            porSubir += PorSubir(objeto, objeto.puntosPendientes(progreso))
        }
    }
    // El nombre solo desempata, para que la lista no cambie de orden entre un cálculo y otro.
    porSubir.sortWith(compareByDescending<PorSubir> { it.puntosPendientes }.thenBy { it.objeto.nombre })

    val rango = rangoParaPuntos(puntos)
    val base = puntosParaRango(rango)
    val siguiente = puntosParaRango(rango + 1)
    val proyectados = puntos + porSubir.sumOf { it.puntosPendientes }
    fun fraccion(p: Long) = ((p - base).toFloat() / (siguiente - base)).coerceIn(0f, 1f)

    return Resumen(
        puntos = puntos,
        rango = rango,
        puntosParaSiguiente = siguiente - puntos,
        porcentaje = porcentajeHaciaSiguiente(puntos),
        porcentajeProyectado = porcentajeHaciaSiguiente(proyectados),
        avance = fraccion(puntos),
        avanceProyectado = fraccion(proyectados),
        puntosProyectados = proyectados,
        rangoProyectado = rangoParaPuntos(proyectados),
        porSubir = porSubir,
        faltante = calcularFaltante(porSubir, siguiente - puntos),
    )
}

private fun calcularFaltante(porSubir: List<PorSubir>, puntosFaltantes: Long): FaltanteSiguiente {
    var restan = puntosFaltantes
    var usados = 0
    while (restan > 0 && usados < porSubir.size) restan -= porSubir[usados++].puntosPendientes
    val armas = if (restan > 0) (restan + PUNTOS_ARMA - 1) / PUNTOS_ARMA else 0
    return FaltanteSiguiente(usados, armas.toInt())
}
