package cl.maestria.nucleo

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

@Serializable
data class Catalogo(
    val version: Int,
    val fecha: String,
    val fuente: String,
    val objetos: List<Objeto>,
)

/** [id] es la única clave válida para guardar progreso: ni el nombre ni la posición sirven. */
@Serializable
data class Objeto(
    val id: String,
    val nombre: String,
    val grupo: String,
    val puntosPorRango: Int,
    val rangoMax: Int,
    val maestriaRequerida: Int,
    val prime: Boolean,
    val obtenible: Boolean,
    val piezas: List<Pieza>,
)

/**
 * [nombre] identifica a la pieza dentro de su objeto, así que ahí no se puede repetir.
 * [donde] es el resumen para mostrar; [lugares], todas las zonas, y queda vacía si no se sabe.
 * [objetoId] apunta a otro objeto del catálogo cuando la pieza es un arma completa.
 */
@Serializable
data class Pieza(
    val nombre: String,
    val cantidad: Int,
    val donde: String,
    val lugares: List<Lugar> = emptyList(),
    val objetoId: String? = null,
)

class CatalogoInvalido(mensaje: String, causa: Throwable? = null) : Exception(mensaje, causa)

// Un catálogo futuro puede traer campos o tipos de lugar que esta versión de la app todavía no conoce.
private val json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
}

/** Lee un catálogo completo o lanza [CatalogoInvalido]; nunca devuelve uno a medias. */
fun leerCatalogo(texto: String): Catalogo {
    val catalogo = try {
        json.decodeFromString<Catalogo>(texto)
    } catch (e: SerializationException) {
        throw CatalogoInvalido("El catálogo no se puede leer completo", e)
    }
    if (catalogo.version < 1) throw CatalogoInvalido("Versión de catálogo inválida: ${catalogo.version}")
    if (catalogo.objetos.isEmpty()) throw CatalogoInvalido("El catálogo no trae objetos")

    val vistos = HashSet<String>()
    for (objeto in catalogo.objetos) {
        if (objeto.id.isBlank() || objeto.nombre.isBlank()) throw CatalogoInvalido("Hay un objeto sin id o sin nombre")
        if (!vistos.add(objeto.id)) throw CatalogoInvalido("Id repetido: ${objeto.id}")
        if (objeto.puntosPorRango <= 0 || objeto.rangoMax <= 0) {
            throw CatalogoInvalido("Puntos o rango máximo inválidos en ${objeto.nombre}")
        }
        if (objeto.piezas.any { it.cantidad <= 0 }) throw CatalogoInvalido("Cantidad inválida en ${objeto.nombre}")
        if (objeto.piezas.any { pieza -> pieza.lugares.any { it.zona.isBlank() } }) {
            throw CatalogoInvalido("Hay un lugar sin zona en ${objeto.nombre}")
        }
        if (objeto.piezas.distinctBy { normalizar(it.nombre) }.size != objeto.piezas.size) {
            throw CatalogoInvalido("Piezas con el mismo nombre en ${objeto.nombre}")
        }
    }
    return catalogo
}
