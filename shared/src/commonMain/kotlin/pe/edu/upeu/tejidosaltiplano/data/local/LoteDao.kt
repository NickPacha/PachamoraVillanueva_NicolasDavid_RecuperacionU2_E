package pe.edu.upeu.tejidosaltiplano.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
abstract class LoteDao {

    /** La pantalla observa ESTO: la base local es la única fuente de verdad. */
    @Query("SELECT * FROM lotes ORDER BY pendiente DESC, remoteId DESC, idLocal DESC")
    abstract fun observarTodos(): Flow<List<LoteEntity>>

    @Query("SELECT * FROM lotes WHERE idLocal = :idLocal LIMIT 1")
    abstract suspend fun buscarPorIdLocal(idLocal: Long): LoteEntity?

    @Query("SELECT * FROM lotes WHERE remoteId = :remoteId LIMIT 1")
    abstract suspend fun buscarPorRemoteId(remoteId: Long): LoteEntity?

    /** Pendientes que aún se pueden enviar (los rechazados por el servicio no se reintentan). */
    @Query("SELECT * FROM lotes WHERE pendiente = 1 AND errorSincronizacion IS NULL ORDER BY idLocal")
    abstract suspend fun pendientesPorEnviar(): List<LoteEntity>

    @Insert
    abstract suspend fun insertar(lote: LoteEntity): Long

    @Update
    abstract suspend fun actualizar(lote: LoteEntity)

    @Query("DELETE FROM lotes WHERE idLocal = :idLocal")
    abstract suspend fun eliminarPorIdLocal(idLocal: Long)

    @Query("DELETE FROM lotes WHERE pendiente = 0 AND (remoteId IS NULL OR remoteId NOT IN (:ids))")
    abstract suspend fun borrarSincronizadosExcepto(ids: List<Long>)

    @Query("DELETE FROM lotes WHERE pendiente = 0")
    abstract suspend fun borrarSincronizados()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun guardarMetadato(metadato: MetadatoEntity)

    @Query("SELECT valor FROM metadatos WHERE clave = :clave LIMIT 1")
    abstract fun observarMetadato(clave: String): Flow<String?>

    /** Guarda (o actualiza) un lote que vino del servicio, sin duplicar por remoteId. */
    open suspend fun guardarDelServicio(lote: LoteEntity, idLocalPreferido: Long? = null) {
        val existente = idLocalPreferido ?: lote.remoteId?.let { buscarPorRemoteId(it)?.idLocal }
        if (existente == null) insertar(lote.copy(idLocal = 0)) else actualizar(lote.copy(idLocal = existente))
    }

    /**
     * Reemplaza la copia local de la lista del día por la que devolvió el servicio,
     * en una sola transacción. Conserva los pendientes (aún no enviados).
     */
    @Transaction
    open suspend fun reemplazarSincronizados(lotes: List<LoteEntity>, clave: String, marcaTiempo: String) {
        lotes.forEach { guardarDelServicio(it) }
        val ids = lotes.mapNotNull { it.remoteId }
        if (ids.isEmpty()) borrarSincronizados() else borrarSincronizadosExcepto(ids)
        guardarMetadato(MetadatoEntity(clave, marcaTiempo))
    }
}
