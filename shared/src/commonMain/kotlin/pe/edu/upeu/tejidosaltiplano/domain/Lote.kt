package pe.edu.upeu.tejidosaltiplano.domain

/** Lote tal como lo usa la pantalla (viene SIEMPRE de la base local). */
data class Lote(
    val idLocal: Long,
    /** id del servicio; null si aún no se ha enviado. */
    val id: Long?,
    val prenda: String,
    val talla: String,
    val cantidad: Int,
    val fechaCorte: String,
    val tejedora: String,
    val estado: String,
    /** true = creado sin red, falta enviarlo al servicio. */
    val pendiente: Boolean,
    /** Mensaje si el servicio rechazó el lote pendiente al sincronizar. */
    val errorSincronizacion: String? = null,
)

/** Datos del formulario (crear o editar). */
data class DatosLote(
    val prenda: String,
    val talla: String,
    val cantidad: Int,
    val fechaCorte: String,
    val tejedora: String,
    val estado: String,
)

object Catalogos {
    /** RN-02: las cuatro tallas registradas. */
    val TALLAS = listOf("S", "M", "L", "XL")
    val ESTADOS = listOf("EN_CORTE", "EN_TEJIDO", "TERMINADO")

    fun etiquetaEstado(estado: String): String = when (estado) {
        "EN_CORTE" -> "En corte"
        "EN_TEJIDO" -> "En tejido"
        "TERMINADO" -> "Terminado"
        else -> estado
    }
}

/** Resultado de registrar: puede quedar en el servicio o como pendiente local. */
sealed interface ResultadoRegistro {
    data object Enviado : ResultadoRegistro
    data object GuardadoPendiente : ResultadoRegistro
}
