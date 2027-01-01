package cl.maestria.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.WorkManager
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import cl.maestria.app.datos.CatalogoLocal
import cl.maestria.nucleo.CatalogoInvalido
import cl.maestria.nucleo.DatosUsuario
import cl.maestria.nucleo.Objeto
import cl.maestria.nucleo.Progreso
import java.io.File
import java.net.ServerSocket
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

const val ID_NUEVO = "/prueba/Zeta"

fun String.conVersion(numero: Int) = replaceFirst(Regex("\"version\": ?\\d+"), "\"version\": $numero")

/** El catálogo con un arma nueva que se consigue en un lugar que antes no existía. */
fun String.conObjetoNuevo(version: Int, nombre: String = "Zeta Prueba") = conVersion(version).replaceFirst(
    "\"objetos\": [",
    """"objetos": [{"id":"$ID_NUEVO","nombre":"$nombre","grupo":"Primarias","puntosPorRango":100,"rangoMax":30,
        "maestriaRequerida":0,"prime":false,"obtenible":true,"piezas":[
        {"nombre":"Plano","cantidad":1,"donde":"Cráter Uno, Zona Nueva",
         "lugares":[{"zona":"Zona Nueva","tipo":"mision","detalles":["Cráter Uno, Zona Nueva"]}]},
        {"nombre":"Cañón","cantidad":1,"donde":"Cetus","lugares":[{"zona":"Cetus","tipo":"vendedor","detalles":["Hok"]}]}]},""",
)

/** Actualiza el catálogo desde un servidor local y revisa que el progreso no cambie y que todo muestre lo nuevo. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w390dp-h1200dp-xhdpi")
class CatalogoNuevoTest {
    @get:Rule
    val regla = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<MaestriaApp>()
    private val incluido = app.assets.open("catalogo.json").bufferedReader().use { it.readText() }
    private val version = runBlocking { app.catalogo.actual()!!.catalogo.version }
    private val servidor = ServerSocket(0)

    @Volatile
    private var respuesta = "200 OK" to ByteArray(0)

    @Before
    fun iniciar() {
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        app.direccionCatalogo = "http://127.0.0.1:${servidor.localPort}/catalogo.json"
        thread(isDaemon = true) {
            while (!servidor.isClosed) {
                runCatching {
                    servidor.accept().use { cliente ->
                        val entrada = cliente.getInputStream().bufferedReader()
                        while (entrada.readLine().isNotEmpty()) Unit
                        val (estado, cuerpo) = respuesta
                        val salida = cliente.getOutputStream()
                        salida.write("HTTP/1.1 $estado\r\nContent-Length: ${cuerpo.size}\r\nConnection: close\r\n\r\n".encodeToByteArray())
                        salida.write(cuerpo)
                        salida.flush()
                    }
                }
            }
        }
    }

    @After
    fun cerrar() = servidor.close()

    private fun conVersion(numero: Int) = incluido.conVersion(numero)

    private fun ampliado(nombre: String = "Zeta Prueba") = incluido.conObjetoNuevo(version + 1, nombre)

    private fun servir(texto: String, estado: String = "200 OK") {
        respuesta = estado to texto.encodeToByteArray()
    }

    private fun objeto(nombre: String): Objeto = runBlocking { app.objetos().first { it.nombre == nombre } }

    private fun datos() = runBlocking { app.repositorio.leer().datos }

    private fun actualizar() = runBlocking { app.actualizarCatalogo() }

    private fun cargar(): DatosUsuario {
        val aklex = objeto("Aklex")
        val cargados = DatosUsuario(
            mapOf(
                objeto("Rhino").id to Progreso(tengo = true, rangoAlcanzado = 12),
                objeto("Braton Prime").id to Progreso(tengo = false, rangoAlcanzado = 30),
                aklex.id to Progreso(piezas = mapOf(aklex.piezas.first().nombre to 1)),
                objeto("Chroma").id to Progreso(piezas = mapOf("Neurópticas de Volt" to 1)),
            ),
            puntosExtra = 777,
        )
        runBlocking { app.repositorio.modificar("carga") { cargados } }
        return cargados
    }

    private fun esperar(texto: String) = regla.waitUntil("aparece \"$texto\"", 10_000) {
        regla.onAllNodesWithText(texto, substring = true).fetchSemanticsNodes().isNotEmpty()
    }

    private fun tocar(texto: String) {
        esperar(texto)
        regla.onNodeWithText(texto).performClick()
    }

    private fun abrirAjustes() {
        esperar("Rango de maestría")
        regla.onNodeWithContentDescription("Ajustes").performClick()
        esperar("Actualizar ahora")
    }

    @Test
    fun `actualizar desde Ajustes muestra lo nuevo en todas partes y no toca el progreso`() {
        val antes = cargar()
        servir(ampliado())
        ActivityScenario.launch<MainActivity>(MainActivity.intent(app)).use { escenario ->
            abrirAjustes()
            regla.onNodeWithText("Actualizar ahora").performScrollTo().performClick()
            esperar("Catálogo actualizado a la versión ${version + 1}: 1 objeto nuevo.")
            esperar("Versión ${version + 1}")
            assertEquals(antes, datos())

            // Resumen lo avisa.
            regla.onNodeWithContentDescription("Volver").performClick()
            esperar("1 objeto nuevo en el catálogo")
            regla.onNodeWithText("Zeta Prueba").performScrollTo().assertIsDisplayed()

            // Farmear muestra la zona nueva.
            tocar("Farmear")
            esperar("Enemigos y jefes")
            regla.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Zona Nueva"))
            regla.onNodeWithText("Zona Nueva").performClick()
            esperar("Cráter Uno, Zona Nueva")
            regla.onNodeWithContentDescription("Volver").performClick()

            // El filtro por ubicación la ofrece, y la fila dice "Nuevo".
            tocar("Faltan")
            tocar("Ubicación")
            regla.onNode(isToggleable() and hasText("Zona Nueva")).performScrollTo().performClick()
            esperar("Primarias (1)")
            esperar("Zeta Prueba  Nuevo")

            // La marca se quita a pedido, y el objeto queda.
            escenario.onActivity { it.modelo.marcarVistos() }
            regla.waitUntil(10_000) { regla.onAllNodesWithText("Zeta Prueba  Nuevo").fetchSemanticsNodes().isEmpty() }
            regla.onNodeWithText("Zeta Prueba").assertIsDisplayed()
        }
        assertEquals(antes, datos())
    }

    @Test
    fun `el buscador ya abierto encuentra el objeto y el lugar nuevos`() {
        servir(ampliado())
        ActivityScenario.launch<BuscadorActivity>(BuscadorActivity.intent(app)).use {
            esperar("Escribe el nombre")
            regla.onNode(hasSetTextAction()).performTextReplacement("zona nueva")
            esperar("Nada coincide con esta búsqueda.")
            assertEquals(ResultadoCatalogo.Actualizado(version + 1, 1), actualizar())
            esperar("Zeta Prueba")
            esperar("Cráter Uno, Zona Nueva")
        }
    }

    @Test
    fun `rechaza lo danado, lo antiguo y lo incompleto, y sigue con el anterior`() {
        val antes = cargar()
        fun rechazado() = assertTrue("${actualizar()}", actualizar() is ResultadoCatalogo.Rechazado)
        servir(ampliado().dropLast(5_000))
        rechazado()
        servir("<html></html>")
        rechazado()
        servir(conVersion(version - 1))
        rechazado()
        servir(ampliado().replace("\"lugares\"", "\"perdido\""))
        rechazado()
        servir(incluido)
        assertEquals(ResultadoCatalogo.AlDia, actualizar())
        servir("nada", "404 Not Found")
        assertEquals(ResultadoCatalogo.SinConexion, actualizar())
        servir(" ".repeat(6 * 1024 * 1024))
        assertEquals(ResultadoCatalogo.SinConexion, actualizar())
        servidor.close()
        assertEquals(ResultadoCatalogo.SinConexion, actualizar())

        assertEquals(version, runBlocking { app.catalogo.actual()!!.catalogo.version })
        assertEquals(emptyList<String>(), app.filesDir.list().orEmpty().filter { it.startsWith("catalogo") })
        assertEquals(antes, datos())
    }

    @Test
    fun `sin conexion la app abre y avisa al intentar actualizar`() {
        servidor.close()
        ActivityScenario.launch<MainActivity>(MainActivity.intent(app)).use {
            abrirAjustes()
            regla.onNodeWithText("Actualizar ahora").performScrollTo().performClick()
            esperar("No se pudo descargar el catálogo. Sigues usando el que tenías.")
            esperar("Versión $version")
        }
    }

    @Test
    fun `el descargado sigue al reiniciar y uno roto o mas viejo que el de la APK no se usa`() = runBlocking {
        servir(ampliado())
        actualizar()
        val reabierto = CatalogoLocal(app).actual()!!
        assertEquals(version + 1, reabierto.catalogo.version)
        assertEquals(setOf(ID_NUEVO), reabierto.nuevos)

        val archivo = File(app.filesDir, "catalogo.json")
        archivo.writeText(ampliado().take(10_000))
        assertEquals(version, CatalogoLocal(app).actual()!!.catalogo.version)
        archivo.writeText(conVersion(version - 1))
        val deLaApk = CatalogoLocal(app)
        assertEquals(version, deLaApk.actual()!!.catalogo.version)
        // Y desde ahí se puede volver a actualizar.
        assertEquals(1, deLaApk.actualizar(ampliado()))
        assertNull(deLaApk.actualizar(ampliado()))
        assertThrows(CatalogoInvalido::class.java) { runBlocking { deLaApk.actualizar(incluido) } }
        Unit
    }

    @Test
    fun `la revision semanal queda programada una sola vez y pide conexion`() {
        RevisionSemanal.programar(app)
        RevisionSemanal.programar(app)
        val trabajo = WorkManager.getInstance(app).getWorkInfosForUniqueWork(RevisionSemanal.NOMBRE).get().single()
        assertEquals(NetworkType.CONNECTED, trabajo.constraints.requiredNetworkType)
        assertEquals(TimeUnit.DAYS.toMillis(7), trabajo.periodicityInfo!!.repeatIntervalMillis)

        fun correr() = runBlocking { TestListenableWorkerBuilder<RevisionSemanal>(app).build().doWork() }
        servir("nada", "500 Error")
        assertEquals(ListenableWorker.Result.retry(), correr())
        servir(ampliado())
        assertEquals(ListenableWorker.Result.success(), correr())
        assertEquals(version + 1, runBlocking { app.catalogo.actual()!!.catalogo.version })
        assertTrue(BuildConfig.DIRECCION_CATALOGO, BuildConfig.DIRECCION_CATALOGO.matches(Regex("https://raw\\.githubusercontent\\.com/[\\w.-]+/[\\w.-]+/main/catalogo\\.json")))
    }

    @Test
    fun `un objeto agregado a mano se une con el del catalogo cuando llega`() {
        ActivityScenario.launch<MainActivity>(MainActivity.intent(app)).use { escenario ->
            abrirAjustes()
            regla.onNodeWithText("Agregar un objeto a mano").performScrollTo().performClick()
            esperar("Puntos por rango")
            val nombre = hasSetTextAction() and hasText("Nombre")
            regla.onNode(nombre).performTextReplacement("rhino")
            esperar("Ya existe un objeto con ese nombre")
            regla.onNode(nombre).performTextReplacement("Zeta Prueba")
            regla.waitUntil(10_000) { regla.onAllNodesWithText("Ya existe un objeto con ese nombre").fetchSemanticsNodes().isEmpty() }
            regla.onNodeWithText("Agregar").performScrollTo().performClick()
            esperar("Zeta Prueba: agregado a mano")
            val propio = datos().propios.values.single()
            escenario.onActivity { it.modelo.cambiarRango(propio, 30) }
            regla.waitUntil(10_000) { datos().progreso(propio.id).rangoAlcanzado == 30 }

            servir(ampliado("ZETA Prueba"))
            actualizar()
            regla.onNodeWithContentDescription("Volver").performClick()
            esperar("ZETA Prueba ya está en el catálogo")
            regla.onNodeWithText("Unir").performScrollTo().performClick()
            esperar("ZETA Prueba: unido con el del catálogo")
            assertEquals(DatosUsuario(mapOf(ID_NUEVO to Progreso(rangoAlcanzado = 30))), datos())
            regla.onNode(hasContentDescription("Deshacer")).performClick()
            regla.waitUntil(10_000) { datos().propios.values.singleOrNull() == propio }
        }
    }

    @Test
    fun `la base de la version anterior se abre con todos sus datos`() {
        // La crea con el esquema 1 tal como quedó guardado al publicarlo.
        val esquema = Json.parseToJsonElement(File("schemas/cl.maestria.app.datos.BaseDatos/1.json").readText()).jsonObject.getValue("database").jsonObject
        val ordenes = esquema.getValue("entities").jsonArray.map { it.jsonObject }.map {
            it.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", it.getValue("tableName").jsonPrimitive.content)
        } + esquema.getValue("setupQueries").jsonArray.map { it.jsonPrimitive.content }
        val creador = object : SupportSQLiteOpenHelper.Callback(1) {
            override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = ordenes.forEach(db::execSQL)
            override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        FrameworkSQLiteOpenHelperFactory()
            .create(SupportSQLiteOpenHelper.Configuration.builder(app).name("maestria.db").callback(creador).build())
            .use { ayudante ->
                val db = ayudante.writableDatabase
                db.execSQL("INSERT INTO progreso VALUES ('/a', 1, 12), ('/b', 0, 30)")
                db.execSQL("INSERT INTO pieza VALUES ('/a', 'Neurópticas de Volt', 1)")
                db.execSQL("INSERT INTO ajustes VALUES (1, 55)")
                // Un cambio escrito por la versión anterior, que no conocía los objetos agregados a mano.
                db.execSQL("INSERT INTO historial VALUES (1, 'viejo', '{\"progresos\":{\"/b\":null},\"puntosExtra\":5}')")
            }

        val a = Progreso(true, 12, mapOf("Neurópticas de Volt" to 1))
        assertEquals(DatosUsuario(mapOf("/a" to a, "/b" to Progreso(false, 30)), 55), datos())
        runBlocking { app.repositorio.deshacer(1) }
        assertEquals(DatosUsuario(mapOf("/a" to a), 5), datos())
    }
}
