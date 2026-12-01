package pe.edu.upeu.tejidosaltiplano.android.ui.lista

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pe.edu.upeu.tejidosaltiplano.android.red.ConfigServidor
import pe.edu.upeu.tejidosaltiplano.android.red.ObservadorConectividad
import pe.edu.upeu.tejidosaltiplano.core.ErrorApp
import pe.edu.upeu.tejidosaltiplano.core.Resultado
import pe.edu.upeu.tejidosaltiplano.data.repository.LotesRepository
import pe.edu.upeu.tejidosaltiplano.domain.Lote
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class LotesViewModel(
    private val repositorio: LotesRepository,
    private val conectividad: ObservadorConectividad,
    private val configServidor: ConfigServidor,
) : ViewModel() {

    /** Estado de la última sincronización con el servicio (interno). */
    private sealed interface Sync {
        data object Inicial : Sync
        data object EnCurso : Sync
        data object Ok : Sync
        data class Fallo(val error: ErrorApp) : Sync
    }

    private val sync = MutableStateFlow<Sync>(Sync.Inicial)

    /** Ids locales con una eliminación en curso (evita doble clic y muestra progreso). */
    private val _eliminando = MutableStateFlow<Set<Long>>(emptySet())
    val eliminando: StateFlow<Set<Long>> = _eliminando.asStateFlow()

    private val _aviso = MutableStateFlow<Aviso?>(null)
    val aviso: StateFlow<Aviso?> = _aviso.asStateFlow()

    private val _mensajes = Channel<String>(Channel.BUFFERED)
    /** Mensajes breves para el Snackbar. */
    val mensajes: Flow<String> = _mensajes.receiveAsFlow()

    /**
     * TAREA 2 + 5 · Flujo observable que la pantalla recoge.
     * Se construye a partir de la BASE LOCAL; la red solo alimenta esa base.
     */
    val uiState: StateFlow<LotesUiState> = combine(
        repositorio.observarLotes(),
        repositorio.observarUltimaSincronizacion(),
        sync,
        conectividad.observar(),
    ) { lotes, ultima, estadoSync, hayRed ->
        val falloRed = estadoSync is Sync.Fallo && estadoSync.error is ErrorApp.SinConexion
        when {
            lotes.isNotEmpty() -> LotesUiState.Exito(
                lotes = lotes,
                actualizando = estadoSync is Sync.EnCurso,
                sinConexion = !hayRed || falloRed,
                ultimaSincronizacion = ultima?.let(::formatearHora),
                advertencia = (estadoSync as? Sync.Fallo)?.error
                    ?.takeIf { it !is ErrorApp.SinConexion }
                    ?.let { "No se pudo actualizar: ${it.mensaje}" },
            )
            estadoSync is Sync.Inicial || estadoSync is Sync.EnCurso -> LotesUiState.Cargando
            estadoSync is Sync.Fallo -> LotesUiState.Error(mensajeDeCarga(estadoSync.error))
            else -> LotesUiState.Vacio("Todavía no hay lotes registrados para hoy.\nToca + para registrar el primero.")
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LotesUiState.Cargando)

    init {
        sincronizar()
        // TAREA 5 · Al recuperar la conexión se envían los pendientes y se refresca.
        // La red puede tardar en quedar utilizable: se reintenta con espera creciente.
        viewModelScope.launch {
            conectividad.observar()
                .drop(1)               // ignora el valor inicial
                .filter { it }         // solo cuando VUELVE la red
                .collectLatest {
                    for (espera in REINTENTOS_MS) {
                        delay(espera)
                        if (ejecutarSincronizacion()) break
                    }
                }
        }
    }

    /** Sincroniza en segundo plano (al abrir la pantalla o con el botón ⟳). */
    fun sincronizar() {
        viewModelScope.launch { ejecutarSincronizacion() }
    }

    /** Devuelve true si la sincronización terminó bien. */
    private suspend fun ejecutarSincronizacion(): Boolean {
        if (sync.value is Sync.EnCurso) return false
        sync.value = Sync.EnCurso
        val resultado = repositorio.sincronizar()
        sync.value = when (resultado) {
            is Resultado.Exito -> Sync.Ok
            is Resultado.Fallo -> Sync.Fallo(resultado.error)
        }
        return resultado is Resultado.Exito
    }

    /** TAREA 4 · Se llama DESPUÉS de que el usuario confirmó en el diálogo. */
    fun eliminar(lote: Lote) {
        if (lote.idLocal in _eliminando.value) return
        viewModelScope.launch {
            _eliminando.update { it + lote.idLocal }
            val etiqueta = lote.id?.let { "#$it" } ?: "pendiente"
            when (val r = repositorio.eliminar(lote.idLocal)) {
                is Resultado.Exito -> _mensajes.send("Lote $etiqueta eliminado")
                is Resultado.Fallo -> _aviso.value = when (val e = r.error) {
                    is ErrorApp.Conflicto -> Aviso(
                        "No se puede eliminar el lote $etiqueta",
                        "El servicio lo rechazó (409): ${e.mensaje}.\nEl lote se mantiene en la lista.",
                    )
                    is ErrorApp.NoEncontrado -> Aviso(
                        "El lote $etiqueta ya no existe",
                        "El servicio indica que ese lote no existe (404); probablemente ya fue eliminado. Se quitó de la lista.",
                    )
                    is ErrorApp.SinConexion -> Aviso(
                        "Sin conexión",
                        "No se pudo contactar al servicio, así que el lote no se eliminó. Inténtalo cuando vuelva la red.",
                    )
                    else -> Aviso("No se pudo eliminar", e.mensaje)
                }
            }
            _eliminando.update { it - lote.idLocal }
        }
    }

    /** Dirección actual del servicio (para mostrarla en el diálogo ⚙️). */
    fun urlServidor(): String = configServidor.url()

    /** Cambia la dirección del servicio y vuelve a sincronizar contra ella. */
    fun cambiarServidor(entrada: String) {
        val url = configServidor.guardar(entrada)
        mostrarMensaje("Servidor: $url")
        sincronizar()
    }

    fun mostrarMensaje(texto: String) {
        viewModelScope.launch { _mensajes.send(texto) }
    }

    fun cerrarAviso() { _aviso.value = null }

    private fun mensajeDeCarga(error: ErrorApp): String = when (error) {
        is ErrorApp.SinConexion -> "No se pudo conectar con el servicio y aún no hay datos guardados en el equipo.\nRevisa tu conexión e inténtalo de nuevo."
        else -> "No se pudo cargar la lista de lotes.\n${error.mensaje}"
    }

    private fun formatearHora(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(FORMATO)

    private companion object {
        val REINTENTOS_MS = listOf(1_000L, 3_000L, 6_000L)
        val FORMATO: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
    }
}
