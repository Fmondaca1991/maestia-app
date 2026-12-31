package cl.maestria.nucleo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DatosUsuarioTest {
    @Test
    fun `un progreso vacio no se guarda`() {
        val datos = DatosUsuario().con("a", Progreso(tengo = true)).con("a", Progreso(piezas = mapOf("Plano" to 0)))
        assertEquals(DatosUsuario(), datos)
    }

    @Test
    fun `deshacer devuelve agregados, cambios, borrados y puntos extra`() {
        val antes = DatosUsuario(
            mapOf("cambia" to Progreso(true, 5), "se-borra" to Progreso(piezas = mapOf("Plano" to 1)), "igual" to Progreso(true)),
            puntosExtra = 100,
        )
        val despues = DatosUsuario(
            mapOf("cambia" to Progreso(true, 9), "nuevo" to Progreso(true), "igual" to Progreso(true)),
            puntosExtra = 200,
        )
        val cambio = cambioEntre(antes, despues)!!
        assertEquals(setOf("cambia", "se-borra", "nuevo"), cambio.progresos.keys)
        assertEquals(antes, despues.revertir(cambio))
    }

    @Test
    fun `sin diferencias no hay nada que deshacer`() {
        assertNull(cambioEntre(DatosUsuario(), DatosUsuario()))
    }

    @Test
    fun `el filtro ignora tildes y mayusculas`() {
        val o = objeto("a", nombre = "Ácheron Prime").copy(maestriaRequerida = 8, prime = true)
        assertTrue(Filtro(texto = " acherón ").acepta(o))
        assertTrue(!Filtro(texto = "otro").acepta(o))
        assertTrue(!Filtro(prime = false).acepta(o))
        assertTrue(!Filtro(maestriaMaxima = 7).acepta(o))
        assertTrue(Filtro(prime = true, maestriaMaxima = 8, grupo = "Primarias").acepta(o))
        assertTrue(!Filtro(grupo = "Melé").acepta(o))
    }

    @Test
    fun `los no obtenibles quedan ocultos por defecto`() {
        val o = objeto("a").copy(obtenible = false)
        assertTrue(!Filtro().acepta(o))
        assertTrue(Filtro(incluirNoObtenibles = true).acepta(o))
    }

    @Test
    fun `la direccion de la wiki se codifica`() {
        assertEquals("https://wiki.warframe.com/w/Braton_Prime", urlWiki(objeto("a", nombre = "Braton Prime")))
        assertEquals("https://wiki.warframe.com/w/Cobra_%26_Crane", urlWiki(objeto("a", nombre = "Cobra & Crane")))
    }
}
