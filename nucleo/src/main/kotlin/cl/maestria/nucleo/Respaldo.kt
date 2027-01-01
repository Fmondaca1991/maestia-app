package cl.maestria.nucleo

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

private const val FORMATO = 1

/**
 * Archivo de carga inicial y de respaldo.
 *
 * Escrito a mano basta con los nombres. Un respaldo agrega el id y el campo "tengo",
 * que distingue lo vendido de lo que sigue en el inventario.
 */
@Serializable
private data class Archivo(
    val formato: Int,
    val puntosExtra: Long? = null,
    val puntosTotales: Long? = null,
    val masterizados: List<String> = emptyList(),
    val enProgreso: List<ObjetoArchivo> = emptyList(),
    val piezas: List<PiezasArchivo> = emptyList(),
    // Va solo si hay alguno, así un respaldo sin ellos también sirve en versiones anteriores.
    val propios: List<PropioArchivo>? = null,
)

@Serializable
private data class ObjetoArchivo(
    val id: String? = null,
    val nombre: String? = null,
    val rango: Int,
    val tengo: Boolean = true,
)

/** Objeto agregado a mano. */
@Serializable
private data class PropioArchivo(val id: String, val nombre: String, val grupo: String, val puntosPorRango: Int, val rangoMax: Int)

@Serializable
private data class PiezasArchivo(
    val id: String? = null,
    val nombre: String? = null,
    val tengo: List<PiezaArchivo>,
)

@Serializable
private data class PiezaArchivo(val pieza: String, val cantidad: Int = 1)

// Los campos desconocidos se rechazan: en un archivo escrito a mano suelen ser un error de tipeo.
@OptIn(ExperimentalSerializationApi::class)
private val json = Json {
    prettyPrint = true
    prettyPrintIndent = " "
    encodeDefaults = true
    explicitNulls = false
}

class RespaldoInvalido(mensaje: String, causa: Throwable? = null) : Exception(mensaje, causa)

enum class ModoImportacion {
    /** Conserva lo mejor de ambos lados: nunca baja un rango ni quita algo. */
    COMBINAR,

    /** Deja solo lo que trae el archivo. */
    REEMPLAZAR,
}

/**
 * Archivo ya leído y calzado con el catálogo, todavía sin aplicar.
 *
 * @property reconocidos objetos del catálogo que trae el archivo.
 * @property fueraDeCatalogo objetos con id que este catálogo no conoce. Se guardan igual para no perderlos.
 * @property noReconocidos nombres que no se pudieron calzar. No se importan.
 * @property propios objetos agregados a mano que trae el archivo.
 */
data class Importacion(
    val progresos: Map<String, Progreso>,
    val puntosExtra: Long?,
    val puntosTotales: Long?,
    val reconocidos: Int,
    val fueraDeCatalogo: Int,
    val noReconocidos: List<String>,
    val propios: Map<String, Objeto> = emptyMap(),
)

/** @property totalDescartado el archivo pedía un total menor que los puntos del equipo y no se usó. */
data class ResultadoImportacion(val datos: DatosUsuario, val resumen: Resumen, val totalDescartado: Boolean)

/** Lee [texto] completo o lanza [RespaldoInvalido]. */
fun leerRespaldo(texto: String, delCatalogo: List<Objeto>): Importacion {
    val archivo = decodificar(texto)
    for (puntos in listOfNotNull(archivo.puntosExtra, archivo.puntosTotales)) {
        if (puntos !in 0..PUNTOS_EXTRA_MAX) throw RespaldoInvalido("Puntos fuera de rango: $puntos")
    }

    val propios = archivo.propios.orEmpty().map(::leerPropio).associateBy { it.id }
    val objetos = (delCatalogo + propios.values).distinctBy { it.id }
    val buscador = Buscador(objetos)
    val progresos = mutableMapOf<String, Progreso>()
    val noReconocidos = mutableListOf<String>()
    fun agregar(id: String, progreso: Progreso) {
        progresos[id] = progresos[id]?.combinar(progreso) ?: progreso
    }

    for (nombre in archivo.masterizados) {
        val objeto = buscador.buscar(null, nombre)
        // El archivo no dice si todavía lo tengo, así que solo se anota la maestría.
        if (objeto != null) agregar(objeto.id, Progreso(rangoAlcanzado = objeto.rangoMax)) else noReconocidos += nombre
    }
    for (entrada in archivo.enProgreso) {
        val etiqueta = etiqueta(entrada.id, entrada.nombre)
        if (entrada.rango < 0) throw RespaldoInvalido("Rango negativo en $etiqueta")
        val id = buscador.buscar(entrada.id, entrada.nombre)?.id ?: entrada.id
        if (id != null) agregar(id, Progreso(entrada.tengo, entrada.rango)) else noReconocidos += etiqueta
    }
    for (entrada in archivo.piezas) {
        val etiqueta = etiqueta(entrada.id, entrada.nombre)
        if (entrada.tengo.any { it.cantidad < 0 }) throw RespaldoInvalido("Cantidad negativa en $etiqueta")
        val objeto = buscador.buscar(entrada.id, entrada.nombre)
        val id = objeto?.id ?: entrada.id
        if (id == null) {
            noReconocidos += etiqueta
            continue
        }
        for ((pieza, cantidad) in entrada.tengo) {
            val conocida = objeto?.piezas?.find { normalizar(it.nombre) == normalizar(pieza) }?.nombre
            // Con id viene de un respaldo: la pieza se guarda aunque este catálogo no la tenga.
            val nombre = conocida ?: pieza.takeIf { entrada.id != null }
            if (nombre == null) noReconocidos += "$etiqueta: $pieza" else agregar(id, Progreso(piezas = mapOf(nombre to cantidad)))
        }
    }

    val limpios = progresos.entries.fold(DatosUsuario()) { datos, (id, progreso) -> datos.con(id, progreso) }.progresos
    val conocidos = objetos.mapTo(HashSet()) { it.id }
    return Importacion(
        progresos = limpios,
        puntosExtra = archivo.puntosExtra,
        puntosTotales = archivo.puntosTotales,
        reconocidos = progresos.keys.count { it in conocidos },
        fueraDeCatalogo = progresos.keys.count { it !in conocidos },
        noReconocidos = noReconocidos.distinct(),
        propios = propios,
    )
}

/** Calcula cómo quedarían los datos. No guarda nada. */
fun Importacion.aplicar(actual: DatosUsuario, modo: ModoImportacion, objetos: List<Objeto>): ResultadoImportacion {
    val sinTotal = when (modo) {
        ModoImportacion.REEMPLAZAR -> DatosUsuario(progresos, puntosExtra ?: 0, propios)
        ModoImportacion.COMBINAR -> progresos.entries
            .fold(actual) { datos, (id, nuevo) -> datos.con(id, datos.progreso(id).combinar(nuevo)) }
            .copy(puntosExtra = maxOf(actual.puntosExtra, puntosExtra ?: 0), propios = propios + actual.propios)
    }
    val todos = objetos.conPropios(sinTotal)
    val delEquipo = calcularResumen(todos, sinTotal.progresos, puntosExtra = 0).puntos
    val extraSegunTotal = puntosTotales?.minus(delEquipo)
    val datos = if (extraSegunTotal != null && extraSegunTotal >= 0) sinTotal.copy(puntosExtra = extraSegunTotal) else sinTotal
    return ResultadoImportacion(
        datos = datos,
        resumen = calcularResumen(todos, datos.progresos, datos.puntosExtra),
        totalDescartado = extraSegunTotal != null && extraSegunTotal < 0,
    )
}

/** Respaldo completo: [leerRespaldo] con [ModoImportacion.REEMPLAZAR] devuelve exactamente [datos]. */
fun exportarRespaldo(datos: DatosUsuario, objetos: List<Objeto>): String {
    val nombres = objetos.conPropios(datos).associate { it.id to it.nombre }
    val ordenados = datos.progresos.entries.sortedWith(compareBy({ nombres[it.key] ?: "" }, { it.key }))
    return json.encodeToString(
        Archivo(
            formato = FORMATO,
            puntosExtra = datos.puntosExtra,
            enProgreso = ordenados
                .filter { (_, p) -> p.tengo || p.rangoAlcanzado > 0 }
                .map { (id, p) -> ObjetoArchivo(id, nombres[id], p.rangoAlcanzado, p.tengo) },
            piezas = ordenados
                .filter { (_, p) -> p.piezas.isNotEmpty() }
                .map { (id, p) -> PiezasArchivo(id, nombres[id], p.piezas.map { PiezaArchivo(it.key, it.value) }) },
            propios = datos.propios.values.sortedBy { it.id }
                .map { PropioArchivo(it.id, it.nombre, it.grupo, it.puntosPorRango, it.rangoMax) }
                .ifEmpty { null },
        ),
    )
}

private fun decodificar(texto: String): Archivo {
    try {
        val raiz = json.parseToJsonElement(texto.removePrefix("\uFEFF")) as? JsonObject
            ?: throw RespaldoInvalido("El archivo no es un respaldo de Maestría")
        val formato = raiz["formato"]?.jsonPrimitive?.intOrNull
            ?: throw RespaldoInvalido("Al archivo le falta el campo \"formato\"")
        if (formato != FORMATO) throw RespaldoInvalido("Formato $formato no compatible con esta versión de la app")
        return json.decodeFromJsonElement<Archivo>(raiz)
    } catch (e: IllegalArgumentException) { // incluye SerializationException
        val detalle = (e as? SerializationException)?.message?.lineSequence()?.firstOrNull().orEmpty()
        throw RespaldoInvalido("El archivo está dañado o tiene campos desconocidos. $detalle".trim(), e)
    }
}

private fun leerPropio(entrada: PropioArchivo): Objeto = try {
    objetoPropio(entrada.id, entrada.nombre, entrada.grupo, entrada.puntosPorRango, entrada.rangoMax)
} catch (e: IllegalArgumentException) {
    throw RespaldoInvalido("${e.message}: ${entrada.nombre}", e)
}

private fun etiqueta(id: String?, nombre: String?): String =
    nombre ?: id ?: throw RespaldoInvalido("Hay un objeto sin nombre ni id")

/** Lo mejor de los dos: nunca baja un rango ni quita algo. */
internal fun Progreso.combinar(otro: Progreso) = Progreso(
    tengo = tengo || otro.tengo,
    rangoAlcanzado = maxOf(rangoAlcanzado, otro.rangoAlcanzado),
    piezas = (piezas.keys + otro.piezas.keys).associateWith { maxOf(piezas[it] ?: 0, otro.piezas[it] ?: 0) },
)

private class Buscador(objetos: List<Objeto>) {
    private val porId = objetos.associateBy { it.id }

    // Si dos objetos se llamaran igual, el nombre no alcanza para elegir uno.
    private val porNombre = objetos.groupBy { normalizar(it.nombre) }.filterValues { it.size == 1 }.mapValues { it.value.single() }

    fun buscar(id: String?, nombre: String?): Objeto? =
        porId[id] ?: porId[nombre] ?: nombre?.let { porNombre[normalizar(it)] }
}
