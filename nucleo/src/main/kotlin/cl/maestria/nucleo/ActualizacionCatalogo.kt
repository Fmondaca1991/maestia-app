package cl.maestria.nucleo

/** Un catálogo nuevo debe conservar al menos esta parte de las piezas con ubicación: bajo eso, perdió "lugares". */
private const val MINIMO_CON_LUGARES = 90

/**
 * Lee un catálogo descargado y decide si puede reemplazar a [actual].
 *
 * @return el catálogo nuevo, o null si es la misma versión que ya se usa.
 * @throws CatalogoInvalido si está dañado, es más antiguo o perdió objetos o ubicaciones.
 */
fun revisarActualizacion(texto: String, actual: Catalogo): Catalogo? {
    val nuevo = leerCatalogo(texto)
    if (nuevo.version == actual.version) return null
    if (nuevo.version < actual.version) {
        throw CatalogoInvalido("es la versión ${nuevo.version}, más antigua que la ${actual.version} que ya tienes")
    }
    // Un objeto que desaparece se llevaría sus puntos de maestría, así que eso nunca es una actualización válida.
    val perdidos = actual.objetos.size - nuevo.objetos.mapTo(HashSet()) { it.id }.let { ids -> actual.objetos.count { it.id in ids } }
    if (perdidos > 0) throw CatalogoInvalido("le faltan $perdidos objetos que ya tenías")
    if (nuevo.piezasConLugar() * 100L < actual.piezasConLugar() * MINIMO_CON_LUGARES.toLong()) {
        throw CatalogoInvalido("perdió los lugares donde se consiguen las piezas")
    }
    return nuevo
}

private fun Catalogo.piezasConLugar(): Int = objetos.sumOf { objeto -> objeto.piezas.count { it.lugares.isNotEmpty() } }
