package cl.maestria.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.maestria.app.ui.PantallaBuscador
import cl.maestria.app.ui.TemaMaestria

/** Buscador rápido. Va en una tarea propia, para que Atrás vuelva a la pantalla de inicio y no a la app. */
class BuscadorActivity : ComponentActivity() {
    private val modelo: MaestriaViewModel by viewModels {
        viewModelFactory { initializer { MaestriaViewModel(application) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { TemaMaestria { PantallaBuscador(modelo, alVolver = ::finish) } }
    }

    companion object {
        /** Cada toque en la barra parte con una búsqueda nueva. */
        fun intent(contexto: Context): Intent =
            Intent(contexto, BuscadorActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
}
