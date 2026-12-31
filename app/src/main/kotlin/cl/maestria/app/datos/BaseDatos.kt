package cl.maestria.app.datos

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert

@Entity(tableName = "progreso")
data class ProgresoFila(
    @PrimaryKey val objetoId: String,
    val tengo: Boolean,
    val rango: Int,
)

/** La pieza se guarda por id de objeto y nombre, no por posición: así un catálogo nuevo no mezcla el progreso. */
@Entity(tableName = "pieza", primaryKeys = ["objetoId", "nombre"])
data class PiezaFila(
    val objetoId: String,
    val nombre: String,
    val cantidad: Int,
)

/** Tabla de una sola fila. */
@Entity(tableName = "ajustes")
data class AjustesFila(
    @PrimaryKey val id: Int = 1,
    val puntosExtra: Long,
)

/** Una acción que se puede deshacer. [cambio] es un `Cambio` del núcleo en JSON. */
@Entity(tableName = "historial")
data class HistorialFila(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val descripcion: String,
    val cambio: String,
)

@Dao
interface MaestriaDao {
    @Query("SELECT * FROM progreso")
    suspend fun progresos(): List<ProgresoFila>

    @Query("SELECT * FROM pieza")
    suspend fun piezas(): List<PiezaFila>

    @Query("SELECT * FROM ajustes WHERE id = 1")
    suspend fun ajustes(): AjustesFila?

    @Query("SELECT * FROM historial ORDER BY id DESC LIMIT 1")
    suspend fun ultimoCambio(): HistorialFila?

    @Upsert
    suspend fun guardar(progreso: ProgresoFila)

    @Upsert
    suspend fun guardar(ajustes: AjustesFila)

    @Insert
    suspend fun insertar(piezas: List<PiezaFila>)

    @Query("DELETE FROM progreso WHERE objetoId = :objetoId")
    suspend fun borrarProgreso(objetoId: String)

    @Query("DELETE FROM pieza WHERE objetoId = :objetoId")
    suspend fun borrarPiezas(objetoId: String)

    @Insert
    suspend fun insertar(cambio: HistorialFila): Long

    @Query("DELETE FROM historial WHERE id = :id")
    suspend fun borrarCambio(id: Long)

    @Query("DELETE FROM historial WHERE id <= :ultimo - :cuantos")
    suspend fun recortarHistorial(ultimo: Long, cuantos: Int)
}

@Database(
    entities = [ProgresoFila::class, PiezaFila::class, AjustesFila::class, HistorialFila::class],
    version = 1,
)
abstract class BaseDatos : RoomDatabase() {
    abstract fun dao(): MaestriaDao
}
