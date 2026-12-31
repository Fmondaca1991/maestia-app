package cl.maestria.nucleo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ResumenTest {
    private val arma = objeto("arma")
    private val otra = objeto("otra")
    private val warframe = objeto("warframe", puntosPorRango = 200)
    private val kuva = objeto("kuva", rangoMax = 40)
    private val todos = listOf(arma, otra, warframe, kuva)
    private val sinSubir = Progreso(tengo = true)

    @Test
    fun `la app vacia parte en rango 0`() {
        val r = calcularResumen(todos, emptyMap(), 0)
        assertEquals(0, r.rango)
        assertEquals(0L, r.puntos)
        assertEquals(2_500L, r.puntosParaSiguiente)
        assertEquals(0f, r.avance)
        assertEquals(0f, r.avanceProyectado)
        assertTrue(r.porSubir.isEmpty())
        assertEquals(FaltanteSiguiente(0, 1), r.faltante)
    }

    @Test
    fun `suma objetos y puntos extra`() {
        val progresos = mapOf(
            "arma" to Progreso(tengo = false, rangoAlcanzado = 30),
            "warframe" to Progreso(tengo = true, rangoAlcanzado = 10),
        )
        val r = calcularResumen(todos, progresos, 5_000)
        assertEquals(3_000L + 2_000L + 5_000L, r.puntos)
        assertEquals(2, r.rango)
    }

    @Test
    fun `proyecta solo lo que tengo sin masterizar`() {
        val progresos = mapOf(
            "arma" to sinSubir,
            "kuva" to Progreso(tengo = true, rangoAlcanzado = 30),
            "warframe" to Progreso(tengo = false, rangoAlcanzado = 5),
            "otra" to Progreso(piezas = mapOf("Plano" to 1)),
        )
        val r = calcularResumen(todos, progresos, 0)
        assertEquals(4_000L, r.puntos)
        assertEquals(8_000L, r.puntosProyectados)
        assertEquals(1, r.rangoProyectado)
        assertEquals(listOf("arma", "kuva"), r.porSubir.map { it.objeto.id })
    }

    @Test
    fun `ordena por puntos pendientes de mayor a menor y desempata por nombre`() {
        val r = calcularResumen(todos.reversed(), todos.associate { it.id to sinSubir }, 0)
        assertEquals(listOf("warframe", "kuva", "arma", "otra"), r.porSubir.map { it.objeto.id })
        assertEquals(listOf(6_000L, 4_000L, 3_000L, 3_000L), r.porSubir.map { it.puntosPendientes })
    }

    @Test
    fun `cuenta cuantos objetos bastan para el siguiente rango`() {
        // De 2.500 a 10.000 faltan 7.500: warframe (6.000) no basta, con kuva (4.000) sí.
        val r = calcularResumen(todos, todos.associate { it.id to sinSubir }, 2_500)
        assertEquals(FaltanteSiguiente(2, 0), r.faltante)
    }

    @Test
    fun `basta cuando los puntos calzan justo`() {
        val r = calcularResumen(todos, mapOf("warframe" to sinSubir), 4_000)
        assertEquals(6_000L, r.puntosParaSiguiente)
        assertEquals(FaltanteSiguiente(1, 0), r.faltante)
    }

    @Test
    fun `si el inventario no alcanza informa las armas adicionales redondeando hacia arriba`() {
        // Faltan 7.500 y arma aporta 3.000: quedan 4.500, o sea 2 armas más.
        assertEquals(FaltanteSiguiente(1, 2), calcularResumen(todos, mapOf("arma" to sinSubir), 2_500).faltante)
        // Faltan 6.000 y no tengo nada: exactamente 2 armas.
        assertEquals(FaltanteSiguiente(0, 2), calcularResumen(todos, emptyMap(), 4_000).faltante)
    }

    @Test
    fun `la barra mide el tramo entre rangos y no pasa de 1`() {
        val r = calcularResumen(todos, mapOf("arma" to sinSubir), 4_000)
        assertEquals(0.2f, r.avance, 0.0001f)
        assertEquals(0.6f, r.avanceProyectado, 0.0001f)
        assertEquals(1f, calcularResumen(todos, todos.associate { it.id to sinSubir }, 4_000).avanceProyectado)
    }

    @Test
    fun `rechaza puntos extra negativos`() {
        assertThrows(IllegalArgumentException::class.java) { calcularResumen(todos, emptyMap(), -1) }
    }
}
