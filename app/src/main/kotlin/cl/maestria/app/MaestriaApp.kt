package cl.maestria.app

import android.app.Application
import androidx.room.Room
import cl.maestria.app.datos.BaseDatos
import cl.maestria.app.datos.Repositorio

class MaestriaApp : Application() {
    // Sin migración destructiva: si falta una migración es preferible un error a borrar los datos.
    private val base by lazy { Room.databaseBuilder(this, BaseDatos::class.java, "maestria.db").build() }

    val repositorio by lazy { Repositorio(base) }
}
