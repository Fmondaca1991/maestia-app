package cl.maestria.nucleo

fun objeto(id: String, puntosPorRango: Int = 100, rangoMax: Int = 30, nombre: String = id) = Objeto(
    id = id,
    nombre = nombre,
    grupo = "Primarias",
    puntosPorRango = puntosPorRango,
    rangoMax = rangoMax,
    maestriaRequerida = 0,
    prime = false,
    obtenible = true,
    piezas = listOf(Pieza("Plano", 1, "Mercado")),
)
