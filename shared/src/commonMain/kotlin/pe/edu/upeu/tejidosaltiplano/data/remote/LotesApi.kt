package pe.edu.upeu.tejidosaltiplano.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import kotlinx.coroutines.CancellationException
import kotlinx.io.IOException
import pe.edu.upeu.tejidosaltiplano.core.ErrorApp
import pe.edu.upeu.tejidosaltiplano.core.Resultado
import pe.edu.upeu.tejidosaltiplano.data.remote.dto.ErrorDto
import pe.edu.upeu.tejidosaltiplano.data.remote.dto.LoteDto
import pe.edu.upeu.tejidosaltiplano.data.remote.dto.PaginaLotesDto

/**
 * Las cuatro operaciones del CRUD contra /api/lotes.
 * Recibe el HttpClient compartido (no crea uno por petición).
 */
class LotesApi(private val client: HttpClient) {

    /**
     * GET /api/lotes?fecha=YYYY-MM-DD (sin fecha → los de hoy).
     * Si la respuesta viene paginada (total > contenido) pide las siguientes páginas;
     * se detiene si una página no trae ids nuevos.
     */
    suspend fun listar(fecha: String? = null): Resultado<List<LoteDto>> = llamar {
        val acumulados = LinkedHashMap<Long, LoteDto>()
        val sinId = mutableListOf<LoteDto>()
        var pagina = 1
        while (true) {
            val respuesta = client.get(RUTA) {
                fecha?.let { parameter("fecha", it) }
                if (pagina > 1) parameter("pagina", pagina)
            }
            val pag = when (val r = respuesta.traducir { it.body<PaginaLotesDto>() }) {
                is Resultado.Exito -> r.datos
                is Resultado.Fallo -> return@llamar if (r.error is ErrorApp.NoEncontrado) {
                    // Un 404 en la lista no es "lote inexistente": la dirección no apunta al servicio
                    Resultado.Fallo(
                        ErrorApp.Servidor(404, "No se encontró el servicio en esa dirección (404). Revisa la dirección del servidor en ⚙️."),
                    )
                } else r
            }
            val antes = acumulados.size
            pag.contenido.forEach { dto -> dto.id?.let { acumulados[it] = dto } ?: sinId.add(dto) }
            val sinNuevos = acumulados.size == antes
            if (acumulados.size >= pag.total || sinNuevos || pagina >= MAX_PAGINAS) break
            pagina++
        }
        Resultado.Exito(acumulados.values.toList() + sinId)
    }

    /** POST /api/lotes → 201 con el lote creado, o 400 con el campo que falla. */
    suspend fun registrar(lote: LoteDto): Resultado<LoteDto> = llamar {
        client.post(RUTA) { setBody(lote.copy(id = null)) }
            .traducir { resp -> runCatching { resp.body<LoteDto>() }.getOrElse { lote.copy(id = null) } }
    }

    /** PUT /api/lotes/{id} → 200, 404 si no existe, 409 si su estado no lo permite. */
    suspend fun actualizar(id: Long, lote: LoteDto): Resultado<LoteDto> = llamar {
        client.put("$RUTA/$id") { setBody(lote.copy(id = id)) }
            .traducir { resp -> runCatching { resp.body<LoteDto>() }.getOrElse { lote.copy(id = id) } }
    }

    /** DELETE /api/lotes/{id} → 204, 404 si no existe, 409 si su estado no lo permite. */
    suspend fun eliminar(id: Long): Resultado<Unit> = llamar {
        client.delete("$RUTA/$id").traducir { }
    }

    // ---------------------------------------------------------------------------------

    /** Traduce el código HTTP a Resultado. Los 4xx se convierten en errores tipados. */
    private suspend fun <T> HttpResponse.traducir(enExito: suspend (HttpResponse) -> T): Resultado<T> {
        val codigo = status.value
        if (codigo in 200..299) return Resultado.Exito(enExito(this))
        val cuerpo = runCatching { body<ErrorDto>() }.getOrNull()
        val error = when (codigo) {
            400 -> ErrorApp.Validacion(
                campo = cuerpo?.campo,
                mensaje = cuerpo?.mensaje ?: "El servicio rechazó los datos enviados.",
            )
            404 -> ErrorApp.NoEncontrado(cuerpo?.mensaje ?: "El lote no existe en el servicio.")
            409 -> ErrorApp.Conflicto(cuerpo?.mensaje ?: "El estado del lote no permite esta operación.")
            in 500..599 -> ErrorApp.Servidor(codigo, "El servicio tuvo un problema ($codigo). Inténtalo en un momento.")
            else -> ErrorApp.Servidor(codigo, cuerpo?.mensaje ?: "Respuesta inesperada del servicio ($codigo).")
        }
        return Resultado.Fallo(error)
    }

    /** Envuelve la llamada: cualquier excepción se convierte en un mensaje legible. */
    private suspend fun <T> llamar(bloque: suspend () -> Resultado<T>): Resultado<T> = try {
        bloque()
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        // Sin red, servicio apagado, DNS, timeout de conexión (HttpRequestTimeoutException también es IOException)
        Resultado.Fallo(ErrorApp.SinConexion())
    } catch (e: Throwable) {
        Resultado.Fallo(ErrorApp.Desconocido())
    }

    private companion object {
        const val RUTA = "api/lotes"
        const val MAX_PAGINAS = 20
    }
}
