package cl.maestria.nucleo

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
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
        val plano = """{"nombre":"Plano","cantidad":1,"donde":"Mercado"}"""
        rechaza(bueno.replace(plano, "$plano,${plano.replace("Plano", "PLANO")}"))
    }

    @Test
    fun `lee los lugares, y tambien un catalogo sin ellos o con un tipo nuevo`() {
        val plano = """"donde":"Mercado""""
        fun lugares(json: String) =
            leerCatalogo(catalogoJson(objetoJson()).replace(plano, """$plano,"lugares":$json""")).objetos.single().piezas.single().lugares
        assertEquals(emptyList<Lugar>(), leerCatalogo(catalogoJson(objetoJson())).objetos.single().piezas.single().lugares)
        assertEquals(emptyList<Lugar>(), lugares("[]"))
        assertEquals(
            listOf(Lugar("Cetus", TipoLugar.CONTRATO, listOf("Nv. 5")), Lugar("Luna", TipoLugar.OTRO)),
            lugares("""[{"zona":"Cetus","tipo":"contrato","detalles":["Nv. 5"]},{"zona":"Luna","tipo":"inventado","detalles":[]}]"""),
        )
        assertThrows(CatalogoInvalido::class.java) { lugares("""[{"zona":" ","tipo":"mision","detalles":[]}]""") }
        assertThrows(CatalogoInvalido::class.java) { lugares("""[{"tipo":"mision","detalles":[]}]""") }
    }

    @Test
    fun `los lugares del repositorio se leen todos con su tipo`() {
        val texto = File(System.getProperty("catalogo")).readText()
        val lugares = leerCatalogo(texto).objetos.flatMap { it.piezas }.flatMap { it.lugares }
        // Sin exigir que estén todos los tipos: el catálogo se actualiza solo y un evento puede terminar.
        assertTrue(lugares.size > 1_000)
        for (tipo in TipoLugar.entries) {
            val enJson = Regex("\"tipo\": ?\"${tipo.name.lowercase()}\"").findAll(texto).count()
            assertEquals("$tipo", enJson, lugares.count { it.tipo == tipo })
        }
        assertTrue(lugares.all { it.detalles.isNotEmpty() })
    }

    @Test
    fun `todos los grupos del repositorio tienen tipo de equipo`() {
        val objetos = leerCatalogo(File(System.getProperty("catalogo")).readText()).objetos
        assertEquals(TipoEquipo.entries.toSet() - TipoEquipo.OTROS, objetos.map { TipoEquipo.de(it) }.toSet())
    }

    @Test
    fun `ningun objeto del repositorio repite el nombre de una pieza`() {
        // Se lee el JSON directo para nombrar los objetos con problemas, en vez de solo rechazar el catálogo.
        val objetos = Json.parseToJsonElement(File(System.getProperty("catalogo")).readText())
            .jsonObject.getValue("objetos").jsonArray.map { it.jsonObject }
        val conRepetidas = objetos.filter { objeto ->
            val nombres = objeto.getValue("piezas").jsonArray
                .map { normalizar(it.jsonObject.getValue("nombre").jsonPrimitive.content) }
            nombres.toSet().size != nombres.size
        }
        assertEquals(emptyList<String>(), conRepetidas.map { it.getValue("nombre").jsonPrimitive.content })
    }

    @Test
    fun `las piezas prestadas dicen de quien son`() {
        val porNombre = leerCatalogo(File(System.getProperty("catalogo")).readText()).objetos.associateBy { it.nombre }
        fun piezas(nombre: String) = porNombre.getValue(nombre).piezas.map { it.nombre }
        assertTrue(piezas("Chroma").containsAll(listOf("Neurópticas", "Neurópticas de Volt")))
        assertTrue(piezas("Pride").containsAll(listOf("Hoja", "Hoja de Wrath")))
        assertTrue(piezas("Wrath").containsAll(listOf("Hoja", "Hoja de Pride")))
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
