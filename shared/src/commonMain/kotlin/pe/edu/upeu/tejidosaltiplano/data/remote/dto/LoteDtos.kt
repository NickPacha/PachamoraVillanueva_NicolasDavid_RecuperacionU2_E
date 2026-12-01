package pe.edu.upeu.tejidosaltiplano.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * TAREA 1 · Modelo de transporte del lote.
 * `fecha_corte` llega con ese nombre en el JSON; se resuelve aquí con @SerialName
 * (no se renombra el JSON).
 */
@Serializable
data class LoteDto(
    val id: Long? = null,
    val prenda: String,
    val talla: String,
    val cantidad: Int,
    @SerialName("fecha_corte") val fechaCorte: String,
    val tejedora: String,
    val estado: String = "EN_CORTE",
)

/** Respuesta de GET /api/lotes */
@Serializable
data class PaginaLotesDto(
    val contenido: List<LoteDto> = emptyList(),
    val pagina: Int = 1,
    val total: Int = 0,
)

/** Cuerpo de los rechazos: 400 trae campo + mensaje; 404/409 suelen traer solo mensaje. */
@Serializable
data class ErrorDto(
    val campo: String? = null,
    val mensaje: String? = null,
)
