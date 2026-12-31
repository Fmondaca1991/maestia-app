package cl.maestria.app

import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import cl.maestria.nucleo.DatosUsuario
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Recorre la app completa, con el catálogo que va dentro de la APK y la base de datos real. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w390dp-h800dp-xhdpi")
class AppTest {
    @get:Rule
    val regla = createAndroidComposeRule<MainActivity>()

    private fun esperar(texto: String) = regla.waitUntil("aparece \"$texto\"", 10_000) {
        regla.onAllNodes(hasText(texto)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun tocar(texto: String) {
        esperar(texto)
        regla.onNodeWithText(texto).performClick()
    }

    private fun tocarIcono(descripcion: String) {
        regla.waitUntil("aparece el ícono \"$descripcion\"", 10_000) {
            regla.onAllNodes(hasContentDescription(descripcion)).fetchSemanticsNodes().isNotEmpty()
        }
        regla.onNodeWithContentDescription(descripcion).performClick()
    }

    private fun datos(): DatosUsuario = (regla.activity.modelo.estado.value as EstadoApp.Listo).datos

    private fun esperarDatos(condicion: (DatosUsuario) -> Boolean) =
        regla.waitUntil(10_000) { (regla.activity.modelo.estado.value as? EstadoApp.Listo)?.datos?.let(condicion) == true }

    private fun abrirDetalle(nombre: String) {
        tocar("Faltan")
        esperar("Buscar por nombre")
        regla.onNodeWithText("Buscar por nombre").performTextInput(nombre)
        regla.onNode(hasScrollToNodeAction() and !hasText("Todos los grupos")).performScrollToNode(hasContentDescription("Marcar que tengo $nombre"))
        regla.onNode(hasText(nombre) and !hasSetTextAction()).performClick()
        esperar("Marcar como masterizado")
    }

    private fun archivo(texto: String) = File(regla.activity.cacheDir, "prueba.json").apply { writeText(texto) }

    @Test
    fun `una instalacion nueva muestra rango 0`() {
        esperar("Faltan 2.500 puntos para el rango 1")
        regla.onNodeWithText("0").assertIsDisplayed()
        regla.onNodeWithText("0 puntos en total").assertIsDisplayed()
        regla.onNodeWithText("Te falta 1 arma de 3.000 puntos.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `marcar, masterizar, deshacer y vender`() {
        tocar("Faltan")
        esperar("Buscar por nombre")
        regla.onNodeWithText("Buscar por nombre").performTextInput("BRÁTON PRIME")
        tocarIcono("Marcar que tengo Braton Prime")
        esperar("Braton Prime: lo tengo")

        tocar("Listos")
        esperar("0 / 30")
        tocarIcono("Marcar Braton Prime como masterizado")
        esperarDatos { it.progresos.values.single().rangoAlcanzado == 30 }
        tocar("Resumen")
        esperar("3.000 puntos en total")

        tocarIcono("Deshacer")
        esperar("0 puntos en total")
        assertEquals(0, datos().progresos.values.single().rangoAlcanzado)
        assertTrue(datos().progresos.values.single().tengo)
    }

    @Test
    fun `vender conserva la maestria`() {
        abrirDetalle("Rhino")
        regla.onNode(isToggleable() and hasText("Lo tengo")).performClick()
        esperarDatos { it.progresos.isNotEmpty() }
        regla.onNodeWithText("Marcar como masterizado").performClick()
        esperar("6.000 puntos")
        regla.onNode(isToggleable() and hasText("Lo tengo")).assertIsOn().performClick()
        esperarDatos { !it.progresos.values.single().tengo }
        regla.onNodeWithText("Masterizado").assertIsDisplayed()
        regla.onNode(isToggleable() and hasText("Lo tengo")).assertIsOff()
    }

    @Test
    fun `cambiar el rango con el dialogo`() {
        abrirDetalle("Rhino")
        tocar("Cambiar rango")
        repeat(2) { tocarIcono("Subir uno") }
        tocar("Guardar")
        esperar("Rango 2 de 30")
        regla.onNodeWithText("Le quedan 5.600 puntos").assertIsDisplayed()
    }

    @Test
    fun `las piezas de Chroma se marcan por separado`() {
        abrirDetalle("Chroma")
        regla.onNodeWithText("Neurópticas de Volt").performScrollTo().performClick()
        esperarDatos { it.progresos.isNotEmpty() }
        assertEquals(mapOf("Neurópticas de Volt" to 1), datos().progresos.values.single().piezas)
        tocarIcono("Volver")
        tocar("Piezas")
        esperar("Tengo: Neurópticas de Volt")
        regla.onNodeWithText("Falta Neurópticas").assertIsDisplayed()
    }

    @Test
    fun `una pieza que es otra arma abre su detalle`() {
        abrirDetalle("Aklex")
        regla.onNodeWithText("Ver Lex · Falta").performScrollTo().performClick()
        esperar("Rango 0 de 30")
        regla.waitUntil(10_000) { regla.onAllNodes(hasText("Ver Lex · Falta")).fetchSemanticsNodes().isEmpty() }
        regla.onNodeWithText("Lex").assertIsDisplayed()
        tocarIcono("Volver")
        esperar("Ver Lex · Falta")
    }

    @Test
    fun `los puntos extra suben el rango y se pueden deshacer`() {
        esperar("0 puntos en total")
        tocarIcono("Ajustes")
        esperar("Exportar respaldo")
        regla.onNode(hasText("0") and hasSetTextAction()).performTextReplacement("10000")
        tocar("Guardar")
        esperarDatos { it.puntosExtra == 10_000L }
        tocarIcono("Volver")
        esperar("Faltan 12.500 puntos para el rango 3")
        tocarIcono("Deshacer")
        esperar("0 puntos en total")
    }

    @Test
    fun `importar muestra el resumen antes de aplicar y se puede deshacer`() {
        esperar("0 puntos en total")
        val texto = """{"formato":1,"puntosTotales":12000,"masterizados":["rhíno","Inventado"],"enProgreso":[{"nombre":"Kuva Bramma","rango":30}]}"""
        regla.activity.modelo.abrirArchivo(Uri.fromFile(archivo(texto)))
        esperar("Revisar importación")
        regla.onNodeWithText("Se reconocieron 2 objetos.").assertIsDisplayed()
        regla.onNodeWithText("Inventado").assertIsDisplayed()
        regla.onNodeWithText("Rango resultante: 2").assertIsDisplayed()
        assertEquals("todavía no debe guardar nada", DatosUsuario(), datos())

        tocar("Aplicar")
        esperar("12.000 puntos en total")
        assertEquals(3_000L, datos().puntosExtra)
        tocarIcono("Deshacer")
        esperar("0 puntos en total")
        assertEquals(DatosUsuario(), datos())
    }

    @Test
    fun `un archivo danado no cambia nada`() {
        esperar("0 puntos en total")
        regla.activity.modelo.cambiarPuntosExtra(700)
        esperar("700 puntos en total")
        regla.activity.modelo.abrirArchivo(Uri.fromFile(archivo("""{"formato":1,"masterizados":["Rhino"""")))
        regla.waitUntil(10_000) { regla.onAllNodes(hasText("No se importó nada", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(DatosUsuario(puntosExtra = 700), datos())
    }

    @Test
    fun `exportar, borrar e importar deja todo igual`() {
        esperar("0 puntos en total")
        val modelo = regla.activity.modelo
        val ejemplo = """{"formato":1,"puntosExtra":70,"enProgreso":[{"nombre":"Rhino","rango":30,"tengo":false},{"nombre":"Lex","rango":4}],
            "piezas":[{"nombre":"Chroma","tengo":[{"pieza":"Neurópticas de Volt"}]}]}"""
        modelo.abrirArchivo(Uri.fromFile(archivo(ejemplo)))
        tocar("Aplicar")
        esperarDatos { it.puntosExtra == 70L }
        val originales = datos()
        assertEquals(3, originales.progresos.size)

        val respaldo = File(regla.activity.cacheDir, "respaldo.json").apply { writeText("x".repeat(100_000)) }
        modelo.exportar(Uri.fromFile(respaldo))
        esperar("Respaldo guardado")
        modelo.abrirArchivo(Uri.fromFile(archivo("""{"formato":1}""")))
        tocar("Reemplazar")
        tocar("Aplicar")
        esperarDatos { it == DatosUsuario() }

        modelo.abrirArchivo(Uri.fromFile(respaldo))
        tocar("Reemplazar")
        tocar("Aplicar")
        esperarDatos { it == originales }
    }

    @Test
    fun `el widget abre el detalle, con la app ya abierta y una sola vez`() {
        esperar("0 puntos en total")
        val objetos = (regla.activity.modelo.estado.value as EstadoApp.Listo).catalogo.objetos
        val intent = MainActivity.intent(regla.activity, objetos.first { it.nombre == "Kuva Bramma" }.id)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(regla.activity, intent)
        }
        esperar("Rango 0 de 40")
        regla.onNodeWithText("Kuva Bramma").assertIsDisplayed()
        tocarIcono("Volver")
        esperar("0 puntos en total")
        regla.activityRule.scenario.recreate()
        esperar("0 puntos en total")
    }
}

/** El widget abre la app cerrada. */
@RunWith(RobolectricTestRunner::class)
class AbrirDesdeWidgetTest {
    @get:Rule
    val regla = createEmptyComposeRule()

    @Test
    fun `abre directo el detalle y volver lleva al resumen`() {
        val app = ApplicationProvider.getApplicationContext<MaestriaApp>()
        val id = runBlocking { app.catalogo()!!.objetos.first { it.nombre == "Kuva Bramma" }.id }
        ActivityScenario.launch<MainActivity>(MainActivity.intent(app, id)).use {
            regla.waitUntil(10_000) { regla.onAllNodes(hasText("Rango 0 de 40")).fetchSemanticsNodes().isNotEmpty() }
            regla.onNodeWithContentDescription("Volver").performClick()
            regla.waitUntil(10_000) { regla.onAllNodes(hasText("0 puntos en total")).fetchSemanticsNodes().isNotEmpty() }
        }
    }
}
