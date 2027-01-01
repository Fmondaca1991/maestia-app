package cl.maestria.nucleo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PropiosTest {
    private val rhino = objeto("/rhino", 200, nombre = "Rhino")
    private val catalogo = listOf(rhino)
    private val propio = objetoPropio("1", " Nueva Prime ", "Primarias", 100, 40)
    private val datos = DatosUsuario(mapOf("/rhino" to Progreso(true, 30)), 7).agregar(propio).con(propio.id, Progreso(true, 30))

    @Test
    fun `suma puntos como cualquier objeto`() {
        assertTrue(propio.esPropio && propio.prime)
        assertEquals("Nueva Prime", propio.nombre)
        val resumen = calcularResumen(catalogo.conPropios(datos), datos.progresos, datos.puntosExtra)
        assertEquals(6_000L + 3_000L + 7L, resumen.puntos)
        assertEquals(listOf(1_000L), resumen.porSubir.map { it.puntosPendientes })
        assertEquals(Estado.FALTA, propio.estado(Progreso()))
        assertThrows(IllegalArgumentException::class.java) { objetoPropio("2", " ", "Primarias", 100, 30) }
    }

    @Test
    fun `al aparecer en el catalogo se ofrece unirlo sin perder progreso`() {
        assertEquals(emptyList<ParaUnir>(), porUnir(catalogo.conPropios(datos), datos))
        val llegado = objeto("/nueva", rangoMax = 40, nombre = "NUEVA prime")
        val par = porUnir((catalogo + llegado).conPropios(datos), datos).single()
        assertEquals(ParaUnir(propio, llegado), par)
        val antes = datos.con("/nueva", Progreso(piezas = mapOf("Plano" to 1)))
        val unido = antes.unir(par)
        assertEquals(Progreso(true, 30, mapOf("Plano" to 1)), unido.progreso("/nueva"))
        assertEquals(emptyMap<String, Objeto>(), unido.propios)
        assertFalse(propio.id in unido.progresos)
        assertEquals(datos.progreso("/rhino"), unido.progreso("/rhino"))
        assertEquals(antes, unido.revertir(cambioEntre(antes, unido)!!))
    }

    @Test
    fun `agregar y quitar se deshacen`() {
        val sin = datos.quitar(propio)
        assertEquals(DatosUsuario(mapOf("/rhino" to Progreso(true, 30)), 7), sin)
        assertEquals(datos, sin.revertir(cambioEntre(datos, sin)!!))
        assertEquals(sin, sin.agregar(propio).revertir(cambioEntre(sin, sin.agregar(propio))!!))
    }

    @Test
    fun `el respaldo los lleva completos y sin ninguno no cambia de forma`() {
        val texto = exportarRespaldo(datos, catalogo)
        val leido = leerRespaldo(texto, catalogo)
        assertEquals(0, leido.fueraDeCatalogo)
        assertEquals(datos, leido.aplicar(DatosUsuario(), ModoImportacion.REEMPLAZAR, catalogo).datos)
        assertEquals(datos, leido.aplicar(datos, ModoImportacion.COMBINAR, catalogo).datos)
        assertFalse("propios" in exportarRespaldo(datos.quitar(propio), catalogo))
        assertThrows(RespaldoInvalido::class.java) { leerRespaldo(texto.replace("\"rangoMax\": 40", "\"rangoMax\": 0"), catalogo) }
    }
}
