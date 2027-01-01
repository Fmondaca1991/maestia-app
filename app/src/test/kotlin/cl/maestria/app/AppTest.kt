package cl.maestria.app

import android.net.Uri
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import cl.maestria.app.datos.FiltrosGuardados
import cl.maestria.app.datos.ListaFiltrable
import cl.maestria.nucleo.DatosUsuario
import cl.maestria.nucleo.FiltroLista
import cl.maestria.nucleo.SeccionZona
import cl.maestria.nucleo.TipoEquipo
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    /** Los puntos exactos se ven al tocar el avance, en Resumen. */
    private fun esperarPuntos(texto: String) {
        esperar("Rango de maestría")
        val plegado = regla.onAllNodes(hasText("Toca para ver los puntos exactos"))
        if (plegado.fetchSemanticsNodes().isNotEmpty()) plegado.onFirst().performClick()
        esperar(texto)
    }

    private fun objeto(nombre: String) =
        (regla.activity.modelo.estado.value as EstadoApp.Listo).catalogo.objetos.first { it.nombre == nombre }

    private fun contiene(texto: String) = hasText(texto, substring = true)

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
        esperarPuntos("Faltan 2.500 puntos para el rango 1")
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
        esperarPuntos("3.000 puntos en total")

        tocarIcono("Deshacer")
        esperarPuntos("0 puntos en total")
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
        esperarPuntos("0 puntos en total")
        tocarIcono("Ajustes")
        esperar("Exportar respaldo")
        regla.onNode(hasText("0") and hasSetTextAction()).performTextReplacement("10000")
        tocar("Guardar")
        esperarDatos { it.puntosExtra == 10_000L }
        tocarIcono("Volver")
        esperarPuntos("Faltan 12.500 puntos para el rango 3")
        tocarIcono("Deshacer")
        esperarPuntos("0 puntos en total")
    }

    @Test
    fun `importar muestra el resumen antes de aplicar y se puede deshacer`() {
        esperarPuntos("0 puntos en total")
        val texto = """{"formato":1,"puntosTotales":12000,"masterizados":["rhíno","Inventado"],"enProgreso":[{"nombre":"Kuva Bramma","rango":30}]}"""
        regla.activity.modelo.abrirArchivo(Uri.fromFile(archivo(texto)))
        esperar("Revisar importación")
        regla.onNodeWithText("Se reconocieron 2 objetos.").assertIsDisplayed()
        regla.onNodeWithText("Inventado").assertIsDisplayed()
        regla.onNodeWithText("Rango resultante: 2").assertIsDisplayed()
        assertEquals("todavía no debe guardar nada", DatosUsuario(), datos())

        tocar("Aplicar")
        esperarPuntos("12.000 puntos en total")
        assertEquals(3_000L, datos().puntosExtra)
        tocarIcono("Deshacer")
        esperarPuntos("0 puntos en total")
        assertEquals(DatosUsuario(), datos())
    }

    @Test
    fun `un archivo danado no cambia nada`() {
        esperarPuntos("0 puntos en total")
        regla.activity.modelo.cambiarPuntosExtra(700)
        esperarPuntos("700 puntos en total")
        regla.activity.modelo.abrirArchivo(Uri.fromFile(archivo("""{"formato":1,"masterizados":["Rhino"""")))
        regla.waitUntil(10_000) { regla.onAllNodes(hasText("No se importó nada", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(DatosUsuario(puntosExtra = 700), datos())
    }

    @Test
    fun `exportar, borrar e importar deja todo igual`() {
        esperarPuntos("0 puntos en total")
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
        esperarPuntos("0 puntos en total")
        val objetos = (regla.activity.modelo.estado.value as EstadoApp.Listo).catalogo.objetos
        val intent = MainActivity.intent(regla.activity, objetos.first { it.nombre == "Kuva Bramma" }.id)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(regla.activity, intent)
        }
        esperar("Rango 0 de 40")
        regla.onNodeWithText("Kuva Bramma").assertIsDisplayed()
        tocarIcono("Volver")
        esperarPuntos("0 puntos en total")
        regla.activityRule.scenario.recreate()
        esperarPuntos("0 puntos en total")
    }

    @Test
    fun `el avance se muestra en porcentaje y los puntos al tocarlo`() {
        esperar("Rango de maestría")
        regla.activity.modelo.cambiarPuntosExtra(2_250_000 + 147_499)
        regla.waitUntil(10_000) { regla.onAllNodes(contiene("Rango 30 + 99 % para Legendario 1")).fetchSemanticsNodes().isNotEmpty() }
        regla.onAllNodes(contiene("2.397.499 puntos")).assertCountEquals(0)
        esperarPuntos("2.397.499 puntos en total")
        regla.onNodeWithText("Ocultar los puntos").assertDoesNotExist()
        regla.onNode(contiene("Rango 30 + 99 %")).performClick()
        regla.waitUntil(10_000) { regla.onAllNodes(contiene("2.397.499 puntos")).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun `los filtros se combinan, cuentan y se recuerdan`() {
        tocar("Faltan")
        tocar("Tipo")
        esperar("Cuerpo a cuerpo")
        val warframes = (regla.activity.modelo.estado.value as EstadoApp.Listo).catalogo.objetos
            .count { TipoEquipo.de(it) == TipoEquipo.WARFRAMES && it.obtenible }
        regla.onNode(isToggleable() and contiene("Warframes")).assert(contiene("$warframes")).performClick().assertIsOn()
        regla.onNode(isToggleable() and contiene("Modulares")).performClick().assertIsOn()
        regla.onNodeWithText("Quitar este filtro").assertIsDisplayed()
        val filtro = regla.activity.modelo.filtros.value.getValue(ListaFiltrable.FALTAN)
        assertEquals(setOf(TipoEquipo.WARFRAMES, TipoEquipo.MODULARES), filtro.tipos)
        regla.onNodeWithText("Tipo: 2").assertExists()

        regla.runOnUiThread { regla.activity.modelo.filtrar(ListaFiltrable.FALTAN, filtro.copy(zonas = setOf("Fobos"))) }
        regla.waitUntil(10_000) { regla.onAllNodes(hasText("Ash")).fetchSemanticsNodes().isEmpty() }
        regla.onNodeWithText("Mag").assertIsDisplayed()

        // Otra lista no cambia, y la selección sigue al abrir la app de nuevo.
        val deNuevo = FiltrosGuardados(regla.activity).leer()
        assertEquals(FiltroLista(filtro.tipos, setOf("Fobos")), deNuevo[ListaFiltrable.FALTAN])
        assertEquals(FiltroLista(), deNuevo[ListaFiltrable.PIEZAS])
    }

    @Test
    fun `listos y piezas se filtran por tipo y ubicacion`() {
        esperar("Rango de maestría")
        val modelo = regla.activity.modelo
        modelo.cambiarTengo(objeto("Rhino"), true)
        modelo.cambiarTengo(objeto("Lex"), true)
        val aklex = objeto("Aklex")
        modelo.cambiarPieza(aklex, aklex.piezas.single { it.nombre == "Plano" }, 1)
        esperarDatos { it.progresos.size == 3 }

        regla.runOnUiThread { modelo.filtrar(ListaFiltrable.LISTOS, FiltroLista(zonas = setOf("Venus"))) }
        tocar("Listos")
        esperar("Rhino")
        regla.onAllNodes(hasText("Lex")).assertCountEquals(0)
        regla.runOnUiThread { modelo.filtrar(ListaFiltrable.LISTOS, FiltroLista(setOf(TipoEquipo.MODULARES))) }
        esperar("Nada coincide con estos filtros.")

        // Lo que falta de Aklex no está en el Mercado: el plano ya lo tengo.
        regla.runOnUiThread { modelo.filtrar(ListaFiltrable.PIEZAS, FiltroLista(zonas = setOf("Mercado"))) }
        tocar("Piezas")
        esperar("Nada coincide con estos filtros.")
        regla.onNodeWithText("Mercado").assertIsDisplayed()
    }

    @Test
    fun `desde resumen a una zona, marcar una pieza avisa lo que queda y se deshace`() {
        esperar("Dónde farmear")
        val zonas = (regla.activity.modelo.estado.value as EstadoApp.Listo).zonas
        val (mercado, dojo) = zonas.filter { it.seccion == SeccionZona.COMPRAR }
        val mejores = zonas.take(3)
        assertTrue(mercado !in mejores && dojo !in mejores)
        for (zona in mejores) regla.onNodeWithText("${zona.nombre}: ${zona.objetos.size} objetos pendientes").performScrollTo().assertIsDisplayed()
        regla.onNodeWithText("También puedes comprar: ${mercado.objetos.size} objetos en Mercado").performScrollTo().assertIsDisplayed()
        regla.onNodeWithText("También puedes investigar: ${dojo.objetos.size} objetos en Dojo del clan").performScrollTo().assertIsDisplayed()
        regla.onAllNodes(contiene("Mercado: ")).assertCountEquals(0)
        regla.onNodeWithText("Ver todas las zonas").performScrollTo().performClick()
        esperar("Farmear")
        val lista = hasScrollToNodeAction()
        regla.onNode(lista).performScrollToNode(hasText("Comprar o investigar"))
        regla.onNode(lista).performScrollToNode(hasText("Mercado"))
        regla.onNode(lista).performScrollToNode(hasText("No se pueden ir a buscar ahora: bóveda y eventos"))
        regla.onNode(lista).performScrollToNode(hasText("Venus"))
        regla.onNodeWithText("Venus").performClick()

        val venus = zonas.single { it.nombre == "Venus" }
        val (rhino, piezas) = venus.objetos.single { it.objeto.nombre == "Rhino" }
        // Deja Rhino a una pieza de completarse.
        val (ultima, otras) = rhino.piezas.partition { it == piezas.last().pieza }
        for (pieza in otras) regla.activity.modelo.cambiarPieza(rhino, pieza, pieza.cantidad)
        esperarDatos { it.progreso(rhino.id).piezas.size == otras.size }
        regla.onNode(lista).performScrollToNode(hasText("Rhino"))
        regla.onNode(hasText("Rhino") and hasText("Última pieza")).assertIsDisplayed()
        regla.onNode(isToggleable() and contiene(ultima.single().nombre) and contiene("Fossa")).performClick()
        val quedan = venus.objetos.size - 1
        regla.waitUntil(10_000) {
            regla.onAllNodes(contiene("En Venus te quedan $quedan objetos pendientes")).fetchSemanticsNodes().isNotEmpty()
        }
        regla.onAllNodes(hasText("Rhino")).assertCountEquals(0)
        regla.onNodeWithText("Deshacer").performClick()
        regla.waitUntil(10_000) { regla.onAllNodes(hasText("Rhino") and hasText("Última pieza")).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `sin nada que comprar ni investigar, resumen no lo menciona`() {
        esperar("Dónde farmear")
        val zonas = (regla.activity.modelo.estado.value as EstadoApp.Listo).zonas
        for (item in zonas.single { it.nombre == "Mercado" }.objetos) regla.activity.modelo.masterizar(item.objeto)
        regla.waitUntil(20_000) { regla.onAllNodes(contiene("También puedes comprar")).fetchSemanticsNodes().isEmpty() }
        regla.onNode(contiene("También puedes investigar")).performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "es-rCL-w320dp-h534dp-xhdpi", fontScale = 2f)
    fun `con letra grande y pantalla chica caben las pestañas y el menu de filtros`() {
        esperar("Rango de maestría")
        for (nombre in listOf("Resumen", "Listos", "Piezas", "Faltan", "Farmear")) {
            val medidas = mutableListOf<TextLayoutResult>()
            regla.onNode(hasText(nombre) and hasAnyAncestor(isSelectable()), useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(medidas) }
            assertFalse("$nombre se corta", medidas.single().isLineEllipsized(0))
        }
        tocar("Faltan")
        tocar("Tipo")
        regla.onNode(isToggleable() and contiene("Archwing y Necramechs")).performScrollTo().assertIsDisplayed()
        regla.onNode(isToggleable() and contiene("Modulares")).performScrollTo().performClick().assertIsOn()
    }

    @Test
    fun `las reliquias se juntan y se separan por era al abrirlas`() {
        tocar("Farmear")
        esperar("Enemigos y jefes")
        val reliquias = (regla.activity.modelo.estado.value as EstadoApp.Listo).zonas.single { it.nombre == "Reliquias" }
        regla.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Reliquias"))
        regla.onNodeWithText("Reliquias").performClick()
        for (era in reliquias.partes) {
            regla.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("${era.nombre} (${era.objetos.size})"))
        }
        assertTrue(reliquias.partes.size > 1)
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
        val id = runBlocking { app.objetos().first { it.nombre == "Kuva Bramma" }.id }
        ActivityScenario.launch<MainActivity>(MainActivity.intent(app, id)).use {
            regla.waitUntil(10_000) { regla.onAllNodes(hasText("Rango 0 de 40")).fetchSemanticsNodes().isNotEmpty() }
            regla.onNodeWithContentDescription("Volver").performClick()
            regla.waitUntil(10_000) { regla.onAllNodes(hasText("Toca para ver los puntos exactos")).fetchSemanticsNodes().isNotEmpty() }
        }
    }
}
