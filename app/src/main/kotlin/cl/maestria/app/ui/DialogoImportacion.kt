package cl.maestria.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import cl.maestria.app.EstadoApp
import cl.maestria.app.R
import cl.maestria.app.formatear
import cl.maestria.nucleo.Importacion
import cl.maestria.nucleo.ModoImportacion
import cl.maestria.nucleo.aplicar
import cl.maestria.nucleo.etiquetaRango

/** Muestra qué se reconoció y cómo quedaría todo, antes de guardar nada. */
@Composable
fun DialogoImportacion(
    importacion: Importacion,
    estado: EstadoApp.Listo,
    alConfirmar: (ModoImportacion) -> Unit,
    alCancelar: () -> Unit,
) {
    var modo by rememberSaveable { mutableStateOf(ModoImportacion.COMBINAR) }
    val resultado = remember(importacion, modo, estado) { importacion.aplicar(estado.datos, modo, estado.catalogo.objetos) }
    // Un archivo en que no se reconoció nada no debe poder borrar el progreso.
    val sirve = importacion.progresos.isNotEmpty() || importacion.noReconocidos.isEmpty()

    AlertDialog(
        onDismissRequest = alCancelar,
        title = { Text(stringResource(R.string.importar_titulo)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(pluralStringResource(R.plurals.reconocidos, importacion.reconocidos, importacion.reconocidos))
                if (importacion.fueraDeCatalogo > 0) {
                    Text(pluralStringResource(R.plurals.fuera_de_catalogo, importacion.fueraDeCatalogo, importacion.fueraDeCatalogo))
                }
                val desconocidos = importacion.noReconocidos
                if (desconocidos.isNotEmpty()) {
                    Text(
                        pluralStringResource(R.plurals.no_reconocidos, desconocidos.size, desconocidos.size),
                        color = MaterialTheme.colorScheme.error,
                    )
                    Text(desconocidos.joinToString("\n"), Modifier.padding(start = 8.dp))
                }
                Column(Modifier.selectableGroup()) {
                    Opcion(modo == ModoImportacion.COMBINAR, R.string.combinar, R.string.combinar_nota) { modo = ModoImportacion.COMBINAR }
                    Opcion(modo == ModoImportacion.REEMPLAZAR, R.string.reemplazar, R.string.reemplazar_nota) {
                        modo = ModoImportacion.REEMPLAZAR
                    }
                }
                if (resultado.totalDescartado) {
                    Text(stringResource(R.string.total_descartado), color = MaterialTheme.colorScheme.error)
                }
                Text(
                    stringResource(R.string.rango_resultante, etiquetaRango(resultado.resumen.rango)),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    stringResource(
                        R.string.detalle_resultante,
                        formatear(resultado.resumen.puntos),
                        formatear(resultado.datos.puntosExtra),
                    ),
                )
            }
        },
        confirmButton = { TextButton({ alConfirmar(modo) }, enabled = sirve) { Text(stringResource(R.string.aplicar)) } },
        dismissButton = { TextButton(alCancelar) { Text(stringResource(R.string.cancelar)) } },
    )
}

@Composable
private fun Opcion(elegida: Boolean, titulo: Int, nota: Int, alElegir: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(elegida, role = Role.RadioButton, onClick = alElegir).heightIn(min = 48.dp).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(elegida, onClick = null)
        Column {
            Text(stringResource(titulo), color = MaterialTheme.colorScheme.onSurface)
            Text(stringResource(nota), style = MaterialTheme.typography.bodySmall)
        }
    }
}
