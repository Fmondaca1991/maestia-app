package cl.maestria.app

import android.app.Activity
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Intent
import android.os.Parcel
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.RemoteViews
import android.widget.TextView
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import cl.maestria.app.widget.BuscadorWidget
import cl.maestria.app.widget.FILAS_MAXIMAS
import cl.maestria.app.widget.PorSubirWidget
import cl.maestria.app.widget.PorSubirWidgetReceiver
import cl.maestria.app.widget.RangoWidget
import cl.maestria.app.widget.RangoWidgetReceiver
import cl.maestria.nucleo.DatosUsuario
import cl.maestria.nucleo.Objeto
import cl.maestria.nucleo.Progreso
import cl.maestria.nucleo.calcularResumen
import cl.maestria.nucleo.etiquetaRango
import cl.maestria.nucleo.legendario
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/** Genera los widgets reales y los muestra en un AppWidgetHostView, igual que el launcher. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "xhdpi")
class WidgetTest {
    private val app = ApplicationProvider.getApplicationContext<MaestriaApp>()

    /** Glance actualiza los widgets con WorkManager, que Robolectric no inicia. */
    @Before
    fun iniciarWorkManager() = WorkManagerTestInitHelper.initializeTestWorkManager(app)
    private val grande = DpSize(340.dp, 330.dp)

    private fun objetos(): List<Objeto> = runBlocking { app.objetos() }

    private fun objeto(nombre: String) = objetos().first { it.nombre == nombre }

    /** Los objetos por subir son los de nombre e id más largos: el peor caso para el tamaño del mensaje. */
    private fun cargar(masterizados: Int, porSubir: Int) = runBlocking {
        val largos = objetos().sortedByDescending { it.nombre.length + it.id.length }
        app.repositorio.modificar("carga") {
            val pendientes = largos.take(porSubir).associate { it.id to Progreso(tengo = true, rangoAlcanzado = 3) }
            val listos = largos.drop(porSubir).take(masterizados).associate { it.id to Progreso(true, it.rangoMax) }
            DatosUsuario(pendientes + listos)
        }
    }

    private fun mostrar(widget: GlanceAppWidget, tamano: DpSize, id: GlanceId? = null): FrameLayout {
        val vistas = runBlocking {
            if (id == null) {
                widget.compose(app, size = tamano)
            } else {
                val propio = getAppWidgetState(app, PreferencesGlanceStateDefinition, id)
                widget.compose(app, id = id, size = tamano, state = propio)
            }
        }
        val actividad = Robolectric.buildActivity(Activity::class.java).setup().get()
        val anfitrion = AppWidgetHostView(actividad)
        actividad.setContentView(anfitrion)
        // Robolectric simula updateAppWidget sin pasar el contenedor, y Android lo exige para conectar la lista.
        anfitrion.addView(vistas.apply(actividad, anfitrion))
        val densidad = app.resources.displayMetrics.density
        val ancho = (tamano.width.value * densidad).toInt()
        val alto = (tamano.height.value * densidad).toInt()
        repeat(3) {
            anfitrion.measure(
                View.MeasureSpec.makeMeasureSpec(ancho, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(alto, View.MeasureSpec.EXACTLY),
            )
            anfitrion.layout(0, 0, ancho, alto)
            ShadowLooper.idleMainLooper()
        }
        return anfitrion
    }

    private fun vistas(raiz: View): List<View> =
        listOf(raiz) + if (raiz is ViewGroup) (0 until raiz.childCount).flatMap { vistas(raiz.getChildAt(it)) } else emptyList()

    private fun textos(raiz: View) = vistas(raiz).filterIsInstance<TextView>().map { it.text.toString() }

    private fun peso(vistas: RemoteViews): Int {
        val paquete = Parcel.obtain()
        vistas.writeToParcel(paquete, 0)
        return paquete.dataSize().also { paquete.recycle() }
    }

    /** Agrega un widget a una pantalla de inicio simulada y devuelve su número. */
    private fun agregar(receptor: GlanceAppWidgetReceiver): Int {
        val componente = ComponentName(app, receptor.javaClass)
        val numero = siguiente++
        shadowOf(AppWidgetManager.getInstance(app)).addBoundWidget(numero, AppWidgetProviderInfo().apply { provider = componente })
        // Directo al receptor: Robolectric entrega una difusión dirigida a uno a todos los que atienden esa acción.
        receptor.onReceive(
            app,
            Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(numero)),
        )
        ShadowLooper.idleMainLooper()
        return numero
    }

    private fun idDe(numero: Int): GlanceId = GlanceAppWidgetManager(app).getGlanceIdBy(numero)

    private fun enInicio(numero: Int): List<String> =
        shadowOf(AppWidgetManager.getInstance(app)).getViewFor(numero)?.let(::textos).orEmpty()

    private fun esperarEnInicio(numero: Int, texto: String) {
        val limite = System.currentTimeMillis() + 15_000
        while (texto !in enInicio(numero)) {
            assertTrue("no apareció $texto: ${enInicio(numero)}", System.currentTimeMillis() < limite)
            // Glance dibuja con el reloj de cuadros, que aquí solo avanza a mano.
            ShadowLooper.idleMainLooper(20, TimeUnit.MILLISECONDS)
            Thread.sleep(20)
        }
    }

    private suspend fun masterizar(id: GlanceId, objeto: Objeto) =
        PorSubirWidget.Masterizar().onAction(app, id, actionParametersOf(PorSubirWidget.Masterizar.OBJETO to objeto.id))

    private suspend fun deshacer(id: GlanceId, cambio: Long) =
        PorSubirWidget.Deshacer().onAction(app, id, actionParametersOf(PorSubirWidget.Deshacer.CAMBIO to cambio))

    private fun porSubir() = runBlocking { calcularResumen(objetos(), app.repositorio.leer().datos.progresos, 0) }.porSubir

    @Test
    fun `mi rango parte en 0`() {
        val textos = textos(mostrar(RangoWidget(), DpSize(300.dp, 130.dp)))
        assertEquals(listOf("Rango", "0", "+ 0 % para rango 1", "Falta 1 arma de 3.000", "Subiendo todo: 0"), textos)
    }

    @Test
    fun `mi rango muestra lo pedido en cada tamano`() {
        cargar(masterizados = 600, porSubir = 45)
        val resumen = runBlocking { calcularResumen(objetos(), app.repositorio.leer().datos.progresos, 0) }
        val rango = etiquetaRango(resumen.rango)
        val proyectado = "Subiendo todo: ${etiquetaRango(resumen.rangoProyectado)}"

        val minimo = mostrar(RangoWidget(), DpSize(130.dp, 50.dp))
        assertEquals(listOf(rango, "+ ${resumen.porcentaje} %"), textos(minimo))
        assertEquals(1, vistas(minimo).count { it is ProgressBar })

        for (tamano in listOf(DpSize(260.dp, 50.dp), DpSize(130.dp, 100.dp), DpSize(130.dp, 200.dp), DpSize(300.dp, 110.dp))) {
            val vista = mostrar(RangoWidget(), tamano)
            val textos = textos(vista)
            val avance = if (tamano.width > 200.dp) {
                "${legendario(resumen.rango) ?: resumen.rango}" in textos && textos.any { it.startsWith("+ ${resumen.porcentaje} % para ") }
            } else {
                rango in textos && "+ ${resumen.porcentaje} %" in textos
            }
            assertTrue("$tamano: $textos", avance)
            assertTrue("$tamano: $textos", textos.none { "puntos" in it })
            assertEquals("$tamano", tamano.height > 90.dp, textos.any { "objeto" in it })
            assertEquals("$tamano", tamano.height > 100.dp, proyectado in textos)
            val barra = vistas(vista).filterIsInstance<ProgressBar>().single()
            assertEquals((resumen.avance * 1000).toInt(), barra.progress)
            assertEquals((resumen.avanceProyectado * 1000).toInt(), barra.secondaryProgress)
        }
    }

    @Test
    fun `por subir ordena por puntos y cada copia filtra su grupo`() {
        cargar(masterizados = 600, porSubir = 45)
        val lista = porSubir()
        val grupo = lista.groupBy { it.objeto.grupo }.maxBy { it.value.size }.key
        val todos = agregar(PorSubirWidgetReceiver())
        val filtrado = agregar(PorSubirWidgetReceiver())
        runBlocking { PorSubirWidget.elegirGrupo(app, idDe(filtrado), grupo) }

        fun revisar(numero: Int, titulo: String, esperados: List<String>) {
            val textos = textos(mostrar(PorSubirWidget(), grande, idDe(numero)))
            assertEquals("$titulo (${esperados.size})", textos.first())
            val visibles = textos.filter { texto -> lista.any { it.objeto.nombre == texto } }
            assertTrue("solo se ven $visibles", visibles.size >= minOf(5, esperados.size))
            assertEquals(esperados.take(visibles.size), visibles)
        }
        revisar(todos, "Por subir", lista.map { it.objeto.nombre })
        revisar(filtrado, grupo, lista.filter { it.objeto.grupo == grupo }.map { it.objeto.nombre })
        assertEquals(lista.sortedByDescending { it.puntosPendientes }.map { it.puntosPendientes }, lista.map { it.puntosPendientes })
    }

    @Test
    fun `la lista cabe en el mensaje al launcher`() {
        val tope = 400 * 1024
        cargar(masterizados = 600, porSubir = 45)
        val con45 = peso(runBlocking { PorSubirWidget().compose(app) })
        assertTrue("con 45 pesa $con45", con45 in 100_000..tope)

        cargar(masterizados = 100, porSubir = FILAS_MAXIMAS + 200)
        val conMuchos = peso(runBlocking { PorSubirWidget().compose(app) })
        assertTrue("con muchos pesa $conMuchos", conMuchos <= tope)
    }

    @Test
    fun `masterizar desde el widget y deshacer`() = runBlocking {
        cargar(masterizados = 600, porSubir = 45)
        val antes = app.repositorio.leer().datos
        val id = idDe(agregar(PorSubirWidgetReceiver()))
        val otra = idDe(agregar(PorSubirWidgetReceiver()))
        val primero = porSubir().first().objeto
        val aviso = "${primero.nombre}: masterizado"
        fun textos(id: GlanceId) = textos(mostrar(PorSubirWidget(), grande, id))
        assertFalse("no debe ofrecer deshacer la carga, que no se hizo aquí", "Deshacer" in textos(id))

        masterizar(id, primero)
        assertEquals(primero.rangoMax, app.repositorio.leer().datos.progreso(primero.id).rangoAlcanzado)
        textos(id).let {
            assertTrue("$it", aviso in it && "Deshacer" in it)
            assertFalse("ya no está por subir", primero.nombre in it)
        }
        textos(otra).let { assertTrue("$it", "Deshacer" !in it && primero.nombre !in it) }

        // Un segundo toque sobre la misma fila no cambia nada y conserva el Deshacer.
        masterizar(id, primero)
        val cambio = app.repositorio.leer().ultimoCambio!!
        assertEquals(aviso, cambio.descripcion)
        assertTrue("Deshacer" in textos(id))

        deshacer(id, cambio.id)
        assertEquals(antes, app.repositorio.leer().datos)
        textos(id).let { assertTrue("$it", primero.nombre in it && "Deshacer" !in it) }
    }

    @Test
    fun `no ofrece deshacer un cambio posterior hecho en la app`() = runBlocking {
        val id = idDe(agregar(PorSubirWidgetReceiver()))
        val rhino = objeto("Rhino")
        app.repositorio.modificar("tengo") { it.con(rhino.id, Progreso(tengo = true)) }
        masterizar(id, rhino)
        val delWidget = app.repositorio.leer().ultimoCambio!!
        app.repositorio.modificar("en la app") { it.copy(puntosExtra = 500) }

        assertFalse("Deshacer" in textos(mostrar(PorSubirWidget(), grande, id)))
        // Aunque el toque llegue tarde, no pisa el cambio de la app.
        deshacer(id, delWidget.id)
        assertEquals(500L, app.repositorio.leer().datos.puntosExtra)
        assertEquals(30, app.repositorio.leer().datos.progreso(rhino.id).rangoAlcanzado)
    }

    @Test
    fun `los widgets de la pantalla de inicio siguen los cambios de la app y de otro widget`() {
        val rhino = objeto("Rhino")
        val rango = agregar(RangoWidgetReceiver())
        val lista = agregar(PorSubirWidgetReceiver())
        esperarEnInicio(rango, "0")
        esperarEnInicio(lista, "Por subir (0)")

        runBlocking { app.repositorio.modificar("tengo") { it.con(rhino.id, Progreso(tengo = true)) } }
        esperarEnInicio(lista, "Por subir (1)")
        runBlocking { masterizar(idDe(lista), rhino) }
        esperarEnInicio(rango, "1")
        esperarEnInicio(lista, "Deshacer")
        runBlocking { deshacer(idDe(lista), app.repositorio.leer().ultimoCambio!!.id) }
        esperarEnInicio(rango, "0")
        esperarEnInicio(lista, "Por subir (1)")
    }

    @Test
    fun `los widgets del inicio muestran solos lo que trae un catalogo nuevo`() {
        // Un respaldo puede traer un objeto que este catálogo todavía no conoce.
        val guardados = DatosUsuario(mapOf(ID_NUEVO to Progreso(tengo = true, rangoAlcanzado = 29)))
        runBlocking { app.repositorio.modificar("carga") { guardados } }
        val rango = agregar(RangoWidgetReceiver())
        val lista = agregar(PorSubirWidgetReceiver())
        esperarEnInicio(rango, "0")
        esperarEnInicio(lista, "Por subir (0)")

        val incluido = app.assets.open("catalogo.json").bufferedReader().use { it.readText() }
        runBlocking { app.catalogo.actualizar(incluido.conObjetoNuevo(app.catalogo.actual()!!.catalogo.version + 1)) }
        esperarEnInicio(rango, "1")
        esperarEnInicio(lista, "Por subir (1)")
        assertEquals(guardados, runBlocking { app.repositorio.leer().datos })
    }

    @Test
    fun `la barra del buscador abre el buscador`() {
        val vista = mostrar(BuscadorWidget(), DpSize(300.dp, 60.dp))
        assertEquals(listOf("Busca objeto, pieza o lugar"), textos(vista))
        vistas(vista).first { it.hasOnClickListeners() }.performClick()
        ShadowLooper.idleMainLooper()
        assertEquals(BuscadorActivity::class.java.name, shadowOf(app).nextStartedActivity.component!!.className)
    }

    private companion object {
        var siguiente = 100
    }
}
