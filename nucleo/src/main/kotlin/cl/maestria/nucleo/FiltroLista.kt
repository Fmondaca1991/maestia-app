package cl.maestria.nucleo

/** Tipos de equipamiento para filtrar. Juntan los grupos del catálogo que se usan igual. */
enum class TipoEquipo(private vararg val grupos: String) {
    WARFRAMES("Warframes", "Warframes Prime"),
    PRIMARIAS("Primarias"),
    SECUNDARIAS("Secundarias"),
    CUERPO_A_CUERPO("Melé"),
    COMPANEROS("Compañeros"),
    ARCHWING("Archwing y Necramechs"),
    MODULARES("Modulares"),

    /** Un grupo que agregue un catálogo futuro. */
    OTROS,
    ;

    companion object {
        private val porGrupo = entries.flatMap { tipo -> tipo.grupos.map { it to tipo } }.toMap()

        fun de(objeto: Objeto): TipoEquipo = porGrupo[objeto.grupo] ?: OTROS
    }
}

/** Filtro por tipo y por ubicación. Cada uno acepta varios valores; vacío no filtra. */
data class FiltroLista(val tipos: Set<TipoEquipo> = emptySet(), val zonas: Set<String> = emptySet()) {
    val activo: Boolean get() = tipos.isNotEmpty() || zonas.isNotEmpty()

    /**
     * Filtra y cuenta. Lo que se cuenta en cada opción considera el otro filtro, así que es lo que se verá al elegirla.
     *
     * @param zonasDe zonas de un elemento que importan en esa lista.
     */
    fun <T> aplicar(lista: List<T>, objetoDe: (T) -> Objeto, zonasDe: (T) -> Set<String>): ListaFiltrada<T> {
        val porTipo = mutableMapOf<TipoEquipo, Int>()
        val porZona = mutableMapOf<String, Int>()
        val visibles = mutableListOf<T>()
        for (item in lista) {
            val tipo = TipoEquipo.de(objetoDe(item))
            val suyas = zonasDe(item)
            val pasaTipo = tipos.isEmpty() || tipo in tipos
            val pasaZona = zonas.isEmpty() || suyas.any { it in zonas }
            if (pasaZona) porTipo.merge(tipo, 1, Int::plus)
            if (pasaTipo) suyas.forEach { porZona.merge(it, 1, Int::plus) }
            if (pasaTipo && pasaZona) visibles += item
        }
        return ListaFiltrada(visibles, porTipo, porZona)
    }
}

data class ListaFiltrada<T>(val visibles: List<T>, val porTipo: Map<TipoEquipo, Int>, val porZona: Map<String, Int>)
