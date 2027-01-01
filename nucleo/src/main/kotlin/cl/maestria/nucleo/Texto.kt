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
    "https://wiki.warframe.com/w/" + URLEncoder.encode(paginaWiki(objeto.nombre).replace(' ', '_'), "UTF-8")

private const val SUFIJO_AMP = " (amp)"

/** El catálogo agrega "(amp)" a los prismas; en la wiki cada uno tiene su página con otro nombre. */
private fun paginaWiki(nombre: String): String {
    if (!nombre.endsWith(SUFIJO_AMP)) return nombre
    val base = nombre.removeSuffix(SUFIJO_AMP)
    return if (base == "Mote") "Mote Amp" else "$base Prism"
}
