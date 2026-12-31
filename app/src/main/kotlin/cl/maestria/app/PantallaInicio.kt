package cl.maestria.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cl.maestria.nucleo.Catalogo
import cl.maestria.nucleo.CatalogoInvalido
import cl.maestria.nucleo.calcularResumen
import cl.maestria.nucleo.etiquetaRango
import java.io.IOException
import java.text.NumberFormat
import java.util.Locale

private sealed interface Carga {
    data object Cargando : Carga
    data object Fallo : Carga
    data class Lista(val catalogo: Catalogo) : Carga
}

private val formatoChileno = Locale.forLanguageTag("es-CL")

private fun formatear(numero: Number): String = NumberFormat.getIntegerInstance(formatoChileno).format(numero)

/** Pantalla provisoria de la etapa 1. La etapa 2 la reemplaza por el Resumen con datos guardados. */
@Composable
fun PantallaInicio(cargar: suspend () -> Catalogo) {
    val carga by produceState<Carga>(Carga.Cargando) {
        value = try {
            Carga.Lista(cargar())
        } catch (_: CatalogoInvalido) {
            Carga.Fallo
        } catch (_: IOException) {
            Carga.Fallo
        }
    }
    Scaffold { margen ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(margen)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        ) {
            when (val actual = carga) {
                Carga.Cargando -> Text(stringResource(R.string.cargando_catalogo))
                Carga.Fallo -> Text(
                    stringResource(R.string.error_catalogo),
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
                is Carga.Lista -> Rango(actual.catalogo)
            }
        }
    }
}

@Composable
private fun Rango(catalogo: Catalogo) {
    val resumen = calcularResumen(catalogo.objetos, progresos = emptyMap(), puntosExtra = 0)
    val cantidad = catalogo.objetos.size
    val tenue = MaterialTheme.colorScheme.onSurfaceVariant

    Text(stringResource(R.string.rango_de_maestria), style = MaterialTheme.typography.titleMedium)
    Text(
        etiquetaRango(resumen.rango),
        style = MaterialTheme.typography.displayLarge,
        color = MaterialTheme.colorScheme.primary,
    )
    Text(stringResource(R.string.puntos_totales, formatear(resumen.puntos)))
    Text(
        stringResource(
            R.string.puntos_para_siguiente,
            formatear(resumen.puntosParaSiguiente),
            etiquetaRango(resumen.rango + 1),
        ),
        textAlign = TextAlign.Center,
    )
    Text(
        pluralStringResource(R.plurals.objetos_en_catalogo, cantidad, formatear(cantidad)),
        style = MaterialTheme.typography.bodySmall,
        color = tenue,
    )
}
