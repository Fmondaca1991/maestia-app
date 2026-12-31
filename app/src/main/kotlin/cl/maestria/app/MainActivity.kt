package cl.maestria.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.maestria.app.ui.AppMaestria
import cl.maestria.app.ui.TemaMaestria

class MainActivity : ComponentActivity() {
    // Fábrica explícita: la de AndroidX retiene la primera Application, y en las pruebas hay una por caso.
    val modelo: MaestriaViewModel by viewModels {
        viewModelFactory { initializer { MaestriaViewModel(application) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Al girar el teléfono o volver desde Recientes llega el mismo intent, que ya se atendió.
        val desdeRecientes = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !desdeRecientes) atender(intent)
        enableEdgeToEdge()
        setContent { TemaMaestria { AppMaestria(modelo) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        atender(intent)
    }

    private fun atender(intent: Intent) {
        intent.getStringExtra(EXTRA_OBJETO)?.let(modelo::pedirDetalle)
    }

    companion object {
        private const val EXTRA_OBJETO = "cl.maestria.app.OBJETO"

        /** Abre la app, y si viene [objetoId], en el detalle de ese objeto. */
        fun intent(contexto: Context, objetoId: String? = null): Intent =
            Intent(contexto, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .apply {
                    if (objetoId != null) {
                        // La dirección distingue un objeto de otro: Android ignora los extras al comparar intents.
                        data = Uri.fromParts("maestria", objetoId, null)
                        putExtra(EXTRA_OBJETO, objetoId)
                    }
                }
    }
}
