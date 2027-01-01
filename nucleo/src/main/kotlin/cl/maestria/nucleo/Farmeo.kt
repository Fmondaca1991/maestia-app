package cl.maestria.nucleo

/** Nombre de la recomendación que junta las reliquias de todas las eras. */
const val ZONA_RELIQUIAS = "Reliquias"

/** @property cantidad unidades que me faltan. */
data class PiezaPorFarmear(val pieza: Pieza, val cantidad: Int, val detalles: List<String>)

/** @property seCompleta si con una sola pieza más tengo todo el objeto. */
data class ObjetoPorFarmear(val objeto: Objeto, val piezas: List<PiezaPorFarmear>, val seCompleta: Boolean)

/**
 * Objetos pendientes que puedo avanzar en un mismo lugar.
 *
 * @property recomendable false para bóveda y eventos, que van aparte.
 * @property partes las eras, si son las reliquias; vacía en las demás zonas. Un objeto puede estar en varias.
 */
data class ZonaDeFarmeo(
    val nombre: String,
    val recomendable: Boolean,
    val objetos: List<ObjetoPorFarmear>,
    val partes: List<ZonaDeFarmeo> = emptyList(),
)

/** Zonas donde falta algo, primero las recomendables y dentro de ellas las que avanzan más objetos distintos. */
fun calcularZonas(objetos: List<Objeto>, datos: DatosUsuario): List<ZonaDeFarmeo> {
    class Hallada(val objeto: Objeto, val pieza: PiezaPorFarmear, val lugar: Lugar)

    val halladas = objetos.filter { it.obtenible }.flatMap { objeto ->
        val progreso = datos.progreso(objeto.id)
        objeto.piezasPendientes(progreso).flatMap { pieza ->
            val cantidad = pieza.cantidad - cantidadDe(pieza, progreso)
            pieza.lugares.map { Hallada(objeto, PiezaPorFarmear(pieza, cantidad, it.detalles), it) }
        }
    }

    fun porFarmear(lista: List<Hallada>) = lista.groupBy { it.objeto }.map { (objeto, suyas) ->
        // Al juntar las reliquias, una misma pieza aparece una vez por era.
        val piezas = suyas.map { it.pieza }.groupBy { it.pieza }.map { (_, iguales) ->
            iguales.first().copy(detalles = iguales.flatMap { it.detalles }.distinct())
        }
        ObjetoPorFarmear(objeto, piezas, objeto.avancePiezas(datos.progreso(objeto.id)).faltan == 1)
    }.sortedWith(compareByDescending<ObjetoPorFarmear> { it.seCompleta }.thenBy { it.objeto.nombre })

    return halladas
        .groupBy { (if (it.lugar.tipo == TipoLugar.RELIQUIA) ZONA_RELIQUIAS else it.lugar.zona) to it.lugar.tipo.recomendable }
        .map { (clave, suyas) ->
            val (nombre, recomendable) = clave
            val partes = suyas.filter { it.lugar.tipo == TipoLugar.RELIQUIA }.groupBy { it.lugar.zona }
                .map { (era, deLaEra) -> ZonaDeFarmeo(era, recomendable, porFarmear(deLaEra)) }
            ZonaDeFarmeo(nombre, recomendable, porFarmear(suyas), partes.sortedWith(mejorPrimero))
        }
        .sortedWith(compareByDescending<ZonaDeFarmeo> { it.recomendable }.then(mejorPrimero))
}

private val mejorPrimero = compareByDescending<ZonaDeFarmeo> { it.objetos.size }
    .thenByDescending { zona -> zona.objetos.count { it.seCompleta } }
    .thenBy { it.nombre }

/**
 * La zona que conviene avisar después de conseguir [pieza]: [preferida] si se marcó desde ahí y, si no,
 * la recomendable donde más queda por hacer. Es null si ya no queda nada.
 */
fun zonaConMas(zonas: List<ZonaDeFarmeo>, pieza: Pieza, preferida: String? = null): ZonaDeFarmeo? {
    if (preferida != null) return zonas.find { it.nombre == preferida }
    val nombres = pieza.lugares.map { if (it.tipo == TipoLugar.RELIQUIA) ZONA_RELIQUIAS else it.zona }
    // Vienen ordenadas, así que la primera es la que tiene más.
    return zonas.firstOrNull { it.recomendable && it.nombre in nombres }
}
