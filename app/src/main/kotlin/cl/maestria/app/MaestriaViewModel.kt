package cl.maestria.app

import android.app.Application
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cl.maestria.app.datos.CatalogoEnUso
import cl.maestria.app.datos.FiltrosGuardados
import cl.maestria.app.datos.Guardado
import cl.maestria.app.datos.ListaFiltrable
import cl.maestria.app.datos.UltimoCambio
import cl.maestria.app.datos.leerConTope
import cl.maestria.app.ui.DatosPropio
import cl.maestria.nucleo.Catalogo
import cl.maestria.nucleo.DatosUsuario
import cl.maestria.nucleo.Estado
import cl.maestria.nucleo.FiltroLista
import cl.maestria.nucleo.Importacion
import cl.maestria.nucleo.ModoImportacion
import cl.maestria.nucleo.Objeto
import cl.maestria.nucleo.PUNTOS_EXTRA_MAX
import cl.maestria.nucleo.ParaUnir
import cl.maestria.nucleo.Pieza
import cl.maestria.nucleo.Progreso
import cl.maestria.nucleo.RespaldoInvalido
import cl.maestria.nucleo.Resumen
import cl.maestria.nucleo.ZonaDeFarmeo
import cl.maestria.nucleo.agregar
import cl.maestria.nucleo.aplicar
import cl.maestria.nucleo.calcularResumen
import cl.maestria.nucleo.calcularZonas
import cl.maestria.nucleo.cantidadDe
import cl.maestria.nucleo.conPropios
import cl.maestria.nucleo.estado
import cl.maestria.nucleo.exportarRespaldo
import cl.maestria.nucleo.leerRespaldo
import cl.maestria.nucleo.objetoPropio
import cl.maestria.nucleo.porUnir
import cl.maestria.nucleo.quitar
import cl.maestria.nucleo.unir
import cl.maestria.nucleo.zonaConMas
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** @property nuevo si llegó con una actualización del catálogo que todavía no se marca como vista. */
data class ObjetoConProgreso(val objeto: Objeto, val progreso: Progreso, val estado: Estado, val nuevo: Boolean = false)

sealed interface EstadoApp {
    data object Cargando : EstadoApp
    data object Fallo : EstadoApp
    /** @property catalogo incluye los objetos agregados a mano. */
    data class Listo(
        val catalogo: Catalogo,
        val datos: DatosUsuario,
        val resumen: Resumen,
        val objetos: List<ObjetoConProgreso>,
        val ultimoCambio: UltimoCambio?,
        val zonas: List<ZonaDeFarmeo>,
        val porUnir: List<ParaUnir>,
    ) : EstadoApp {
        val nuevos: List<Objeto> = objetos.filter { it.nuevo }.map { it.objeto }
        val porId: Map<String, ObjetoConProgreso> = objetos.associateBy { it.objeto.id }
    }
}

/** Aviso breve al pie. Si trae [cambio], ofrece deshacerlo. */
data class Aviso(val texto: String, val cambio: UltimoCambio? = null)

class MaestriaViewModel(application: Application) : AndroidViewModel(application) {
    private val app: MaestriaApp = getApplication()
    private val repositorio = app.repositorio

    val estado: StateFlow<EstadoApp> = combine(app.catalogo.cambios, repositorio.guardado) { enUso, guardado ->
        if (enUso == null) EstadoApp.Fallo else armar(enUso, guardado)
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EstadoApp.Cargando)

    private val canalAvisos = Channel<Aviso>(Channel.BUFFERED)
    val avisos: Flow<Aviso> = canalAvisos.receiveAsFlow()

    private val _importacion = MutableStateFlow<Importacion?>(null)

    /** Archivo leído que espera confirmación. */
    val importacion: StateFlow<Importacion?> = _importacion.asStateFlow()

    private val filtrosGuardados = FiltrosGuardados(application)
    private val _filtros = MutableStateFlow(filtrosGuardados.leer())

    /** Filtro por tipo y ubicación de cada lista. */
    val filtros: StateFlow<Map<ListaFiltrable, FiltroLista>> = _filtros.asStateFlow()

    fun filtrar(lista: ListaFiltrable, filtro: FiltroLista) {
        _filtros.update { it + (lista to filtro) }
        filtrosGuardados.guardar(lista, filtro)
    }

    private val _detallePedido = MutableStateFlow<String?>(null)

    /** Id del objeto que el widget pidió abrir y que todavía no se muestra. */
    val detallePedido: StateFlow<String?> = _detallePedido.asStateFlow()

    fun pedirDetalle(objetoId: String) {
        _detallePedido.value = objetoId
    }

    fun detalleMostrado() {
        _detallePedido.value = null
    }

    fun cambiarTengo(objeto: Objeto, tengo: Boolean) {
        val texto = if (tengo) R.string.cambio_lo_tengo else R.string.cambio_no_lo_tengo
        cambiarProgreso(objeto, app.getString(texto, objeto.nombre)) { it.copy(tengo = tengo) }
    }

    fun cambiarRango(objeto: Objeto, rango: Int) {
        val valido = rango.coerceIn(0, objeto.rangoMax)
        cambiarProgreso(objeto, app.getString(R.string.cambio_rango, objeto.nombre, valido)) { it.copy(rangoAlcanzado = valido) }
    }

    fun masterizar(objeto: Objeto) {
        modificar(app.getString(R.string.cambio_masterizado, objeto.nombre)) { it.masterizar(objeto) }
    }

    /** @param zona desde dónde se marcó, si fue en la pantalla de una zona: el aviso habla de esa. */
    fun cambiarPieza(objeto: Objeto, pieza: Pieza, cantidad: Int, zona: String? = null) {
        val valida = cantidad.coerceIn(0, pieza.cantidad)
        val texto = app.getString(R.string.cambio_pieza, objeto.nombre, pieza.nombre, valida, pieza.cantidad)
        viewModelScope.launch {
            var consegui = false
            val cambio = repositorio.modificar(texto) { datos ->
                val progreso = datos.progreso(objeto.id)
                consegui = valida > cantidadDe(pieza, progreso)
                datos.con(objeto.id, progreso.copy(piezas = progreso.piezas + (pieza.nombre to valida)))
            }
            val queda = if (consegui) loQueQueda(pieza, zona) else null
            avisarCambio(cambio, listOfNotNull(texto, queda).joinToString("\n"))
        }
    }

    fun cambiarPuntosExtra(puntos: Long) {
        val validos = puntos.coerceIn(0, PUNTOS_EXTRA_MAX)
        modificar(app.getString(R.string.cambio_puntos_extra, formatear(validos))) { it.copy(puntosExtra = validos) }
    }

    private val _actualizando = MutableStateFlow(false)
    val actualizando: StateFlow<Boolean> = _actualizando.asStateFlow()

    fun actualizarCatalogo() {
        if (!_actualizando.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            val texto = try {
                when (val resultado = app.actualizarCatalogo()) {
                    ResultadoCatalogo.AlDia -> app.getString(R.string.catalogo_al_dia)
                    ResultadoCatalogo.SinConexion -> app.getString(R.string.catalogo_sin_conexion)
                    is ResultadoCatalogo.Rechazado -> app.getString(R.string.catalogo_rechazado, resultado.motivo)
                    is ResultadoCatalogo.Actualizado ->
                        if (resultado.nuevos == 0) {
                            app.getString(R.string.catalogo_sin_objetos_nuevos, resultado.version)
                        } else {
                            app.resources.getQuantityString(R.plurals.catalogo_con_nuevos, resultado.nuevos, resultado.version, resultado.nuevos)
                        }
                }
            } finally {
                _actualizando.value = false
            }
            canalAvisos.send(Aviso(texto))
        }
    }

    fun marcarVistos() {
        viewModelScope.launch(Dispatchers.IO) { app.catalogo.marcarVistos() }
    }

    fun agregarPropio(datos: DatosPropio) {
        val (nombre, grupo, puntos, rango) = datos
        val propio = objetoPropio(UUID.randomUUID().toString(), nombre, grupo, puntos, rango)
        modificar(app.getString(R.string.cambio_agregado, propio.nombre)) { it.agregar(propio) }
    }

    fun quitarPropio(propio: Objeto) {
        modificar(app.getString(R.string.cambio_quitado, propio.nombre)) { it.quitar(propio) }
    }

    fun unir(par: ParaUnir) {
        modificar(app.getString(R.string.cambio_unido, par.delCatalogo.nombre)) { it.unir(par) }
    }

    fun deshacer(cambio: UltimoCambio) {
        viewModelScope.launch {
            val deshecho = repositorio.deshacer(cambio.id)
            if (deshecho != null) canalAvisos.send(Aviso(app.getString(R.string.deshecho, deshecho.descripcion)))
        }
    }

    fun abrirArchivo(uri: Uri) {
        viewModelScope.launch {
            try {
                prepararImportacion(withContext(Dispatchers.IO) { leerTexto(uri) })
            } catch (_: IOException) {
                avisar(R.string.error_abrir_archivo)
            } catch (_: SecurityException) {
                avisar(R.string.error_abrir_archivo)
            }
        }
    }

    suspend fun prepararImportacion(texto: String) {
        val listo = estado.value as? EstadoApp.Listo ?: return avisar(R.string.cargando)
        try {
            _importacion.value = withContext(Dispatchers.Default) { leerRespaldo(texto, listo.catalogo.objetos) }
        } catch (e: RespaldoInvalido) {
            canalAvisos.send(Aviso(app.getString(R.string.error_importar, e.message)))
        }
    }

    fun cancelarImportacion() {
        _importacion.value = null
    }

    fun confirmarImportacion(modo: ModoImportacion) {
        val pendiente = _importacion.value ?: return
        val listo = estado.value as? EstadoApp.Listo ?: return
        _importacion.value = null
        modificar(app.getString(R.string.cambio_importacion)) { pendiente.aplicar(it, modo, listo.catalogo.objetos).datos }
    }

    fun exportar(uri: Uri) {
        val listo = estado.value as? EstadoApp.Listo ?: return
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val texto = exportarRespaldo(repositorio.leer().datos, listo.catalogo.objetos)
                    val salida = app.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("Sin acceso al archivo")
                    salida.use { it.write(texto.encodeToByteArray()) }
                }
                avisar(R.string.respaldo_guardado)
            } catch (_: IOException) {
                avisar(R.string.error_exportar)
            } catch (_: SecurityException) {
                avisar(R.string.error_exportar)
            }
        }
    }

    private fun cambiarProgreso(objeto: Objeto, descripcion: String, transformar: (Progreso) -> Progreso) {
        modificar(descripcion) { it.con(objeto.id, transformar(it.progreso(objeto.id))) }
    }

    private fun modificar(descripcion: String, transformar: (DatosUsuario) -> DatosUsuario) {
        viewModelScope.launch {
            avisarCambio(repositorio.modificar(descripcion, transformar), descripcion)
        }
    }

    private suspend fun avisarCambio(cambio: UltimoCambio?, texto: String) =
        canalAvisos.send(if (cambio != null) Aviso(texto, cambio) else Aviso(app.getString(R.string.sin_cambios)))

    /** "En Cetus te quedan 4 objetos pendientes", o null si ya no queda nada. */
    private suspend fun loQueQueda(pieza: Pieza, desde: String?): String? {
        val objetos = app.objetos()
        val datos = repositorio.leer().datos
        val zona = withContext(Dispatchers.Default) { zonaConMas(calcularZonas(objetos, datos), pieza, desde) } ?: return null
        return app.resources.getQuantityString(R.plurals.te_quedan, zona.objetos.size, zona.nombre, zona.objetos.size)
    }

    private suspend fun avisar(@StringRes texto: Int) = canalAvisos.send(Aviso(app.getString(texto)))

    private fun leerTexto(uri: Uri): String {
        val entrada = app.contentResolver.openInputStream(uri) ?: throw IOException("Sin acceso al archivo")
        return entrada.use { leerConTope(it) }.decodeToString()
    }
}

private fun armar(enUso: CatalogoEnUso, guardado: Guardado): EstadoApp.Listo {
    val datos = guardado.datos
    val catalogo = enUso.catalogo.conPropios(datos)
    return EstadoApp.Listo(
        catalogo = catalogo,
        datos = datos,
        resumen = calcularResumen(catalogo.objetos, datos.progresos, datos.puntosExtra),
        objetos = catalogo.objetos.map {
            val progreso = datos.progreso(it.id)
            ObjetoConProgreso(it, progreso, it.estado(progreso), it.id in enUso.nuevos)
        },
        ultimoCambio = guardado.ultimoCambio,
        zonas = calcularZonas(catalogo.objetos, datos),
        porUnir = porUnir(catalogo.objetos, datos),
    )
}
