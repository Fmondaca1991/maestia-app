package cl.maestria.app

import java.text.NumberFormat
import java.util.Locale

private val chileno = Locale.forLanguageTag("es-CL")

/** Número con separador de miles chileno, sin importar el idioma del teléfono. */
fun formatear(numero: Number): String = NumberFormat.getIntegerInstance(chileno).format(numero)
