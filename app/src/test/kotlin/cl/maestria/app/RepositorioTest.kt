package cl.maestria.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import cl.maestria.app.datos.BaseDatos
import cl.maestria.app.datos.Repositorio
import cl.maestria.nucleo.DatosUsuario
import cl.maestria.nucleo.Progreso
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RepositorioTest {
    private val ejemplo = DatosUsuario(
        mapOf(
            "/chroma" to Progreso(tengo = true, rangoAlcanzado = 12, piezas = mapOf("Neurópticas" to 1, "Neurópticas de Volt" to 1)),
            "/rhino" to Progreso(rangoAlcanzado = 30),
        ),
        puntosExtra = 500,
    )

    private fun abrir(): BaseDatos =
        Room.databaseBuilder(ApplicationProvider.getApplicationContext<Context>(), BaseDatos::class.java, "prueba.db").build()

    @Test
    fun `los datos y el historial sobreviven al cerrar la app`() = runBlocking {
        val primera = abrir()
        assertEquals(DatosUsuario(), Repositorio(primera).leer().datos)
        Repositorio(primera).modificar("carga") { ejemplo }
        primera.close()

        val segunda = abrir()
        val repositorio = Repositorio(segunda)
        assertEquals(ejemplo, repositorio.leer().datos)
        repositorio.deshacer(repositorio.leer().ultimoCambio!!.id)
        assertEquals(DatosUsuario(), repositorio.leer().datos)
        segunda.close()
    }

    @Test
    fun `deshace varios cambios en orden y solo el ultimo`() = runBlocking {
        val base = abrir()
        val repositorio = Repositorio(base)
        val primero = repositorio.modificar("uno") { ejemplo }!!
        val segundo = repositorio.modificar("dos") { it.con("/rhino", Progreso()).copy(puntosExtra = 9) }!!

        assertNull("no debe deshacer un cambio que ya no es el último", repositorio.deshacer(primero.id))
        assertEquals(9L, repositorio.leer().datos.puntosExtra)
        assertNotNull(repositorio.deshacer(segundo.id))
        assertEquals(ejemplo, repositorio.leer().datos)
        assertNotNull(repositorio.deshacer(primero.id))
        assertEquals(DatosUsuario(), repositorio.leer().datos)
        assertNull(repositorio.leer().ultimoCambio)
        base.close()
    }

    @Test
    fun `si un cambio falla los datos quedan como estaban`() = runBlocking {
        val base = abrir()
        val repositorio = Repositorio(base)
        repositorio.modificar("carga") { ejemplo }
        // Falla a mitad de la escritura: el primer objeto se alcanza a guardar y el segundo no.
        base.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER falla BEFORE INSERT ON progreso WHEN NEW.objetoId = '/malo' BEGIN SELECT RAISE(ABORT, 'falla'); END",
        )
        val error = runCatching {
            repositorio.modificar("importación") { DatosUsuario(linkedMapOf("/bueno" to Progreso(true), "/malo" to Progreso(true)), 7) }
        }.exceptionOrNull()

        assertNotNull(error)
        assertEquals(ejemplo, repositorio.leer().datos)
        assertEquals("carga", repositorio.leer().ultimoCambio?.descripcion)
        base.close()
    }

    @Test
    fun `un cambio sin efecto no queda en el historial`() = runBlocking {
        val base = abrir()
        assertNull(Repositorio(base).modificar("nada") { it })
        assertNull(Repositorio(base).leer().ultimoCambio)
        base.close()
    }
}
