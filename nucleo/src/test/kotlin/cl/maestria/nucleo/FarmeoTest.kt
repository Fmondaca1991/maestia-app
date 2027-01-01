package cl.maestria.nucleo

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FarmeoTest {
    private fun pieza(nombre: String, vararg lugares: Lugar, cantidad: Int = 1) = Pieza(nombre, cantidad, "", lugares.toList())
    private fun con(nombre: String, vararg piezas: Pieza, grupo: String = "Primarias") =
        objeto(nombre, nombre = nombre).copy(grupo = grupo, piezas = piezas.toList())

    private val cetus = Lugar("Cetus", TipoLugar.CONTRATO, listOf("Nv. 5"))
    private val venus = Lugar("Venus", TipoLugar.MISION, listOf("Fossa"))
    private val boveda = Lugar("En bóveda", TipoLugar.BOVEDA, listOf("Axi A1"))
    private val evento = Lugar("Evento", TipoLugar.EVENTO, listOf("Orphix"))
    private val axi = Lugar("Reliquias Axi", TipoLugar.RELIQUIA, listOf("Axi P1"))
    private val lith = Lugar("Reliquias Lith", TipoLugar.RELIQUIA, listOf("Lith V1"))

    private val a = con("A", pieza("Plano", cetus), pieza("Chasis", cetus, venus))
    private val b = con("B", pieza("Plano", venus), pieza("Cañón", cetus, cantidad = 2))
    private val c = con("C", pieza("Plano", boveda), pieza("Chasis", evento))
    private val d = con("D", pieza("Plano", axi, lith), pieza("Chasis", lith), grupo = "Melé")
    private val todos = listOf(a, b, c, d)

    private fun zonas(vararg progresos: Pair<Objeto, Progreso>) =
        calcularZonas(todos, DatosUsuario(progresos.associate { (o, p) -> o.id to p }))

    private fun List<ZonaDeFarmeo>.cuentas() = associate { it.nombre to it.objetos.size }

    @Test
    fun `cuenta objetos distintos, no piezas, y deja boveda y eventos al final`() {
        val zonas = zonas()
        assertEquals(listOf("Cetus", "Venus", "Reliquias", "En bóveda", "Evento"), zonas.map { it.nombre })
        assertEquals(mapOf("Cetus" to 2, "Venus" to 2, "Reliquias" to 1, "En bóveda" to 1, "Evento" to 1), zonas.cuentas())
        val jugar = SeccionZona.JUGAR
        val no = SeccionZona.NO_DISPONIBLE
        assertEquals(listOf(jugar, jugar, jugar, no, no), zonas.map { it.seccion })
    }

    @Test
    fun `mercado y dojo van entre las zonas para jugar y las no disponibles`() {
        val mercado = Lugar("Mercado", TipoLugar.VENDEDOR)
        val dojo = Lugar("Dojo del clan", TipoLugar.DOJO)
        val objetos = listOf(
            con("E", pieza("Plano", mercado), pieza("Chasis", dojo)),
            con("F", pieza("Plano", mercado), pieza("Chasis", boveda)),
            con("G", pieza("Plano", mercado, Lugar("Cetus", TipoLugar.VENDEDOR))),
        )
        val zonas = calcularZonas(objetos, DatosUsuario())
        assertEquals(listOf("Cetus", "Mercado", "Dojo del clan", "En bóveda"), zonas.map { it.nombre })
        val comprar = SeccionZona.COMPRAR
        assertEquals(listOf(SeccionZona.JUGAR, comprar, comprar, SeccionZona.NO_DISPONIBLE), zonas.map { it.seccion })
        // El aviso prefiere dónde jugar, pero también sirve para lo que solo se compra.
        assertEquals("Cetus", zonaConMas(zonas, objetos[2].piezas.single())?.nombre)
        assertEquals("Mercado", zonaConMas(zonas, objetos[0].piezas.first())?.nombre)
    }

    @Test
    fun `solo cuenta piezas que faltan de objetos que no tengo ni masterice`() {
        assertEquals(1, zonas(a to Progreso(tengo = true)).cuentas()["Cetus"])
        assertEquals(1, zonas(a to Progreso(rangoAlcanzado = 30)).cuentas()["Cetus"])
        // B ya tiene el plano: en Venus no le falta nada, pero en Cetus sigue.
        val conPlano = zonas(b to Progreso(piezas = mapOf("Plano" to 1))).cuentas()
        assertEquals(1, conPlano["Venus"])
        assertEquals(2, conPlano["Cetus"])
        val noObtenible = calcularZonas(listOf(a.copy(obtenible = false)), DatosUsuario())
        assertEquals(emptyList<ZonaDeFarmeo>(), noObtenible)
    }

    @Test
    fun `marca los que se completan con una sola pieza`() {
        fun completa(progreso: Progreso) = zonas(b to progreso).first { it.nombre == "Cetus" }.objetos.single { it.objeto == b }
        // Faltan dos cañones: no es una sola pieza.
        completa(Progreso(piezas = mapOf("Plano" to 1))).let {
            assertEquals(false, it.seCompleta)
            assertEquals(2, it.piezas.single().cantidad)
        }
        completa(Progreso(piezas = mapOf("Plano" to 1, "Cañón" to 1))).let {
            assertEquals(true, it.seCompleta)
            assertEquals(1, it.piezas.single().cantidad)
            assertEquals(listOf("Nv. 5"), it.piezas.single().detalles)
        }
    }

    @Test
    fun `junta las reliquias y las separa por era`() {
        val reliquias = zonas().single { it.nombre == ZONA_RELIQUIAS }
        assertEquals(mapOf("Reliquias Lith" to 1, "Reliquias Axi" to 1), reliquias.partes.cuentas())
        val piezas = reliquias.objetos.single().piezas.associate { it.pieza.nombre to it.detalles }
        assertEquals(mapOf("Plano" to listOf("Axi P1", "Lith V1"), "Chasis" to listOf("Lith V1")), piezas)
        assertEquals(listOf("Plano"), reliquias.partes.single { it.nombre == "Reliquias Axi" }.objetos.single().piezas.map { it.pieza.nombre })
    }

    @Test
    fun `elige la zona del aviso`() {
        val zonas = zonas(a to Progreso(tengo = true))
        val varias = pieza("x", venus, cetus, boveda)
        assertEquals("Venus", zonaConMas(zonas, varias, "Venus")?.nombre)
        assertEquals("Cetus", zonaConMas(zonas(), varias)?.nombre)
        assertEquals(ZONA_RELIQUIAS, zonaConMas(zonas, pieza("x", axi))?.nombre)
        assertNull(zonaConMas(zonas, pieza("x", boveda)))
        assertNull(zonaConMas(zonas, varias, "Marte"))
    }

    @Test
    fun `combina los filtros y cuenta lo que se vera`() {
        fun aplicar(filtro: FiltroLista) = filtro.aplicar(todos, { it }, { it.zonasPendientes(Progreso()) })
        aplicar(FiltroLista()).let {
            assertEquals(todos, it.visibles)
            assertEquals(mapOf(TipoEquipo.PRIMARIAS to 3, TipoEquipo.CUERPO_A_CUERPO to 1), it.porTipo)
            assertEquals(2, it.porZona["Cetus"])
        }
        aplicar(FiltroLista(setOf(TipoEquipo.PRIMARIAS), setOf("Cetus", "Reliquias Axi"))).let {
            assertEquals(listOf(a, b), it.visibles)
            // D es cuerpo a cuerpo: se cuenta en su tipo porque está en la zona, y no en la zona porque no es primaria.
            assertEquals(mapOf(TipoEquipo.PRIMARIAS to 2, TipoEquipo.CUERPO_A_CUERPO to 1), it.porTipo)
            assertNull(it.porZona["Reliquias Axi"])
        }
        assertEquals(todos, aplicar(FiltroLista(TipoEquipo.entries.toSet())).visibles)
    }

    @Test
    fun `con el catalogo real coincide con contar a mano y es rapido`() {
        val objetos = leerCatalogo(File(System.getProperty("catalogo")).readText()).objetos
        val datos = DatosUsuario(
            objetos.filterIndexed { i, _ -> i % 3 == 0 }.associate { it.id to Progreso(tengo = true) } +
                objetos.filterIndexed { i, _ -> i % 3 == 1 }.associate { it.id to Progreso(piezas = mapOf(it.piezas.first().nombre to 1)) },
        )
        val zonas = calcularZonas(objetos, datos)
        val esperado = mutableMapOf<String, MutableSet<String>>()
        objetos.forEachIndexed { i, o ->
            if (i % 3 == 0 || !o.obtenible) return@forEachIndexed
            o.piezas.forEachIndexed { j, p ->
                if (i % 3 == 1 && j == 0 && p.cantidad == 1) return@forEachIndexed
                // Un objeto de una sola pieza ya completa tampoco aparece, porque esa pieza no falta.
                for (l in p.lugares) esperado.getOrPut(if (l.zona.startsWith("Reliquias ")) "Reliquias" else l.zona) { mutableSetOf() } += o.id
            }
        }
        assertEquals(esperado.mapValues { it.value.size }, zonas.cuentas())
        assertEquals(zonas.map { it.seccion }.sorted(), zonas.map { it.seccion })
        for ((_, suyas) in zonas.groupBy { it.seccion }) {
            assertEquals(suyas.map { it.objetos.size }.sortedDescending(), suyas.map { it.objetos.size })
        }
        val porSeccion = zonas.groupBy({ it.seccion }, { it.nombre })
        assertEquals(setOf("Mercado", "Dojo del clan"), porSeccion.getValue(SeccionZona.COMPRAR).toSet())
        assertEquals(setOf("En bóveda", "Evento", "Regalos de aniversario"), porSeccion.getValue(SeccionZona.NO_DISPONIBLE).toSet())

        repeat(20) { calcularZonas(objetos, datos) }
        val inicio = System.nanoTime()
        repeat(10) { calcularZonas(objetos, datos) }
        val promedio = (System.nanoTime() - inicio) / 10 / 1_000_000
        assertTrue("tarda $promedio ms", promedio < 50)
    }
}
