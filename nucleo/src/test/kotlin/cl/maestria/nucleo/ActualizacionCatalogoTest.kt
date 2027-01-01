package cl.maestria.nucleo

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ActualizacionCatalogoTest {
    private val texto = File(System.getProperty("catalogo")).readText()
    private val actual = leerCatalogo(texto)

    private fun conVersion(version: Int, de: String = texto) = de.replaceFirst(Regex("\"version\": ?\\d+"), "\"version\": $version")

    private val nuevoObjeto = """{"id":"/nuevo","nombre":"Nuevo","grupo":"Primarias","puntosPorRango":100,"rangoMax":30,
        "maestriaRequerida":0,"prime":false,"obtenible":true,
        "piezas":[{"nombre":"Plano","cantidad":1,"donde":"Luna","lugares":[{"zona":"Luna","tipo":"mision","detalles":["x"]}]}]},"""

    private fun rechazo(texto: String) = assertThrows(CatalogoInvalido::class.java) { revisarActualizacion(texto, actual) }.message!!

    @Test
    fun `acepta uno mas nuevo con objetos y lugares nuevos`() {
        val ampliado = conVersion(actual.version + 1).replaceFirst("\"objetos\": [", "\"objetos\": [$nuevoObjeto")
        val nuevo = revisarActualizacion(ampliado, actual)!!
        assertEquals(actual.objetos.size + 1, nuevo.objetos.size)
        assertEquals(setOf("Luna"), nuevo.objetos.first().zonas())
    }

    @Test
    fun `la misma version no es novedad y una mas antigua se rechaza`() {
        assertNull(revisarActualizacion(texto, actual))
        assertTrue("más antigua" in rechazo(conVersion(actual.version - 1)))
    }

    @Test
    fun `rechaza uno danado, cortado o con ids repetidos`() {
        val nuevo = conVersion(actual.version + 1)
        rechazo("")
        rechazo("<html>404</html>")
        rechazo(nuevo.dropLast(nuevo.length / 3))
        rechazo(nuevo.dropLast(1))
        val id = actual.objetos[1].id
        assertTrue("Id repetido" in rechazo(nuevo.replaceFirst("\"${actual.objetos[0].id}\"", "\"$id\"")))
    }

    @Test
    fun `rechaza uno que perdio objetos o lugares`() {
        val nuevo = conVersion(actual.version + 1)
        assertTrue("le faltan 1 objetos" in rechazo(nuevo.replaceFirst("\"${actual.objetos[0].id}\"", "\"/otro\"")))
        // Sin el campo, el catálogo se lee igual: por eso hay que comparar con el que ya se tiene.
        assertTrue("lugares" in rechazo(nuevo.replace("\"lugares\"", "\"otracosa\"")))
    }
}
