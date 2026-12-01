package pe.edu.upeu.tejidosaltiplano

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import pe.edu.upeu.tejidosaltiplano.core.ErrorApp
import pe.edu.upeu.tejidosaltiplano.core.Resultado
import pe.edu.upeu.tejidosaltiplano.data.local.LoteDao
import pe.edu.upeu.tejidosaltiplano.data.local.LoteEntity
import pe.edu.upeu.tejidosaltiplano.data.local.MetadatoEntity
import pe.edu.upeu.tejidosaltiplano.data.remote.LotesApi
import pe.edu.upeu.tejidosaltiplano.data.repository.LotesRepository
import pe.edu.upeu.tejidosaltiplano.domain.DatosLote
import pe.edu.upeu.tejidosaltiplano.domain.ResultadoRegistro
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** DAO en memoria con el mismo comportamiento que el de Room (para pruebas en JVM). */
private class DaoEnMemoria : LoteDao() {
    val filas = MutableStateFlow<List<LoteEntity>>(emptyList())
    private val meta = MutableStateFlow<Map<String, String>>(emptyMap())
    private var sig = 1L

    override fun observarTodos(): Flow<List<LoteEntity>> = filas
    override suspend fun buscarPorIdLocal(idLocal: Long) = filas.value.find { it.idLocal == idLocal }
    override suspend fun buscarPorRemoteId(remoteId: Long) = filas.value.find { it.remoteId == remoteId }
    override suspend fun pendientesPorEnviar() = filas.value.filter { it.pendiente && it.errorSincronizacion == null }
    override suspend fun insertar(lote: LoteEntity): Long {
        require(lote.remoteId == null || filas.value.none { it.remoteId == lote.remoteId }) { "remoteId duplicado" }
        val nuevo = lote.copy(idLocal = sig++); filas.value = filas.value + nuevo; return nuevo.idLocal
    }
    override suspend fun actualizar(lote: LoteEntity) { filas.value = filas.value.map { if (it.idLocal == lote.idLocal) lote else it } }
    override suspend fun eliminarPorIdLocal(idLocal: Long) { filas.value = filas.value.filterNot { it.idLocal == idLocal } }
    override suspend fun borrarSincronizadosExcepto(ids: List<Long>) {
        filas.value = filas.value.filterNot { !it.pendiente && (it.remoteId == null || it.remoteId !in ids) }
    }
    override suspend fun borrarSincronizados() { filas.value = filas.value.filter { it.pendiente } }
    override suspend fun guardarMetadato(metadato: MetadatoEntity) { meta.value = meta.value + (metadato.clave to metadato.valor) }
    override fun observarMetadato(clave: String): Flow<String?> = meta.map { it[clave] }
}

class LotesRepositoryTest {

    private val datos = DatosLote("Gorro", "S", 10, "2026-12-01", "Rosa Quispe", "EN_CORTE")

    private fun crear(srv: ServicioSimulado) = DaoEnMemoria().let { dao ->
        dao to LotesRepository(LotesApi(srv.client), dao) { 1_000L }
    }

    @Test
    fun `sincronizar dos veces no duplica filas`() = runTest {
        val srv = ServicioSimulado().apply { sembrar(lote(), lote("Chalina")) }
        val (dao, repo) = crear(srv)
        repo.sincronizar(); repo.sincronizar()
        assertEquals(2, dao.filas.value.size)
        assertEquals(2, repo.observarLotes().first().size)
    }

    @Test
    fun `registro exitoso aparece en la lista sin reiniciar`() = runTest {
        val srv = ServicioSimulado()
        val (_, repo) = crear(srv)
        assertEquals(ResultadoRegistro.Enviado, (repo.registrar(datos) as Resultado.Exito).datos)
        val lista = repo.observarLotes().first()
        assertEquals(1, lista.size); assertFalse(lista.single().pendiente)
    }

    @Test
    fun `sin red queda pendiente y al volver la red sube una sola vez`() = runTest {
        val srv = ServicioSimulado()
        val (dao, repo) = crear(srv)
        srv.sembrar(lote()); repo.sincronizar()          // 1 sincronizado

        srv.enLinea = false                               // modo avión
        assertEquals(ResultadoRegistro.GuardadoPendiente, (repo.registrar(datos) as Resultado.Exito).datos)
        assertIs<ErrorApp.SinConexion>((repo.sincronizar() as Resultado.Fallo).error)
        assertEquals(2, repo.observarLotes().first().size) // la lista sigue viéndose
        assertTrue(repo.observarLotes().first().any { it.pendiente })

        srv.enLinea = true                                // vuelve la red: dos syncs a la vez
        listOf(async { repo.sincronizar() }, async { repo.sincronizar() }).awaitAll()
        assertEquals(1, srv.posts)                        // subió UNA vez
        assertEquals(2, dao.filas.value.size)             // y no se duplicó en local
        assertTrue(dao.filas.value.none { it.pendiente })
    }

    @Test
    fun `409 al eliminar deja la fila y 204 la quita`() = runTest {
        val srv = ServicioSimulado().apply { sembrar(lote(estado = "EN_TEJIDO"), lote("Poncho")) }
        val (dao, repo) = crear(srv)
        repo.sincronizar()
        val enTejido = dao.filas.value.first { it.estado == "EN_TEJIDO" }
        assertIs<ErrorApp.Conflicto>((repo.eliminar(enTejido.idLocal) as Resultado.Fallo).error)
        assertEquals(2, dao.filas.value.size)
        val otro = dao.filas.value.first { it.estado != "EN_TEJIDO" }
        assertIs<Resultado.Exito<Unit>>(repo.eliminar(otro.idLocal))
        assertEquals(1, dao.filas.value.size)
    }

    @Test
    fun `400 de un pendiente se marca y no se reintenta en bucle`() = runTest {
        val srv = ServicioSimulado().apply { enLinea = false }
        val (dao, repo) = crear(srv)
        repo.registrar(datos.copy(cantidad = 999))
        srv.enLinea = true
        repo.sincronizar(); repo.sincronizar()
        assertEquals(1, srv.posts)
        assertEquals("El lote debe tener entre 1 y 200 prendas", dao.filas.value.single().errorSincronizacion)
    }
}
