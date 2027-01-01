package cl.maestria.app.datos

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Muy por sobre lo que pesa un catálogo o un respaldo. */
private const val TAMANO_MAXIMO = 5 * 1024 * 1024
private const val ESPERA_MS = 20_000

/** Única salida a internet de la app. No envía ningún dato. Lanza [IOException] si algo falla. */
suspend fun descargarTexto(direccion: String): String = withContext(Dispatchers.IO) {
    val conexion = URL(direccion).openConnection() as HttpURLConnection
    try {
        conexion.connectTimeout = ESPERA_MS
        conexion.readTimeout = ESPERA_MS
        if (conexion.responseCode != HttpURLConnection.HTTP_OK) throw IOException("Respuesta ${conexion.responseCode}")
        conexion.inputStream.use(::leerConTope).decodeToString()
    } finally {
        conexion.disconnect()
    }
}

/** Evita agotar la memoria si llega un archivo enorme. */
fun leerConTope(entrada: InputStream): ByteArray {
    val salida = ByteArrayOutputStream()
    val tramo = ByteArray(16 * 1024)
    while (true) {
        val leidos = entrada.read(tramo)
        if (leidos < 0) return salida.toByteArray()
        salida.write(tramo, 0, leidos)
        if (salida.size() > TAMANO_MAXIMO) throw IOException("Archivo demasiado grande")
    }
}
