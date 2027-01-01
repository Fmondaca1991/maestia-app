package cl.maestria.nucleo

/** @property piezasDeAhi piezas que se consiguen en el lugar buscado, con su detalle; vacía si no se encontró por lugar. */
data class Hallazgo(val objeto: Objeto, val piezasDeAhi: Map<Pieza, String>)

/** Busca por nombre de objeto, pieza o lugar. Prepara los textos una sola vez, para responder mientras se escribe. */
class IndiceBusqueda(objetos: List<Objeto>) {
    private class PiezaIndexada(val pieza: Pieza, val nombre: String, val lugares: List<Lugar>) {
        /** Cada lugar se compara por separado: así "venus asesinato" no junta palabras de dos lugares distintos. */
        fun lugarCon(palabras: List<String>) = lugares.find { lugar -> palabras.all { it in lugar.clave } }
    }

    /** @property texto lo que se muestra. */
    private class Lugar(val clave: String, val texto: String)

    private fun lugaresDe(pieza: Pieza) = listOf(Lugar(clave(pieza.donde), pieza.donde)) +
        pieza.lugares.flatMap { lugar ->
            lugar.detalles.ifEmpty { listOf(lugar.zona) }.map { Lugar(clave("${lugar.zona} $it"), it) }
        }

    private inner class Entrada(val objeto: Objeto) {
        val nombre = clave(objeto.nombre)
        val palabras = nombre.split(' ')
        val piezas = objeto.piezas.map { PiezaIndexada(it, "$nombre ${clave(it.nombre)}", lugaresDe(it)) }
    }

    /** Menor va primero. */
    private enum class Relevancia { NOMBRE_COMPLETO, INICIO_NOMBRE, FALTA_DE_AHI, PALABRA_DEL_NOMBRE, PARTE_DEL_NOMBRE, FALTA_PIEZA, RESTO }

    private val entradas = objetos.map(::Entrada)

    /** Con el texto vacío devuelve los objetos en piezas, primero los más cerca de completarse. */
    fun buscar(texto: String, datos: DatosUsuario): List<Hallazgo> {
        val buscado = clave(texto)
        if (buscado.isEmpty()) {
            return entradas.map { it.objeto }
                .filter { it.estado(datos.progreso(it.id)) == Estado.EN_PIEZAS }
                .sortedWith(cercaDeCompletarse(datos))
                .map { Hallazgo(it, emptyMap()) }
        }
        val palabras = buscado.split(' ')
        return entradas
            .mapNotNull { entrada -> evaluar(entrada, buscado, palabras, datos.progreso(entrada.objeto.id)) }
            .sortedWith(
                compareBy<Pair<Relevancia, Hallazgo>> { it.first }
                    .thenComparing({ it.second.objeto }, primeroEmpezados(datos)),
            )
            .map { it.second }
    }

    private fun evaluar(entrada: Entrada, buscado: String, palabras: List<String>, progreso: Progreso): Pair<Relevancia, Hallazgo>? {
        val objeto = entrada.objeto
        val deAhi = entrada.piezas.mapNotNull { pieza -> pieza.lugarCon(palabras)?.let { pieza.pieza to it.texto } }.toMap()
        val porNombreDePieza = entrada.piezas.filter { pieza -> palabras.all { it in pieza.nombre } }.map { it.pieza }
        val relevancia = when {
            entrada.nombre == buscado -> Relevancia.NOMBRE_COMPLETO
            entrada.nombre.startsWith(buscado) -> Relevancia.INICIO_NOMBRE
            deAhi.keys.any { objeto.meFalta(it, progreso) } -> Relevancia.FALTA_DE_AHI
            palabras.all { p -> entrada.palabras.any { it.startsWith(p) } } -> Relevancia.PALABRA_DEL_NOMBRE
            palabras.all { it in entrada.nombre } -> Relevancia.PARTE_DEL_NOMBRE
            porNombreDePieza.any { objeto.meFalta(it, progreso) } -> Relevancia.FALTA_PIEZA
            deAhi.isNotEmpty() || porNombreDePieza.isNotEmpty() -> Relevancia.RESTO
            else -> return null
        }
        return relevancia to Hallazgo(objeto, deAhi)
    }

    /** Primero lo que ya empecé a juntar. */
    private fun primeroEmpezados(datos: DatosUsuario): Comparator<Objeto> =
        compareByDescending<Objeto> { it.estado(datos.progreso(it.id)) == Estado.EN_PIEZAS }.then(
            compareBy { it.nombre },
        )

    private fun cercaDeCompletarse(datos: DatosUsuario): Comparator<Objeto> =
        compareBy<Objeto> { it.avancePiezas(datos.progreso(it.id)).faltan }
            .thenByDescending { it.avancePiezas(datos.progreso(it.id)).tengo }
            .thenBy { it.nombre }
}

/** Los apóstrofos tampoco cuentan: "fentons" encuentra "Fenton's Field". */
private fun clave(texto: String) = normalizar(texto.replace("'", "").replace("’", ""))
