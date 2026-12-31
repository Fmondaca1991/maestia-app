package cl.maestria.app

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
        enableEdgeToEdge()
        setContent { TemaMaestria { AppMaestria(modelo) } }
    }
}
