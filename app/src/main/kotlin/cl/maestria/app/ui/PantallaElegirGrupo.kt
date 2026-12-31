package cl.maestria.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import cl.maestria.app.R

/** @property cantidades objetos por subir de cada grupo del catálogo. */
data class GruposPorSubir(val cantidades: Map<String, Int>, val actual: String?)

/** Tocar un grupo lo elige y termina; null es "Todos". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaElegirGrupo(grupos: GruposPorSubir?, alElegir: (String?) -> Unit) {
    Scaffold(topBar = { TopAppBar({ Text(stringResource(R.string.elegir_grupo)) }) }) { margen ->
        if (grupos == null) return@Scaffold
        LazyColumn(Modifier.fillMaxSize().padding(margen)) {
            items(listOf<String?>(null) + grupos.cantidades.keys) { grupo ->
                val cantidad = if (grupo == null) grupos.cantidades.values.sum() else grupos.cantidades.getValue(grupo)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .selectable(grupo == grupos.actual, role = Role.RadioButton) { alElegir(grupo) }
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(grupo == grupos.actual, onClick = null)
                    Text(grupo ?: stringResource(R.string.grupo_todos), Modifier.weight(1f))
                    Text(
                        pluralStringResource(R.plurals.cantidad_por_subir, cantidad, cantidad),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
