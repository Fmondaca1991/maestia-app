package cl.maestria.nucleo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RangosTest {
    @Test
    fun `cumple la tabla del encargo`() {
        val tabla = mapOf(
            0L to "0", 2_499L to "0",
            2_500L to "1", 9_999L to "1",
            10_000L to "2",
            2_102_499L to "28",
            2_102_500L to "29", 2_249_999L to "29",
            2_250_000L to "30", 2_397_499L to "30",
            2_397_500L to "L1",
        )
        for ((puntos, esperado) in tabla) {
            assertEquals("con $puntos puntos", esperado, etiquetaRango(rangoParaPuntos(puntos)))
        }
    }

    @Test
    fun `cada rango empieza justo en su umbral`() {
        for (rango in 1..60) {
            val umbral = puntosParaRango(rango)
            assertEquals(rango, rangoParaPuntos(umbral))
            assertEquals(rango - 1, rangoParaPuntos(umbral - 1))
        }
    }

    @Test
    fun `los rangos legendarios suman 147500 cada uno`() {
        assertEquals(2_250_000L, puntosParaRango(30))
        assertEquals(2_397_500L, puntosParaRango(31))
        assertEquals(2_545_000L, puntosParaRango(32))
        assertEquals("L2", etiquetaRango(32))
    }

    @Test
    fun `rechaza valores negativos`() {
        assertThrows(IllegalArgumentException::class.java) { rangoParaPuntos(-1) }
        assertThrows(IllegalArgumentException::class.java) { puntosParaRango(-1) }
    }
}
