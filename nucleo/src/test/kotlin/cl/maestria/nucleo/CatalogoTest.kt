package cl.maestria.nucleo

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogoTest {
    private fun objetoJson(id: String = "/a", puntos: Int = 100, cantidad: Int = 1) =
        """{"id":"$id","nombre":"Uno","grupo":"Primarias","puntosPorRango":$puntos,"rangoMax":30,
            "maestriaRequerida":0,"prime":false,"obtenible":true,"campoFuturo":1,
            "piezas":[{"nombre":"Plano","cantidad":$cantidad,"donde":"Mercado"}]}"""

    private fun catalogoJson(vararg objetos: String, version: Int = 1) =
        """{"version":$version,"fecha":"2026-01-01","fuente":"prueba","objetos":[${objetos.joinToString()}]}"""

    private fun rechaza(texto: String) {
        assertThrows(CatalogoInvalido::class.java) { leerCatalogo(texto) }
    }

    @Test
    fun `lee un catalogo e ignora campos desconocidos`() {
        val catalogo = leerCatalogo(catalogoJson(objetoJson()))
        assertEquals("/a", catalogo.objetos.single().id)
        assertEquals(null, catalogo.objetos.single().piezas.single().objetoId)
    }

    @Test
    fun `rechaza un catalogo danado`() {
        val bueno = catalogoJson(objetoJson())
        rechaza("")
        rechaza("<html>404</html>")
        rechaza(bueno.dropLast(5))
        rechaza(bueno.replace("\"grupo\":\"Primarias\",", ""))
        rechaza(catalogoJson())
        rechaza(catalogoJson(objetoJson(), version = 0))
        rechaza(catalogoJson(objetoJson("/a"), objetoJson("/a")))
        rechaza(catalogoJson(objetoJson(id = " ")))
        rechaza(catalogoJson(objetoJson(puntos = 0)))
        rechaza(catalogoJson(objetoJson(cantidad = 0)))
    }

    @Test
    fun `el catalogo del repositorio es valido`() {
        val catalogo = leerCatalogo(File(System.getProperty("catalogo")).readText())
        val ids = catalogo.objetos.map { it.id }.toSet()
        assertTrue("trae ${ids.size} objetos", ids.size >= 825)
        val rotas = catalogo.objetos.flatMap { it.piezas }.mapNotNull { it.objetoId }.filter { it !in ids }
        assertEquals(emptyList<String>(), rotas)
    }
}
