package cl.maestria.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import cl.maestria.app.R
import cl.maestria.nucleo.Objeto
import cl.maestria.nucleo.normalizar

/** Datos de un objeto que todavía no viene en el catálogo. */
data class DatosPropio(val nombre: String, val grupo: String, val puntosPorRango: Int, val rangoMax: Int)

@Composable
fun PantallaAgregar(objetos: List<Objeto>, alAgregar: (DatosPropio) -> Unit) {
    val grupos = remember(objetos) { objetos.map { it.grupo }.distinct() }
    var nombre by rememberSaveable { mutableStateOf("") }
    var grupo by rememberSaveable { mutableStateOf(grupos.first()) }
    var puntos by rememberSaveable { mutableIntStateOf(100) }
    var rango by rememberSaveable { mutableIntStateOf(30) }
    val repetido = remember(nombre, objetos) { objetos.any { normalizar(it.nombre) == normalizar(nombre) } }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.agregar_nota))
        OutlinedTextField(
            value = nombre,
            onValueChange = { nombre = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.nombre)) },
            isError = repetido,
            supportingText = { if (repetido) Text(stringResource(R.string.nombre_repetido)) },
            singleLine = true,
        )
        Opciones(stringResource(R.string.grupo), grupos.map { it to it }, grupo) { grupo = it }
        Opciones(
            stringResource(R.string.puntos_por_rango),
            listOf(100 to stringResource(R.string.puntos_arma), 200 to stringResource(R.string.puntos_warframe)),
            puntos,
        ) { puntos = it }
        Opciones(stringResource(R.string.rango_maximo), listOf(30, 40).map { it to it.toString() }, rango) { rango = it }
        Button({ alAgregar(DatosPropio(nombre, grupo, puntos, rango)) }, enabled = nombre.isNotBlank() && !repetido) {
            Text(stringResource(R.string.agregar))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Opciones(titulo: String, opciones: List<Pair<T, String>>, elegida: T, alElegir: (T) -> Unit) {
    Column {
        Text(titulo, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((valor, texto) in opciones) FilterChip(valor == elegida, { alElegir(valor) }, { Text(texto) })
        }
    }
}
