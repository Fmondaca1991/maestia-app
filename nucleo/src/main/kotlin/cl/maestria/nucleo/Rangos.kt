package cl.maestria.nucleo

private const val ULTIMO_RANGO_NORMAL = 30
private const val PUNTOS_RANGO_30 = 2_250_000L
private const val PUNTOS_POR_LEGENDARIO = 147_500L

/** Puntos totales necesarios para alcanzar [rango]. */
fun puntosParaRango(rango: Int): Long {
    require(rango >= 0) { "El rango no puede ser negativo: $rango" }
    return if (rango <= ULTIMO_RANGO_NORMAL) {
        2_500L * rango * rango
    } else {
        PUNTOS_RANGO_30 + PUNTOS_POR_LEGENDARIO * (rango - ULTIMO_RANGO_NORMAL)
    }
}

/** Rango que corresponde a [puntos]. Es la única forma de obtener un rango: nunca se escribe a mano. */
fun rangoParaPuntos(puntos: Long): Int {
    require(puntos >= 0) { "Los puntos no pueden ser negativos: $puntos" }
    return if (puntos >= PUNTOS_RANGO_30) {
        ULTIMO_RANGO_NORMAL + ((puntos - PUNTOS_RANGO_30) / PUNTOS_POR_LEGENDARIO).toInt()
    } else {
        (0..ULTIMO_RANGO_NORMAL).last { puntosParaRango(it) <= puntos }
    }
}

/** "0" a "30" y, desde ahí, "L1", "L2", etc. */
fun etiquetaRango(rango: Int): String =
    if (rango <= ULTIMO_RANGO_NORMAL) "$rango" else "L${rango - ULTIMO_RANGO_NORMAL}"
