package cl.maestria.app.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import cl.maestria.app.ObjetoConProgreso
import cl.maestria.app.R
import cl.maestria.app.formatear
import cl.maestria.nucleo.DONDE_WIKI
import cl.maestria.nucleo.Estado
import cl.maestria.nucleo.Objeto
import cl.maestria.nucleo.ParaUnir
import cl.maestria.nucleo.Pieza
import cl.maestria.nucleo.cantidadDe
import cl.maestria.nucleo.esPropio
import cl.maestria.nucleo.puntosGanados
import cl.maestria.nucleo.puntosPendientes
import cl.maestria.nucleo.urlWiki

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PantallaDetalle(
    item: ObjetoConProgreso?,
    porId: Map<String, ObjetoConProgreso>,
    alAbrir: (String) -> Unit,
    alCambiarTengo: (Objeto, Boolean) -> Unit,
    alCambiarRango: (Objeto, Int) -> Unit,
    alMasterizar: (Objeto) -> Unit,
    alCambiarPieza: (Objeto, Pieza, Int) -> Unit,
    porUnir: ParaUnir?,
    alUnir: (ParaUnir) -> Unit,
    alQuitar: (Objeto) -> Unit,
) {
    if (item == null) return ListaVacia(stringResource(R.string.objeto_no_encontrado))
    val (objeto, progreso, estado) = item
    var editando by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(estado.nombre), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            val datos = listOfNotNull(
                stringResource(R.string.nuevo).takeIf { item.nuevo },
                objeto.grupo,
                stringResource(R.string.maestria_requerida, objeto.maestriaRequerida).takeIf { objeto.maestriaRequerida > 0 },
                stringResource(R.string.no_obtenible).takeIf { !objeto.obtenible },
            )
            Text(datos.joinToString(" · "), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (porUnir != null) TarjetaUnir(porUnir, alUnir)

        val tengo = progreso.tengo
        Row(
            Modifier.fillMaxWidth().toggleable(tengo, role = Role.Switch) { alCambiarTengo(objeto, it) }.heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.lo_tengo), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.vender_nota),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(tengo, onCheckedChange = null)
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(R.string.rango_de, progreso.rangoAlcanzado.coerceAtMost(objeto.rangoMax), objeto.rangoMax),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                if (estado == Estado.MASTERIZADO) {
                    stringResource(R.string.puntos, formatear(objeto.puntosGanados(progreso)))
                } else {
                    stringResource(R.string.puntos_pendientes, formatear(objeto.puntosPendientes(progreso)))
                },
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (estado != Estado.MASTERIZADO) {
                    Button({ alMasterizar(objeto) }) { Text(stringResource(R.string.marcar_masterizado)) }
                }
                OutlinedButton({ editando = true }) { Text(stringResource(R.string.cambiar_rango)) }
            }
        }

        val sinOrigen = objeto.piezas.any { it.donde == DONDE_WIKI }
        if (sinOrigen) EnlaceWiki(objeto, destacado = true)

        Column {
            Text(stringResource(R.string.piezas_titulo), style = MaterialTheme.typography.titleMedium)
            for (pieza in objeto.piezas) {
                FilaPieza(pieza, cantidadDe(pieza, progreso)) { alCambiarPieza(objeto, pieza, it) }
                val otra = pieza.objetoId?.let(porId::get)
                if (otra != null) {
                    TextButton({ alAbrir(otra.objeto.id) }, Modifier.padding(start = 36.dp)) {
                        Text(stringResource(R.string.ver_arma, otra.objeto.nombre) + " · " + stringResource(otra.estado.nombre))
                    }
                }
                HorizontalDivider()
            }
        }

        if (!sinOrigen) EnlaceWiki(objeto, destacado = false)
        if (objeto.esPropio) OutlinedButton({ alQuitar(objeto) }) { Text(stringResource(R.string.quitar_propio)) }
    }

    if (editando) {
        DialogoRango(objeto, progreso.rangoAlcanzado, { editando = false }) {
            editando = false
            alCambiarRango(objeto, it)
        }
    }
}

@Composable
fun TarjetaUnir(par: ParaUnir, alUnir: (ParaUnir) -> Unit) {
    Tarjeta(stringResource(R.string.unir_titulo, par.delCatalogo.nombre)) {
        Text(stringResource(R.string.unir_nota))
        Button({ alUnir(par) }) { Text(stringResource(R.string.unir)) }
    }
}

@Composable
fun FilaPieza(pieza: Pieza, cantidad: Int, donde: String = pieza.donde, alCambiar: (Int) -> Unit) {
    val completa = cantidad >= pieza.cantidad
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .weight(1f)
                .toggleable(completa, role = Role.Checkbox) { alCambiar(if (it) pieza.cantidad else 0) }
                .heightIn(min = 56.dp)
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(completa, onCheckedChange = null)
            Column {
                Text(conCantidad(pieza.nombre, pieza.cantidad))
                Text(donde, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (pieza.cantidad > 1) {
            BotonIcono(R.drawable.ic_menos, stringResource(R.string.bajar_uno), activo = cantidad > 0) { alCambiar(cantidad - 1) }
            Text(stringResource(R.string.cantidad_de, cantidad, pieza.cantidad))
            BotonIcono(R.drawable.ic_mas, stringResource(R.string.subir_uno), activo = !completa) { alCambiar(cantidad + 1) }
        }
    }
}

@Composable
fun EnlaceWiki(objeto: Objeto, destacado: Boolean) {
    val contexto = LocalContext.current
    val sinNavegador = stringResource(R.string.sin_navegador)
    val abrir = {
        try {
            contexto.startActivity(Intent(Intent.ACTION_VIEW, urlWiki(objeto).toUri()))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(contexto, sinNavegador, Toast.LENGTH_SHORT).show()
        }
    }
    if (destacado) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.wiki_nota))
            Button(abrir, Modifier.fillMaxWidth()) { Text(stringResource(R.string.ver_en_wiki)) }
        }
    } else {
        OutlinedButton(abrir) { Text(stringResource(R.string.ver_en_wiki)) }
    }
}
