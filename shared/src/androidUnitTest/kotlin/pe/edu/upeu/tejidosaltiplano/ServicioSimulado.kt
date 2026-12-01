package pe.edu.upeu.tejidosaltiplano

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.io.IOException
import kotlinx.serialization.encodeToString
import pe.edu.upeu.tejidosaltiplano.data.remote.crearHttpClient
import pe.edu.upeu.tejidosaltiplano.data.remote.dto.LoteDto
import pe.edu.upeu.tejidosaltiplano.data.remote.dto.PaginaLotesDto
import pe.edu.upeu.tejidosaltiplano.data.remote.jsonTejidos

/**
 * Servicio /api/lotes en memoria sobre MockEngine, con las mismas respuestas
 * que describe el enunciado. `enLinea = false` simula el modo avión.
 */
class ServicioSimulado {
    var enLinea = true
    var posts = 0
    private var siguienteId = 100L
    val lotes = linkedMapOf<Long, LoteDto>()

    private val json = "application/json"
    private val cabeceras = headersOf("Content-Type", json)

    val client = crearHttpClient(
        engine = MockEngine { req ->
            if (!enLinea) throw IOException("Sin red (simulado)")
            val ruta = req.url.encodedPath
            val id = ruta.substringAfterLast("/").toLongOrNull()
            when (req.method) {
                HttpMethod.Get -> {
                    // incluye un campo extra que NO está en el DTO, para probar que se tolera
                    val cuerpo = jsonTejidos.encodeToString(PaginaLotesDto(lotes.values.toList(), 1, lotes.size))
                        .replaceFirst("{", "{\"servidor\":\"lab-01\",")
                    respond(cuerpo, HttpStatusCode.OK, cabeceras)
                }
                HttpMethod.Post -> {
                    posts++
                    val dto = jsonTejidos.decodeFromString<LoteDto>(String(req.body.toByteArray()))
                    if (dto.cantidad !in 1..200) {
                        respond("""{"campo":"cantidad","mensaje":"El lote debe tener entre 1 y 200 prendas"}""", HttpStatusCode.BadRequest, cabeceras)
                    } else {
                        val nuevo = dto.copy(id = siguienteId++)
                        lotes[nuevo.id!!] = nuevo
                        respond(jsonTejidos.encodeToString(nuevo), HttpStatusCode.Created, cabeceras)
                    }
                }
                HttpMethod.Put -> {
                    val actual = id?.let { lotes[it] }
                    if (actual == null) respond("""{"mensaje":"No existe"}""", HttpStatusCode.NotFound, cabeceras)
                    else {
                        val dto = jsonTejidos.decodeFromString<LoteDto>(String(req.body.toByteArray())).copy(id = id)
                        lotes[id] = dto
                        respond(jsonTejidos.encodeToString(dto), HttpStatusCode.OK, cabeceras)
                    }
                }
                HttpMethod.Delete -> {
                    val actual = id?.let { lotes[it] }
                    when {
                        actual == null -> respond("""{"mensaje":"No existe"}""", HttpStatusCode.NotFound, cabeceras)
                        actual.estado == "EN_TEJIDO" -> respond(
                            """{"mensaje":"El lote esta en tejido y no se puede eliminar"}""", HttpStatusCode.Conflict, cabeceras,
                        )
                        else -> { lotes.remove(id); respond("", HttpStatusCode.NoContent) }
                    }
                }
                else -> respond("", HttpStatusCode.MethodNotAllowed)
            }
        },
        proveedorUrl = { "http://10.0.2.2:8080/" },
    )

    fun sembrar(vararg dtos: LoteDto) = dtos.forEach { val d = it.copy(id = siguienteId++); lotes[d.id!!] = d }
}

fun lote(prenda: String = "Chompa cuello alto", cantidad: Int = 30, estado: String = "EN_CORTE") = LoteDto(
    prenda = prenda, talla = "M", cantidad = cantidad, fechaCorte = "2026-12-01",
    tejedora = "Felicitas Mamani", estado = estado,
)
