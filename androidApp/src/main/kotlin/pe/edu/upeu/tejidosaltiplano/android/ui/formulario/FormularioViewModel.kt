package pe.edu.upeu.tejidosaltiplano.android.ui.formulario

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pe.edu.upeu.tejidosaltiplano.core.ErrorApp
import pe.edu.upeu.tejidosaltiplano.core.Resultado
import pe.edu.upeu.tejidosaltiplano.data.repository.LotesRepository
import pe.edu.upeu.tejidosaltiplano.domain.DatosLote
import pe.edu.upeu.tejidosaltiplano.domain.ResultadoRegistro
import pe.edu.upeu.tejidosaltiplano.domain.Validaciones
import java.time.LocalDate

/** Nombres de campo tal como los envía el servicio en el 400. */
object Campos {
    const val PRENDA = "prenda"
    const val TALLA = "talla"
    const val CANTIDAD = "cantidad"
    const val FECHA_CORTE = "fecha_corte"
    const val TEJEDORA = "tejedora"
    const val ESTADO = "estado"
}

data class FormularioUiState(
    val cargando: Boolean = false,
    val idLocal: Long? = null,
    val idServicio: Long? = null,
    val pendiente: Boolean = false,
    val prenda: String = "",
    val talla: String = "M",
    val cantidad: String = "",
    val fechaCorte: String = LocalDate.now().toString(),
    val tejedora: String = "",
    val estado: String = "EN_CORTE",
    /** Errores por campo (locales o del 400 del servicio): se muestran JUNTO al campo. */
    val errores: Map<String, String> = emptyMap(),
    /** Error que no pertenece a un campo: red, 404, 409… */
    val errorGeneral: String? = null,
    /** true mientras la petición está en curso: el botón se desactiva. */
    val enviando: Boolean = false,
) {
    val esEdicion: Boolean get() = idLocal != null
}

sealed interface EventoFormulario {
    data class Guardado(val mensaje: String) : EventoFormulario
}

class FormularioViewModel(private val repositorio: LotesRepository) : ViewModel() {

    private val _estado = MutableStateFlow(FormularioUiState())
    val estado: StateFlow<FormularioUiState> = _estado.asStateFlow()

    private val _eventos = Channel<EventoFormulario>(Channel.BUFFERED)
    val eventos: Flow<EventoFormulario> = _eventos.receiveAsFlow()

    /** Clave del formulario abierto (-1 = nuevo). Evita reiniciarlo al rotar la pantalla. */
    private var abiertoPara: Long? = null

    fun abrir(clave: Long) {
        if (abiertoPara == clave) return
        abiertoPara = clave
        iniciar(if (clave == NUEVO) null else clave)
    }

    fun cerrar() { abiertoPara = null }

    /** Prepara el formulario: vacío para registrar o con los datos actuales para editar. */
    private fun iniciar(idLocal: Long?) {
        if (idLocal == null) {
            _estado.value = FormularioUiState()
            return
        }
        _estado.value = FormularioUiState(cargando = true, idLocal = idLocal)
        viewModelScope.launch {
            // TAREA 4 · La edición carga los datos actuales del lote en el formulario
            val lote = repositorio.obtener(idLocal)
            _estado.value = if (lote == null) {
                FormularioUiState(idLocal = idLocal, errorGeneral = "El lote ya no está en la lista.")
            } else {
                FormularioUiState(
                    idLocal = lote.idLocal,
                    idServicio = lote.id,
                    pendiente = lote.pendiente,
                    prenda = lote.prenda,
                    talla = lote.talla,
                    cantidad = lote.cantidad.toString(),
                    fechaCorte = lote.fechaCorte,
                    tejedora = lote.tejedora,
                    estado = lote.estado,
                )
            }
        }
    }

    fun onPrenda(v: String) = editar(Campos.PRENDA) { it.copy(prenda = v.take(Validaciones.PRENDA_MAX)) }
    fun onTalla(v: String) = editar(Campos.TALLA) { it.copy(talla = v) }
    fun onCantidad(v: String) = editar(Campos.CANTIDAD) { it.copy(cantidad = v.filter(Char::isDigit).take(6)) }
    fun onFechaCorte(v: String) = editar(Campos.FECHA_CORTE) { it.copy(fechaCorte = v.take(10)) }
    fun onTejedora(v: String) = editar(Campos.TEJEDORA) { it.copy(tejedora = v) }
    fun onEstado(v: String) = editar(Campos.ESTADO) { it.copy(estado = v) }

    /** Al escribir en un campo se limpia su error. */
    private fun editar(campo: String, cambio: (FormularioUiState) -> FormularioUiState) {
        _estado.update { cambio(it).copy(errores = it.errores - campo, errorGeneral = null) }
    }

    fun guardar() {
        val s = _estado.value
        if (s.enviando || s.cargando) return // TAREA 3 · evita envíos repetidos

        // Validación mínima de formato. La regla RN-01 (1..200) la valida el SERVICIO
        // a propósito, para que su rechazo 400 llegue y se muestre junto al campo.
        val errores = buildMap {
            Validaciones.validarPrenda(s.prenda)?.let { put(Campos.PRENDA, it) }
            if (s.cantidad.toIntOrNull() == null) put(Campos.CANTIDAD, "Ingresa la cantidad de prendas")
            if (runCatching { LocalDate.parse(s.fechaCorte) }.isFailure) put(Campos.FECHA_CORTE, "Usa el formato AAAA-MM-DD")
            if (s.tejedora.isBlank()) put(Campos.TEJEDORA, "Ingresa el nombre de la tejedora")
        }
        if (errores.isNotEmpty()) {
            _estado.update { it.copy(errores = errores) }
            return
        }

        val datos = DatosLote(
            prenda = Validaciones.normalizarTexto(s.prenda),
            talla = s.talla,
            cantidad = s.cantidad.toInt(),
            fechaCorte = s.fechaCorte,
            tejedora = s.tejedora.trim(),
            estado = s.estado,
        )

        viewModelScope.launch {
            _estado.update { it.copy(enviando = true, errorGeneral = null, errores = emptyMap()) }
            val idLocal = s.idLocal
            if (idLocal == null) {
                when (val r = repositorio.registrar(datos)) {
                    is Resultado.Exito -> _eventos.send(
                        EventoFormulario.Guardado(
                            when (r.datos) {
                                ResultadoRegistro.Enviado -> "Lote registrado correctamente"
                                ResultadoRegistro.GuardadoPendiente ->
                                    "Sin conexión: el lote quedó PENDIENTE y se enviará al recuperar la red"
                            },
                        ),
                    )
                    is Resultado.Fallo -> mostrarError(r.error)
                }
            } else {
                when (val r = repositorio.actualizar(idLocal, datos)) {
                    is Resultado.Exito -> _eventos.send(EventoFormulario.Guardado("Lote actualizado"))
                    is Resultado.Fallo -> mostrarError(r.error)
                }
            }
            _estado.update { it.copy(enviando = false) }
        }
    }

    /** TAREA 3 y 4 · Traduce cada rechazo a un mensaje distinto y en el lugar correcto. */
    private fun mostrarError(error: ErrorApp) {
        val id = _estado.value.idServicio?.let { "#$it" } ?: ""
        _estado.update { s ->
            when (error) {
                // 400: el mensaje del servicio va JUNTO al campo que lo originó
                is ErrorApp.Validacion -> {
                    val campo = error.campo
                    if (campo != null && campo in CAMPOS_CONOCIDOS) {
                        s.copy(errores = s.errores + (campo to error.mensaje))
                    } else {
                        s.copy(errorGeneral = "El servicio rechazó los datos: ${error.mensaje}")
                    }
                }
                is ErrorApp.NoEncontrado -> s.copy(
                    errorGeneral = "El lote $id ya no existe en el servicio (404). Puede que otra persona lo haya eliminado; vuelve a la lista y actualiza.",
                )
                is ErrorApp.Conflicto -> s.copy(
                    errorGeneral = "El servicio no permite modificar el lote $id (409): ${error.mensaje}.",
                )
                is ErrorApp.SinConexion -> s.copy(
                    errorGeneral = "Sin conexión: no se pudo contactar al servicio. El cambio no se guardó; inténtalo cuando vuelva la red.",
                )
                is ErrorApp.Servidor -> s.copy(errorGeneral = error.mensaje)
                is ErrorApp.Desconocido -> s.copy(errorGeneral = error.mensaje)
            }
        }
    }

    companion object {
        const val NUEVO = -1L
        private val CAMPOS_CONOCIDOS = setOf(
            Campos.PRENDA, Campos.TALLA, Campos.CANTIDAD, Campos.FECHA_CORTE, Campos.TEJEDORA, Campos.ESTADO,
        )
    }
}
