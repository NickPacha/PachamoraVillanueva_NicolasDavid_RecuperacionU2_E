package pe.edu.upeu.tejidosaltiplano.android.ui.lista

import pe.edu.upeu.tejidosaltiplano.domain.Lote

/**
 * TAREA 2 · Los cuatro estados de la pantalla, modelados con una clase sellada
 * (no con banderas booleanas sueltas). Ninguno deja la pantalla en blanco.
 */
sealed interface LotesUiState {

    /** La petición está en curso y aún no hay datos que mostrar. */
    data object Cargando : LotesUiState

    /** Hay lotes. Con [sinConexion] se muestran los de la última sincronización. */
    data class Exito(
        val lotes: List<Lote>,
        val actualizando: Boolean,
        val sinConexion: Boolean,
        val ultimaSincronizacion: String?,
        /** Fallo distinto de la red al refrescar (p. ej. 500): se avisa sin ocultar la lista. */
        val advertencia: String? = null,
    ) : LotesUiState

    /** El servicio respondió bien pero no hay lotes hoy (mensaje propio, no es un error). */
    data class Vacio(val mensaje: String) : LotesUiState

    /** Algo falló y no hay datos guardados: mensaje legible + reintentar. */
    data class Error(val mensaje: String) : LotesUiState
}

/** Aviso modal para rechazos que el usuario debe leer (409, 404, red). */
data class Aviso(val titulo: String, val mensaje: String)
