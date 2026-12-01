package pe.edu.upeu.tejidosaltiplano.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import pe.edu.upeu.tejidosaltiplano.core.ErrorApp
import pe.edu.upeu.tejidosaltiplano.core.Resultado
import pe.edu.upeu.tejidosaltiplano.data.local.LoteDao
import pe.edu.upeu.tejidosaltiplano.data.local.LoteEntity
import pe.edu.upeu.tejidosaltiplano.data.remote.LotesApi
import pe.edu.upeu.tejidosaltiplano.data.remote.dto.LoteDto
import pe.edu.upeu.tejidosaltiplano.domain.DatosLote
import pe.edu.upeu.tejidosaltiplano.domain.Lote
import pe.edu.upeu.tejidosaltiplano.domain.ResultadoRegistro

/** Fuente de la hora actual (la da cada plataforma). */
fun interface Reloj {
    fun ahoraMillis(): Long
}

/**
 * TAREA 5 · Patrón "offline-first":
 *  - La pantalla observa SOLO la base local (observarLotes).
 *  - La red solo alimenta la base: cada respuesta correcta actualiza lo guardado.
 *  - Lo registrado sin red queda como pendiente y se envía en sincronizar().
 * Un Mutex evita que dos sincronizaciones suban el mismo pendiente dos veces.
 */
class LotesRepository(
    private val api: LotesApi,
    private val dao: LoteDao,
    private val reloj: Reloj,
) {
    private val mutex = Mutex()

    fun observarLotes(): Flow<List<Lote>> =
        dao.observarTodos().map { filas -> filas.map { it.aDominio() } }

    /** Hora (millis) de la última lista recibida del servicio; null si nunca se sincronizó. */
    fun observarUltimaSincronizacion(): Flow<Long?> =
        dao.observarMetadato(CLAVE_ULTIMA_SYNC).map { it?.toLongOrNull() }

    suspend fun obtener(idLocal: Long): Lote? = dao.buscarPorIdLocal(idLocal)?.aDominio()

    /**
     * Sube los pendientes y luego trae la lista del día.
     * Devuelve Fallo si no se pudo traer la lista (p. ej. sin red).
     */
    suspend fun sincronizar(): Resultado<Unit> = mutex.withLock {
        val subida = subirPendientes()
        if (subida is Resultado.Fallo) return@withLock subida
        when (val r = api.listar()) {
            is Resultado.Exito -> {
                dao.reemplazarSincronizados(
                    lotes = r.datos.map { it.aEntidad(pendiente = false) },
                    clave = CLAVE_ULTIMA_SYNC,
                    marcaTiempo = reloj.ahoraMillis().toString(),
                )
                Resultado.Exito(Unit)
            }
            is Resultado.Fallo -> r
        }
    }

    /**
     * TAREA 3 + 5 · Registra contra POST /api/lotes.
     * - Éxito → se guarda en la base y la lista se actualiza sola (Flow de Room).
     * - 400 → Fallo(Validacion) con el campo, para mostrarlo junto a él.
     * - Sin red → se guarda como pendiente (se enviará al volver la conexión).
     */
    suspend fun registrar(datos: DatosLote): Resultado<ResultadoRegistro> = mutex.withLock {
        when (val r = api.registrar(datos.aDto(id = null))) {
            is Resultado.Exito -> {
                val creado = r.datos
                if (creado.id != null) dao.guardarDelServicio(creado.aEntidad(pendiente = false))
                Resultado.Exito(ResultadoRegistro.Enviado)
            }
            is Resultado.Fallo -> if (r.error is ErrorApp.SinConexion) {
                dao.insertar(datos.aEntidad())
                Resultado.Exito(ResultadoRegistro.GuardadoPendiente)
            } else r
        }
    }

    /** TAREA 4 · Edita contra PUT /api/lotes/{id}. Un pendiente se edita solo en local. */
    suspend fun actualizar(idLocal: Long, datos: DatosLote): Resultado<Unit> = mutex.withLock {
        val actual = dao.buscarPorIdLocal(idLocal)
            ?: return@withLock Resultado.Fallo(ErrorApp.NoEncontrado("El lote ya no está en la lista."))
        val remoteId = actual.remoteId
        if (actual.pendiente || remoteId == null) {
            dao.actualizar(datos.aEntidad().copy(idLocal = idLocal))
            return@withLock Resultado.Exito(Unit)
        }
        when (val r = api.actualizar(remoteId, datos.aDto(id = remoteId))) {
            is Resultado.Exito -> {
                dao.guardarDelServicio(r.datos.copy(id = remoteId).aEntidad(pendiente = false), idLocalPreferido = idLocal)
                Resultado.Exito(Unit)
            }
            is Resultado.Fallo -> r // 404 / 409 / red: la fila local queda igual
        }
    }

    /**
     * TAREA 4 · Elimina contra DELETE /api/lotes/{id}.
     * - 204 → se borra de la base y la fila desaparece.
     * - 409 → la fila se queda (el Fallo explica por qué).
     * - 404 → ya no existía en el servicio: se quita de la lista y se informa.
     */
    suspend fun eliminar(idLocal: Long): Resultado<Unit> = mutex.withLock {
        val actual = dao.buscarPorIdLocal(idLocal) ?: return@withLock Resultado.Exito(Unit)
        val remoteId = actual.remoteId
        if (actual.pendiente || remoteId == null) {
            dao.eliminarPorIdLocal(idLocal)
            return@withLock Resultado.Exito(Unit)
        }
        when (val r = api.eliminar(remoteId)) {
            is Resultado.Exito -> {
                dao.eliminarPorIdLocal(idLocal)
                r
            }
            is Resultado.Fallo -> {
                if (r.error is ErrorApp.NoEncontrado) dao.eliminarPorIdLocal(idLocal)
                r
            }
        }
    }

    /**
     * Envía los pendientes en orden. Cada uno se actualiza EN SU MISMA FILA
     * (idLocalPreferido), así que al subir no aparece una fila duplicada.
     */
    private suspend fun subirPendientes(): Resultado<Unit> {
        for (pendiente in dao.pendientesPorEnviar()) {
            when (val r = api.registrar(pendiente.aDto())) {
                is Resultado.Exito -> {
                    val creado = r.datos
                    if (creado.id != null) {
                        dao.guardarDelServicio(creado.aEntidad(pendiente = false), idLocalPreferido = pendiente.idLocal)
                    } else {
                        // El servicio no devolvió el id: lo traerá la lista del día.
                        dao.eliminarPorIdLocal(pendiente.idLocal)
                    }
                }
                is Resultado.Fallo -> when (val e = r.error) {
                    is ErrorApp.Validacion, is ErrorApp.Conflicto ->
                        // El servicio lo rechaza: se marca y no se reintenta en bucle.
                        dao.actualizar(pendiente.copy(errorSincronizacion = e.mensaje))
                    else -> return r // sin red u otro fallo: se reintenta luego
                }
            }
        }
        return Resultado.Exito(Unit)
    }

    private companion object {
        const val CLAVE_ULTIMA_SYNC = "ultima_sincronizacion"
    }
}

// ----------------------------- Mapeos -----------------------------

private fun LoteEntity.aDominio() = Lote(
    idLocal = idLocal, id = remoteId, prenda = prenda, talla = talla, cantidad = cantidad,
    fechaCorte = fechaCorte, tejedora = tejedora, estado = estado,
    pendiente = pendiente, errorSincronizacion = errorSincronizacion,
)

private fun LoteEntity.aDto() = LoteDto(
    id = null, prenda = prenda, talla = talla, cantidad = cantidad,
    fechaCorte = fechaCorte, tejedora = tejedora, estado = estado,
)

private fun LoteDto.aEntidad(pendiente: Boolean) = LoteEntity(
    remoteId = id, prenda = prenda, talla = talla, cantidad = cantidad,
    fechaCorte = fechaCorte, tejedora = tejedora, estado = estado, pendiente = pendiente,
)

private fun DatosLote.aDto(id: Long?) = LoteDto(
    id = id, prenda = prenda, talla = talla, cantidad = cantidad,
    fechaCorte = fechaCorte, tejedora = tejedora, estado = estado,
)

private fun DatosLote.aEntidad() = LoteEntity(
    remoteId = null, prenda = prenda, talla = talla, cantidad = cantidad,
    fechaCorte = fechaCorte, tejedora = tejedora, estado = estado, pendiente = true,
)
