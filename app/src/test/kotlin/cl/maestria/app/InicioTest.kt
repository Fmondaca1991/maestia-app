package cl.maestria.app

import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import cl.maestria.nucleo.CatalogoInvalido
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Abre la app completa, con el catálogo que va dentro de la APK. */
@RunWith(RobolectricTestRunner::class)
class InstalacionNuevaTest {
    @get:Rule
    val regla = createAndroidComposeRule<MainActivity>()

    @Test
    fun `una instalacion nueva muestra rango 0`() {
        regla.waitUntil(10_000) {
            regla.onAllNodes(hasText("0")).fetchSemanticsNodes().isNotEmpty()
        }
        regla.onNodeWithText("0").assertIsDisplayed()
        regla.onNodeWithText("Faltan 2.500 puntos para el rango 1").assertIsDisplayed()
    }
}

@RunWith(RobolectricTestRunner::class)
class CatalogoDanadoTest {
    @get:Rule
    val regla = createAndroidComposeRule<MainActivity>()

    @Test
    fun `un catalogo danado muestra un aviso y no cierra la app`() {
        regla.runOnUiThread {
            regla.activity.setContent { PantallaInicio(cargar = { throw CatalogoInvalido("dañado") }) }
        }
        regla.onNodeWithText("No se pudo leer el catálogo incluido en la app.").assertIsDisplayed()
    }
}
