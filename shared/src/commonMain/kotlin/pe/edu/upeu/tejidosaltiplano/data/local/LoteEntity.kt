package pe.edu.upeu.tejidosaltiplano.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * TAREA 5 · Lote guardado en la base local.
 * - idLocal: clave propia del dispositivo (existe aunque no haya red).
 * - remoteId: id del servicio, ÚNICO → una respuesta del servicio nunca duplica filas.
 */
@Entity(
    tableName = "lotes",
    indices = [Index(value = ["remoteId"], unique = true)],
)
data class LoteEntity(
    @PrimaryKey(autoGenerate = true) val idLocal: Long = 0,
    val remoteId: Long?,
    val prenda: String,
    val talla: String,
    val cantidad: Int,
    val fechaCorte: String,
    val tejedora: String,
    val estado: String,
    val pendiente: Boolean,
    val errorSincronizacion: String? = null,
)

/** Pares clave/valor (p. ej. hora de la última sincronización). */
@Entity(tableName = "metadatos")
data class MetadatoEntity(
    @PrimaryKey val clave: String,
    val valor: String,
)
