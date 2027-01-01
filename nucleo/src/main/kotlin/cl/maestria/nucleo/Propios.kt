package cl.maestria.nucleo

/** Empieza así el id de todo objeto agregado a mano. Nunca choca con los del catálogo. */
private const val PREFIJO_PROPIO = "propio/"

/** Pieza única de un objeto agregado a mano: la misma que usa el catálogo cuando no hay piezas que juntar. */
private const val PIEZA_UNICA = "Ejemplar"

/** Si el usuario lo agregó a mano, en vez de venir del catálogo. */
val Objeto.esPropio: Boolean get() = id.startsWith(PREFIJO_PROPIO)

/** Objeto que todavía no está en el catálogo. [clave] lo identifica para siempre, aunque se repita el nombre. */
fun objetoPropio(clave: String, nombre: String, grupo: String, puntosPorRango: Int, rangoMax: Int): Objeto {
    require(clave.isNotBlank() && nombre.isNotBlank() && grupo.isNotBlank()) { "Faltan datos del objeto" }
    require(puntosPorRango in 1..1_000 && rangoMax in 1..100) { "Puntos o rango máximo fuera de rango" }
    val limpio = nombre.trim()
    return Objeto(
        id = PREFIJO_PROPIO + clave.removePrefix(PREFIJO_PROPIO),
        nombre = limpio,
        grupo = grupo,
        puntosPorRango = puntosPorRango,
        rangoMax = rangoMax,
        maestriaRequerida = 0,
        prime = limpio.endsWith(" Prime"),
        obtenible = true,
        piezas = listOf(Pieza(PIEZA_UNICA, 1, "Agregado a mano")),
    )
}

/** Los objetos del catálogo más los que el usuario agregó a mano. */
fun List<Objeto>.conPropios(datos: DatosUsuario): List<Objeto> =
    if (datos.propios.isEmpty()) this else (this + datos.propios.values).distinctBy { it.id }

/** Catálogo con los objetos agregados a mano. Sin ninguno, devuelve el mismo. */
fun Catalogo.conPropios(datos: DatosUsuario): Catalogo = if (datos.propios.isEmpty()) this else copy(objetos = objetos.conPropios(datos))

/** Un objeto agregado a mano que ya apareció en el catálogo con el mismo nombre. */
data class ParaUnir(val propio: Objeto, val delCatalogo: Objeto)

fun porUnir(objetos: List<Objeto>, datos: DatosUsuario): List<ParaUnir> {
    if (datos.propios.isEmpty()) return emptyList()
    val porNombre = objetos.filter { !it.esPropio }.associateBy { normalizar(it.nombre) }
    return datos.propios.values.mapNotNull { propio -> porNombre[normalizar(propio.nombre)]?.let { ParaUnir(propio, it) } }
}

fun DatosUsuario.agregar(propio: Objeto): DatosUsuario {
    require(propio.esPropio) { "${propio.id} no se agregó a mano" }
    return copy(propios = propios + (propio.id to propio))
}

/** Quita un objeto agregado a mano, con su progreso. */
fun DatosUsuario.quitar(propio: Objeto): DatosUsuario = copy(propios = propios - propio.id, progresos = progresos - propio.id)

/** Pasa el progreso al objeto del catálogo y quita el agregado a mano. Se queda con lo mejor de los dos. */
fun DatosUsuario.unir(par: ParaUnir): DatosUsuario {
    val (propio, objeto) = par
    // Su pieza única no existe en el catálogo.
    val suyo = progreso(propio.id).copy(piezas = emptyMap())
    return con(objeto.id, progreso(objeto.id).combinar(suyo)).quitar(propio)
}
