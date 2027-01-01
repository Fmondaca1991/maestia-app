package cl.maestria.nucleo

/** Nombre de la recomendación que junta las reliquias de todas las eras. */
const val ZONA_RELIQUIAS = "Reliquias"

/** La tienda del juego. Viene como vendedor, igual que Cetus o Baro, pero ahí no se juega: se compra. */
const val ZONA_MERCADO = "Mercado"

/** Partes de "Dónde farmear", en el orden en que se muestran. */
enum class SeccionZona {
    /** Las que se recomiendan. */
    JUGAR,

    /** Mercado y dojo del clan. */
    COMPRAR,

    /** Bóveda y eventos: no se puede ir a buscar cuando uno quiera. */
    NO_DISPONIBLE,
    ;

    companion object {
        fun de(lugar: Lugar): SeccionZona = when {
            lugar.tipo == TipoLugar.BOVEDA || lugar.tipo == TipoLugar.EVENTO -> NO_DISPONIBLE
            lugar.tipo == TipoLugar.DOJO || lugar.zona == ZONA_MERCADO -> COMPRAR
            else -> JUGAR
        }
    }
}

/** @property cantidad unidades que me faltan. */
data class PiezaPorFarmear(val pieza: Pieza, val cantidad: Int, val detalles: List<String>)

/** @property seCompleta si con una sola pieza más tengo todo el objeto. */
data class ObjetoPorFarmear(val objeto: Objeto, val piezas: List<PiezaPorFarmear>, val seCompleta: Boolean)

/**
 * Objetos pendientes que puedo avanzar en un mismo lugar.
 *
 * @property partes las eras, si son las reliquias; vacía en las demás zonas. Un objeto puede estar en varias.
 */
data class ZonaDeFarmeo(
    val nombre: String,
    val seccion: SeccionZona,
    val objetos: List<ObjetoPorFarmear>,
    val partes: List<ZonaDeFarmeo> = emptyList(),
)

/** Zonas donde falta algo, por sección y dentro de cada una primero las que avanzan más objetos distintos. */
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
        .groupBy { (if (it.lugar.tipo == TipoLugar.RELIQUIA) ZONA_RELIQUIAS else it.lugar.zona) to SeccionZona.de(it.lugar) }
        .map { (clave, suyas) ->
            val (nombre, seccion) = clave
            val partes = suyas.filter { it.lugar.tipo == TipoLugar.RELIQUIA }.groupBy { it.lugar.zona }
                .map { (era, deLaEra) -> ZonaDeFarmeo(era, seccion, porFarmear(deLaEra)) }
            ZonaDeFarmeo(nombre, seccion, porFarmear(suyas), partes.sortedWith(mejorPrimero))
        }
        .sortedWith(compareBy<ZonaDeFarmeo> { it.seccion }.then(mejorPrimero))
}

private val mejorPrimero = compareByDescending<ZonaDeFarmeo> { it.objetos.size }
    .thenByDescending { zona -> zona.objetos.count { it.seCompleta } }
    .thenBy { it.nombre }

/**
 * La zona que conviene avisar después de conseguir [pieza]: [preferida] si se marcó desde ahí y, si no,
 * donde más queda por hacer, antes para jugar que para comprar. Es null si ya no queda nada.
 */
fun zonaConMas(zonas: List<ZonaDeFarmeo>, pieza: Pieza, preferida: String? = null): ZonaDeFarmeo? {
    if (preferida != null) return zonas.find { it.nombre == preferida }
    val nombres = pieza.lugares.map { if (it.tipo == TipoLugar.RELIQUIA) ZONA_RELIQUIAS else it.zona }
    // Vienen ordenadas, así que la primera es la que tiene más.
    return zonas.firstOrNull { it.seccion != SeccionZona.NO_DISPONIBLE && it.nombre in nombres }
}
