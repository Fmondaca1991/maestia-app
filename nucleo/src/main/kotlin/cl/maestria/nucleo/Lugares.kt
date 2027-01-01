package cl.maestria.nucleo

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class TipoLugar {
    @SerialName("mision") MISION,
    @SerialName("contrato") CONTRATO,
    @SerialName("vendedor") VENDEDOR,
    @SerialName("reliquia") RELIQUIA,
    @SerialName("boveda") BOVEDA,
    @SerialName("enemigo") ENEMIGO,
    @SerialName("dojo") DOJO,
    @SerialName("evento") EVENTO,

    /** También los tipos que agregue un catálogo futuro. */
    @SerialName("otro") OTRO,
    ;

    /** Lo de bóveda y eventos no se puede ir a buscar cuando uno quiera. */
    val recomendable: Boolean get() = this != BOVEDA && this != EVENTO
}

/** Zona donde se consigue una pieza. [detalles] trae hasta tres misiones, contratos o reliquias, del más probable al menos. */
@Serializable
data class Lugar(
    val zona: String,
    val tipo: TipoLugar = TipoLugar.OTRO,
    val detalles: List<String> = emptyList(),
)

/** Piezas que todavía necesito conseguir de un objeto. */
fun Objeto.piezasPendientes(progreso: Progreso): List<Pieza> = piezas.filter { meFalta(it, progreso) }

/** Zonas donde hay alguna pieza del objeto, me falte o no. */
fun Objeto.zonas(): Set<String> = piezas.zonas()

/** Zonas donde hay alguna pieza que me falta. */
fun Objeto.zonasPendientes(progreso: Progreso): Set<String> = piezasPendientes(progreso).zonas()

private fun List<Pieza>.zonas() = flatMapTo(mutableSetOf()) { pieza -> pieza.lugares.map { it.zona } }
