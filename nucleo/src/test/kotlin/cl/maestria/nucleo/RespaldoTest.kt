package cl.maestria.nucleo

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RespaldoTest {
    private val rhino = objeto("/rhino", puntosPorRango = 200, nombre = "Rhino")
    private val kuva = objeto("/kuva", rangoMax = 40, nombre = "Kuva Bramma")
    private val chroma = objeto("/chroma", puntosPorRango = 200, nombre = "Chroma").copy(
        piezas = listOf(Pieza("Neurópticas", 1, "Simaris"), Pieza("Neurópticas de Volt", 1, "Dojo"), Pieza("Cañón", 2, "Dojo")),
    )
    private val objetos = listOf(rhino, kuva, chroma)

    private fun rechaza(texto: String) {
        assertThrows(texto, RespaldoInvalido::class.java) { leerRespaldo(texto, objetos) }
    }

    @Test
    fun `reconoce por nombre sin tildes ni mayusculas y por id`() {
        val i = leerRespaldo(
            """{"formato":1,"masterizados":["RHÍNO","No Existe"],
                "enProgreso":[{"nombre":"/kuva","rango":30}],
                "piezas":[{"nombre":"chroma","tengo":[{"pieza":"canon","cantidad":2},{"pieza":"Ala","cantidad":1}]}]}""",
            objetos,
        )
        assertEquals(3, i.reconocidos)
        assertEquals(listOf("No Existe", "chroma: Ala"), i.noReconocidos)
        assertEquals(Progreso(tengo = false, rangoAlcanzado = 30), i.progresos["/rhino"])
        assertEquals(Progreso(tengo = true, rangoAlcanzado = 30), i.progresos["/kuva"])
        assertEquals(Progreso(piezas = mapOf("Cañón" to 2)), i.progresos["/chroma"])
    }

    @Test
    fun `exportar e importar deja todo igual`() {
        val datos = DatosUsuario(
            mapOf(
                "/rhino" to Progreso(tengo = false, rangoAlcanzado = 30),
                "/kuva" to Progreso(tengo = true, rangoAlcanzado = 0),
                "/chroma" to Progreso(tengo = false, rangoAlcanzado = 7, piezas = mapOf("Neurópticas de Volt" to 1, "Pieza antigua" to 3)),
                "/fuera-del-catalogo" to Progreso(tengo = true, rangoAlcanzado = 12, piezas = mapOf("Plano" to 1)),
            ),
            puntosExtra = 123_456,
        )
        val i = leerRespaldo(exportarRespaldo(datos, objetos), objetos)
        assertEquals(emptyList<String>(), i.noReconocidos)
        assertEquals(1, i.fueraDeCatalogo)
        val otros = DatosUsuario(mapOf("/kuva" to Progreso(true, 40)), 9)
        assertEquals(datos, i.aplicar(otros, ModoImportacion.REEMPLAZAR, objetos).datos)
        assertEquals(datos, i.aplicar(DatosUsuario(), ModoImportacion.COMBINAR, objetos).datos)
    }

    @Test
    fun `un respaldo vacio tambien vuelve igual`() {
        val i = leerRespaldo(exportarRespaldo(DatosUsuario(), objetos), objetos)
        assertEquals(DatosUsuario(), i.aplicar(DatosUsuario(puntosExtra = 5), ModoImportacion.REEMPLAZAR, objetos).datos)
    }

    @Test
    fun `combinar nunca baja un rango ni quita algo`() {
        val actual = DatosUsuario(
            mapOf("/kuva" to Progreso(true, 35), "/chroma" to Progreso(piezas = mapOf("Cañón" to 1))),
            puntosExtra = 500,
        )
        val i = leerRespaldo(
            """{"formato":1,"puntosExtra":0,"enProgreso":[{"nombre":"Kuva Bramma","rango":30,"tengo":false}],
                "piezas":[{"nombre":"Chroma","tengo":[{"pieza":"Neurópticas"}]}]}""",
            objetos,
        )
        val datos = i.aplicar(actual, ModoImportacion.COMBINAR, objetos).datos
        assertEquals(Progreso(true, 35), datos.progreso("/kuva"))
        assertEquals(mapOf("Cañón" to 1, "Neurópticas" to 1), datos.progreso("/chroma").piezas)
        assertEquals(500L, datos.puntosExtra)
    }

    @Test
    fun `puntosTotales define los puntos extra segun el equipo resultante`() {
        val actual = DatosUsuario(mapOf("/kuva" to Progreso(true, 40)))
        val i = leerRespaldo("""{"formato":1,"puntosTotales":15000,"masterizados":["Rhino"]}""", objetos)
        val reemplazo = i.aplicar(actual, ModoImportacion.REEMPLAZAR, objetos)
        assertEquals(9_000L, reemplazo.datos.puntosExtra)
        assertEquals(15_000L, reemplazo.resumen.puntos)
        assertEquals(5_000L, i.aplicar(actual, ModoImportacion.COMBINAR, objetos).datos.puntosExtra)
    }

    @Test
    fun `un puntosTotales menor que el equipo avisa y no se aplica`() {
        val i = leerRespaldo("""{"formato":1,"puntosTotales":100,"puntosExtra":70,"masterizados":["Rhino"]}""", objetos)
        val r = i.aplicar(DatosUsuario(), ModoImportacion.REEMPLAZAR, objetos)
        assertTrue(r.totalDescartado)
        assertEquals(70L, r.datos.puntosExtra)
        assertEquals(6_070L, r.resumen.puntos)
    }

    @Test
    fun `rechaza archivos danados o de otro formato`() {
        rechaza("")
        rechaza("hola")
        rechaza("[]")
        rechaza("{}")
        rechaza("""{"formato":2}""")
        rechaza("""{"formato":[1]}""")
        rechaza("""{"formato":1,"masterizado":["Rhino"]}""")
        rechaza("""{"formato":1,"masterizados":["Rhino"]""")
        rechaza("""{"formato":1,"puntosExtra":-1}""")
        rechaza("""{"formato":1,"puntosTotales":-1}""")
        rechaza("""{"formato":1,"puntosExtra":999999999999}""")
        rechaza("""{"formato":1,"enProgreso":[{"rango":3}]}""")
        rechaza("""{"formato":1,"enProgreso":[{"nombre":"Rhino","rango":-3}]}""")
        rechaza("""{"formato":1,"piezas":[{"nombre":"Chroma","tengo":[{"pieza":"Cañón","cantidad":-1}]}]}""")
    }

    @Test
    fun `el ejemplo del repositorio se reconoce completo`() {
        val catalogo = leerCatalogo(File(System.getProperty("catalogo")).readText())
        val i = leerRespaldo(File(System.getProperty("ejemplo")).readText(), catalogo.objetos)
        assertEquals(emptyList<String>(), i.noReconocidos)
        assertTrue(i.reconocidos > 0)
        val r = i.aplicar(DatosUsuario(), ModoImportacion.REEMPLAZAR, catalogo.objetos)
        assertFalse(r.totalDescartado)
        // 2 warframes, 3 armas, Kuva Bramma en 30, Lex en 12 y 1.500 puntos extra.
        assertEquals(12_000L + 9_000L + 3_000L + 1_200L + 1_500L, r.resumen.puntos)
        assertEquals(3, r.resumen.rango)
    }
}
