package cl.maestria.app

import android.content.res.Resources
import cl.maestria.nucleo.legendario
import java.text.NumberFormat
import java.util.Locale

private val chileno = Locale.forLanguageTag("es-CL")

/** Número con separador de miles chileno, sin importar el idioma del teléfono. */
fun formatear(numero: Number): String = NumberFormat.getIntegerInstance(chileno).format(numero)

/** "Rango 30" o "Legendario 1". */
fun Resources.nombreRango(rango: Int): String =
    legendario(rango)?.let { getString(R.string.legendario_nombre, it) } ?: getString(R.string.rango_nombre, rango)

/** "Rango 30 + 76 % para Legendario 1". */
fun Resources.textoAvance(rango: Int, porcentaje: Int): String =
    getString(R.string.avance, nombreRango(rango), porcentaje, nombreSiguiente(rango))

/** El rango que viene, para usarlo dentro de una frase: "rango 13" o "Legendario 1". */
fun Resources.nombreSiguiente(rango: Int): String =
    if (legendario(rango + 1) != null) nombreRango(rango + 1) else getString(R.string.rango_en_frase, rango + 1)
