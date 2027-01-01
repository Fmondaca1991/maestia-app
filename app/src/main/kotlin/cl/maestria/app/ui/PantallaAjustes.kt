package cl.maestria.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cl.maestria.app.BuildConfig
import cl.maestria.app.EstadoApp
import cl.maestria.app.R
import cl.maestria.app.formatear
import cl.maestria.nucleo.PUNTOS_EXTRA_MAX
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PantallaAjustes(
    estado: EstadoApp.Listo,
    actualizando: Boolean,
    alGuardarPuntos: (Long) -> Unit,
    alImportar: (Uri) -> Unit,
    alExportar: (Uri) -> Unit,
    alActualizar: () -> Unit,
    alAgregar: () -> Unit,
) {
    val abrir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(alImportar) }
    val crear = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(alExportar) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        PuntosExtra(estado.datos.puntosExtra, alGuardarPuntos)
        Tarjeta(stringResource(R.string.respaldo_titulo)) {
            Text(stringResource(R.string.respaldo_nota))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Algunos gestores de archivos no reconocen los .json, por eso se aceptan todos los tipos.
                Button({ abrir.launch(arrayOf("*/*")) }) { Text(stringResource(R.string.importar)) }
                OutlinedButton({ crear.launch("respaldo-maestria-${LocalDate.now()}.json") }) {
                    Text(stringResource(R.string.exportar))
                }
            }
        }
        Tarjeta(stringResource(R.string.catalogo_titulo)) {
            val cantidad = estado.catalogo.objetos.size
            Text(stringResource(R.string.catalogo_version, estado.catalogo.version, estado.catalogo.fecha))
            Text(pluralStringResource(R.plurals.objetos_en_catalogo, cantidad, formatear(cantidad)))
            Text(stringResource(R.string.catalogo_nota))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(alActualizar, enabled = !actualizando) {
                    Text(stringResource(if (actualizando) R.string.actualizando else R.string.actualizar_ahora))
                }
                OutlinedButton(alAgregar) { Text(stringResource(R.string.agregar_a_mano)) }
            }
        }
        Tarjeta(stringResource(R.string.app_titulo)) { Text(BuildConfig.VERSION_NAME) }
    }
}

@Composable
private fun PuntosExtra(actuales: Long, alGuardar: (Long) -> Unit) {
    // Al cambiar el valor guardado (por ejemplo, al deshacer o importar) el campo parte de nuevo.
    var texto by rememberSaveable(actuales) { mutableStateOf(actuales.toString()) }
    val valor = texto.toLongOrNull()?.takeIf { it in 0..PUNTOS_EXTRA_MAX }
    val foco = LocalFocusManager.current
    Tarjeta(stringResource(R.string.puntos_extra)) {
        Text(stringResource(R.string.puntos_extra_nota))
        OutlinedTextField(
            value = texto,
            onValueChange = { nuevo -> texto = nuevo.filter { it in '0'..'9' } },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.puntos_extra)) },
            isError = valor == null,
            supportingText = {
                if (valor == null) Text(stringResource(R.string.puntos_extra_error, formatear(PUNTOS_EXTRA_MAX)))
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        Button(
            onClick = {
                foco.clearFocus()
                valor?.let(alGuardar)
            },
            enabled = valor != null && valor != actuales,
        ) { Text(stringResource(R.string.guardar)) }
    }
}
