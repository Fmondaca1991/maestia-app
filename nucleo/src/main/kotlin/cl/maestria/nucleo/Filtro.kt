package cl.maestria.nucleo

/** Filtros propios de la pantalla Faltan, además de [FiltroLista]. Un valor null no filtra. */
data class Filtro(
    val texto: String = "",
    val prime: Boolean? = null,
    val maestriaMaxima: Int? = null,
    val incluirNoObtenibles: Boolean = false,
) {
    private val buscado = normalizar(texto)

    fun acepta(objeto: Objeto): Boolean =
        (incluirNoObtenibles || objeto.obtenible) &&
            (prime == null || objeto.prime == prime) &&
            (maestriaMaxima == null || objeto.maestriaRequerida <= maestriaMaxima) &&
            coincide(objeto)

    /** Solo compara el texto buscado, sin los demás filtros. */
    fun coincide(objeto: Objeto): Boolean = buscado in normalizar(objeto.nombre)
}
