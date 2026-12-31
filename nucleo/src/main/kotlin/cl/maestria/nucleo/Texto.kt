package cl.maestria.nucleo

import java.net.URLEncoder
import java.text.Normalizer
import java.util.Locale

private val tildes = Regex("\\p{Mn}+")
private val espacios = Regex("\\s+")

/** Deja el texto listo para comparar: sin tildes, en minúsculas y sin espacios de más. */
fun normalizar(texto: String): String =
    Normalizer.normalize(texto, Normalizer.Form.NFD)
        .replace(tildes, "")
        .lowercase(Locale.ROOT)
        .trim()
        .replace(espacios, " ")

/** Valor de [Pieza.donde] cuando el catálogo no sabe dónde se consigue. */
const val DONDE_WIKI = "Ver en la wiki"

fun urlWiki(objeto: Objeto): String =
    "https://wiki.warframe.com/w/" + URLEncoder.encode(objeto.nombre.replace(' ', '_'), "UTF-8")
