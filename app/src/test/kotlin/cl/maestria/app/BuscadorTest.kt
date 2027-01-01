package cl.maestria.app

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Intent
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import cl.maestria.app.widget.PorSubirWidget
import cl.maestria.app.widget.PorSubirWidgetReceiver
import cl.maestria.nucleo.DatosUsuario
import cl.maestria.nucleo.Progreso
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** El buscador rápido y la elección de grupo, con el catálogo de la APK y la base real. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w390dp-h1600dp-xhdpi")
class BuscadorTest {
    @get:Rule
    val regla = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<MaestriaApp>()

    /** Glance actualiza los widgets con WorkManager, que Robolectric no inicia. */
    @Before
    fun iniciarWorkManager() = WorkManagerTestInitHelper.initializeTestWorkManager(app)

    private fun datos() = runBlocking { app.repositorio.leer().datos }

    private fun objeto(nombre: String) = runBlocking { app.catalogo()!!.objetos.first { it.nombre == nombre } }

    private fun guardar(datos: DatosUsuario) = runBlocking { app.repositorio.modificar("carga") { datos } }

    private fun esperar(texto: String) = regla.waitUntil("aparece \"$texto\"", 10_000) {
        regla.onAllNodes(hasText(texto, substring = true)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun buscar(texto: String) = regla.onNode(hasSetTextAction()).performTextReplacement(texto)

    private fun ActivityScenario<out Activity>.termino(): Boolean {
        var termino = false
        onActivity { termino = it.isFinishing }
        return termino
    }

    private fun abrir(bloque: (ActivityScenario<BuscadorActivity>) -> Unit) =
        ActivityScenario.launch<BuscadorActivity>(BuscadorActivity.intent(app)).use(bloque)

    @Test
    fun `abre con el cursor listo y volver lo cierra`() = abrir {
        esperar("Escribe el nombre")
        regla.onNode(hasSetTextAction()).assertIsFocused()
        regla.onNodeWithContentDescription("Volver").performClick()
        assertTrue(it.termino())
    }

    @Test
    fun `marca piezas con cantidad, las deshace y ofrece lo tengo`() = abrir {
        val aklex = objeto("Aklex")
        val total = aklex.piezas.sumOf { it.cantidad }
        buscar("ÁKLEX")
        esperar("Falta · Piezas: 0/$total")
        regla.onNodeWithText("Aklex").performClick()
        esperar("Me faltan")

        // Lex x2 se marca de a uno.
        val doble = aklex.piezas.single { it.cantidad == 2 }
        regla.onNodeWithContentDescription("Subir uno").performClick()
        esperar("En piezas · Piezas: 1/$total")
        assertEquals(mapOf(doble.nombre to 1), datos().progreso(aklex.id).piezas)
        // El aviso llega después de guardar, cuando se sabe qué queda en la zona.
        esperar("Deshacer")
        regla.onNodeWithText("Deshacer").performClick()
        esperar("Falta · Piezas: 0/$total")
        assertEquals(DatosUsuario(), datos())

        for (pieza in aklex.piezas) {
            val texto = if (pieza.cantidad > 1) "${pieza.nombre} ×${pieza.cantidad}" else pieza.nombre
            regla.onNode(isToggleable() and hasText(texto)).performClick()
            regla.waitUntil(10_000) { datos().progreso(aklex.id).piezas[pieza.nombre] == pieza.cantidad }
        }
        esperar("Ya tienes todas las piezas.")
        regla.onNodeWithText("Marcar como «Lo tengo»").performClick()
        esperar("Listo para subir · Piezas: $total/$total")
        assertTrue(datos().progreso(aklex.id).tengo)
        regla.onNodeWithText("Ya tienes todas las piezas.").assertDoesNotExist()
    }

    @Test
    fun `por lugar muestra la pieza que falta de ahi`() = abrir {
        buscar("fossa venus")
        esperar("Fossa, Venus")
        regla.onAllNodes(hasText("Rhino") and hasText("Fossa, Venus", substring = true)).onFirst().assertExists()
        buscar("zzzz")
        esperar("Nada coincide con esta búsqueda.")
    }

    @Test
    fun `el buscador se filtra por tipo y ubicacion, y avisa lo que queda en la zona`() = abrir {
        buscar("rhino")
        esperar("Rhino Prime")
        regla.onNodeWithText("Ubicación").performClick()
        regla.onNode(isToggleable() and hasText("Venus")).performClick()
        regla.waitUntil(10_000) { regla.onAllNodes(hasText("Rhino Prime")).fetchSemanticsNodes().isEmpty() }
        regla.onNodeWithText("Rhino").performClick()
        esperar("Me faltan")
        regla.onNode(isToggleable() and hasText("Chasis")).performClick()
        esperar("En Venus te quedan")
    }

    @Test
    fun `vacio muestra lo mas cerca de completarse y sigue los cambios de afuera`() {
        val aklex = objeto("Aklex")
        guardar(DatosUsuario(mapOf(aklex.id to Progreso(piezas = mapOf(aklex.piezas.first().nombre to 1)))))
        abrir {
            esperar("Más cerca de completarse")
            esperar("En piezas · Piezas: 1/")
            guardar(datos().masterizar(aklex))
            esperar("Masterizado · Piezas: 1/")
        }
    }

    @Test
    fun `al agregar por subir se elige el grupo`() {
        val rhino = objeto("Rhino")
        guardar(DatosUsuario(mapOf(rhino.id to Progreso(tengo = true))))
        val numero = 7
        shadowOf(AppWidgetManager.getInstance(app)).addBoundWidget(
            numero,
            AppWidgetProviderInfo().apply { provider = ComponentName(app, PorSubirWidgetReceiver::class.java) },
        )
        val id = GlanceAppWidgetManager(app).getGlanceIdBy(numero)
        val intent = Intent(app, ElegirGrupoActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, numero)

        fun elegir(grupo: String) = ActivityScenario.launchActivityForResult<ElegirGrupoActivity>(intent).use {
            esperar(grupo)
            regla.onNodeWithText(grupo).performClick()
            regla.waitUntil(10_000) { it.termino() }
            assertEquals(Activity.RESULT_OK, it.result.resultCode)
            assertEquals(numero, it.result.resultData.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0))
        }
        elegir("Warframes")
        assertEquals("Warframes", runBlocking { PorSubirWidget.grupo(app, id) })
        elegir("Todos")
        assertNull(runBlocking { PorSubirWidget.grupo(app, id) })

        // Un widget que no es de esta app se rechaza.
        ActivityScenario.launchActivityForResult<ElegirGrupoActivity>(Intent(intent).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 99)).use {
            assertEquals(Activity.RESULT_CANCELED, it.result.resultCode)
        }
    }
}
