package cl.maestria.nucleo

import org.junit.Assert.assertEquals
import org.junit.Test

class ProgresoTest {
    private val arma = objeto("arma")
    private val kuva = objeto("kuva", rangoMax = 40)

    @Test
    fun `los cuatro estados`() {
        assertEquals(Estado.FALTA, arma.estado(Progreso()))
        assertEquals(Estado.EN_PIEZAS, arma.estado(Progreso(piezas = mapOf("Plano" to 1))))
        assertEquals(Estado.LISTO_PARA_SUBIR, arma.estado(Progreso(tengo = true, rangoAlcanzado = 29)))
        assertEquals(Estado.MASTERIZADO, arma.estado(Progreso(tengo = true, rangoAlcanzado = 30)))
    }

    @Test
    fun `tener el objeto pesa mas que tener piezas sueltas`() {
        assertEquals(Estado.LISTO_PARA_SUBIR, arma.estado(Progreso(tengo = true, piezas = mapOf("Plano" to 1))))
    }

    @Test
    fun `un objeto de rango 40 en 30 sigue sin masterizar`() {
        val progreso = Progreso(tengo = true, rangoAlcanzado = 30)
        assertEquals(Estado.LISTO_PARA_SUBIR, kuva.estado(progreso))
        assertEquals(3_000L, kuva.puntosGanados(progreso))
        assertEquals(1_000L, kuva.puntosPendientes(progreso))
    }

    @Test
    fun `los puntos tienen tope en el rango maximo`() {
        assertEquals(3_000L, arma.puntosGanados(Progreso(rangoAlcanzado = 40)))
        assertEquals(0L, arma.puntosPendientes(Progreso(rangoAlcanzado = 40)))
        assertEquals(6_000L, objeto("warframe", puntosPorRango = 200).puntosMaximos)
    }

    @Test
    fun `vender no quita la maestria`() {
        val vendido = Progreso(tengo = true, rangoAlcanzado = 30).copy(tengo = false)
        assertEquals(Estado.MASTERIZADO, arma.estado(vendido))
        assertEquals(3_000L, arma.puntosGanados(vendido))

        val vendidoAMedias = Progreso(tengo = false, rangoAlcanzado = 12)
        assertEquals(Estado.FALTA, arma.estado(vendidoAMedias))
        assertEquals(1_200L, arma.puntosGanados(vendidoAMedias))
    }

    @Test
    fun `una pieza que ya no esta en el catalogo no cambia el estado`() {
        assertEquals(Estado.FALTA, arma.estado(Progreso(piezas = mapOf("Pieza antigua" to 1))))
    }

    @Test
    fun `las piezas que sobran no se cuentan`() {
        assertEquals(1, cantidadDe(arma.piezas.single(), Progreso(piezas = mapOf("Plano" to 5))))
    }
}
