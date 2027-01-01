package cl.maestria.nucleo

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BusquedaTest {
    private fun con(nombre: String, vararg piezas: Pieza) = objeto("/$nombre", nombre = nombre).copy(piezas = piezas.toList())

    private val rhino = con("Rhino", Pieza("Plano", 1, "Mercado"), Pieza("Chasis", 1, "Fossa, Venus (asesinato)"))
    private val rhinoPrime = con("Rhino Prime", Pieza("Plano", 1, "Reliquia Axi R1"), Pieza("Chasis", 1, "Reliquia Neo S2"))
    private val aklex = con("Aklex", Pieza("Plano", 1, "Mercado"), Pieza("Cañón", 2, "Fenton's Field, Plutón"))
    private val ash = con("Ash", Pieza("Plano", 1, "Mercado"), Pieza("Chasis", 1, "Fenton's Field, Plutón"))
    private val indice = IndiceBusqueda(listOf(ash, aklex, rhinoPrime, rhino))

    private fun buscar(texto: String, datos: DatosUsuario = DatosUsuario()) = indice.buscar(texto, datos).map { it.objeto.nombre }

    @Test
    fun `encuentra por objeto, pieza y lugar sin tildes, mayusculas ni apostrofos`() {
        assertEquals(listOf("Rhino", "Rhino Prime"), buscar("RHÍNO"))
        assertEquals(listOf("Rhino Prime", "Rhino").sorted(), buscar("rhi cha").sorted())
        assertEquals(listOf("Aklex"), buscar("canon"))
        assertEquals(listOf("Aklex", "Ash"), buscar("fentons pluton"))
        assertEquals(emptyList<String>(), buscar("no existe"))
    }

    @Test
    fun `al buscar un lugar van primero las piezas que me faltan de ahi`() {
        val datos = DatosUsuario(
            mapOf(
                // Ya tengo lo que se consigue en Fenton's Field.
                aklex.id to Progreso(piezas = mapOf("Cañón" to 2)),
            ),
        )
        assertEquals(listOf("Ash", "Aklex"), buscar("Fenton's Field", datos))
        assertEquals(listOf("Chasis"), indice.buscar("plutón", datos).first().piezasDeAhi.keys.map { it.nombre })

        // Lo que ya empecé a juntar va antes, y lo que ya tengo o mastericé va al final.
        val empezado = DatosUsuario(mapOf(ash.id to Progreso(piezas = mapOf("Plano" to 1))))
        assertEquals(listOf("Ash", "Aklex"), buscar("pluton", empezado))
        val masterizado = DatosUsuario(mapOf(aklex.id to Progreso(rangoAlcanzado = 30)))
        assertEquals(listOf("Ash", "Aklex"), buscar("pluton", masterizado))
    }

    @Test
    fun `busca en todos los lugares de la pieza y muestra el que coincide`() {
        val lugares = listOf(
            Lugar("Cetus", TipoLugar.CONTRATO, listOf("Contrato nv. 50-70")),
            Lugar("Venus", TipoLugar.MISION, listOf("Fossa, Venus (asesinato)")),
        )
        val indice = IndiceBusqueda(listOf(con("Gara", Pieza("Chasis", 1, "Contrato nv. 50-70", lugares))))
        fun textos(texto: String) = indice.buscar(texto, DatosUsuario()).flatMap { it.piezasDeAhi.values }
        assertEquals(listOf("Fossa, Venus (asesinato)"), textos("venus"))
        assertEquals(listOf("Contrato nv. 50-70"), textos("cetus contrato"))
        assertEquals(emptyList<String>(), textos("cetus asesinato"))
    }

    @Test
    fun `con la busqueda vacia muestra lo mas cerca de completarse`() {
        val datos = DatosUsuario(
            mapOf(
                aklex.id to Progreso(piezas = mapOf("Cañón" to 1)), // 1 de 3
                rhino.id to Progreso(piezas = mapOf("Chasis" to 1)), // 1 de 2
                ash.id to Progreso(tengo = true, piezas = mapOf("Plano" to 1)), // ya lo tengo
            ),
        )
        assertEquals(listOf("Rhino", "Aklex"), buscar("  ", datos))
        assertEquals(emptyList<String>(), buscar(""))
    }

    @Test
    fun `cuenta unidades de piezas`() {
        val avance = aklex.avancePiezas(Progreso(piezas = mapOf("Cañón" to 1, "Plano" to 9)))
        assertEquals(AvancePiezas(tengo = 2, total = 3), avance)
        assertFalse(avance.completo)
        assertTrue(aklex.avancePiezas(Progreso(piezas = mapOf("Cañón" to 2, "Plano" to 1))).completo)
    }

    @Test
    fun `responde rapido con el catalogo real y 645 objetos con progreso`() {
        val objetos = leerCatalogo(File(System.getProperty("catalogo")).readText()).objetos
        val datos = DatosUsuario(objetos.take(645).associate { it.id to Progreso(true, if (it.id.length % 14 == 0) 3 else it.rangoMax) })
        val real = IndiceBusqueda(objetos)
        assertEquals("Chroma", real.buscar("chroma", datos).first().objeto.nombre)
        assertTrue(real.buscar("neurópticas de volt", datos).any { it.objeto.nombre == "Chroma" })
        assertTrue(real.buscar("simaris", datos).isNotEmpty())

        repeat(50) { real.buscar("plano", datos) }
        val inicio = System.nanoTime()
        repeat(20) { real.buscar("a", datos) }
        val promedio = (System.nanoTime() - inicio) / 20 / 1_000_000
        assertTrue("tarda $promedio ms", promedio < 50)
    }
}
