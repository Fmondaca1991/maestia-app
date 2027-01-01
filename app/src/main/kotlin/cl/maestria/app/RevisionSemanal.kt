package cl.maestria.app

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

private const val INTENTOS = 3

/** Busca un catálogo nuevo una vez por semana, solo cuando hay conexión. */
class RevisionSemanal(contexto: Context, parametros: WorkerParameters) : CoroutineWorker(contexto, parametros) {
    override suspend fun doWork(): Result {
        val resultado = (applicationContext as MaestriaApp).actualizarCatalogo()
        // Un catálogo rechazado no mejora reintentando: se revisa de nuevo la próxima semana.
        return if (resultado == ResultadoCatalogo.SinConexion && runAttemptCount < INTENTOS) Result.retry() else Result.success()
    }

    companion object {
        const val NOMBRE = "revision-semanal"

        fun programar(contexto: Context) {
            val semanal = PeriodicWorkRequestBuilder<RevisionSemanal>(7, TimeUnit.DAYS)
                .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
                .build()
            WorkManager.getInstance(contexto).enqueueUniquePeriodicWork(NOMBRE, ExistingPeriodicWorkPolicy.KEEP, semanal)
        }
    }
}
