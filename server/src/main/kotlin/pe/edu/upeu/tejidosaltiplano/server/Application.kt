package pe.edu.upeu.tejidosaltiplano.server

import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import kotlinx.coroutines.delay
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/*
 * SERVIDOR DE PRÁCTICA
 * Imita el servicio REST del laboratorio (versión E · TejidosAltiplano) para poder
 * probar la app sin el servicio real. Ejecutar:  ./gradlew :server:run
 * Sin datos de ejemplo:  ./gradlew :server:run --args="--vacio"
 * Escucha en 0.0.0.0:8080 → desde el emulador: http://10.0.2.2:8080
 *
 * Reglas implementadas:
 *  RN-01 cantidad entre 1 y 200            → 400 {campo:"cantidad", ...}
 *  RN-02 talla ∈ {S, M, L, XL}               → 400 {campo:"talla", ...}
 *  RN-03 un lote EN_TEJIDO no se elimina     → 409
 *  (supuesto) un lote TERMINADO no se edita  → 409
 */

@Serializable
data class Lote(
    val id: Long = 0,
    val prenda: String = "",
    val talla: String = "",
    val cantidad: Int = 0,
    @SerialName("fecha_corte") val fechaCorte: String = "",
    val tejedora: String = "",
    val estado: String = "EN_CORTE",
)

@Serializable
data class Pagina(val contenido: List<Lote>, val pagina: Int, val total: Int)

@Serializable
data class ErrorCampo(val campo: String, val mensaje: String)

@Serializable
data class ErrorSimple(val mensaje: String)

private val TALLAS = setOf("S", "M", "L", "XL")
private val ESTADOS = setOf("EN_CORTE", "EN_TEJIDO", "TERMINADO")
private const val TAM_PAGINA = 50

/** Lote guardado + fecha en que se registró (la que filtra GET ?fecha=). */
private data class Registro(val lote: Lote, val fechaRegistro: LocalDate)

private val ids = AtomicLong(90)
private val lotes = ConcurrentHashMap<Long, Registro>()

/** Retardo artificial para que el estado "Cargando" sea visible en el emulador. */
private val LATENCIA_MS = System.getenv("LATENCIA_MS")?.toLongOrNull() ?: 700L

fun main(args: Array<String>) {
    // ./gradlew :server:run --args="--vacio"  → arranca sin lotes (para ver el estado Vacío)
    if ("--vacio" !in args) sembrarDatos()
    embeddedServer(Netty, port = 8080, host = "0.0.0.0", module = Application::modulo).start(wait = true)
}

private fun sembrarDatos() {
    val hoy = LocalDate.now()
    listOf(
        Lote(prenda = "Chompa cuello alto", talla = "M", cantidad = 30, fechaCorte = hoy.minusDays(1).toString(), tejedora = "Felicitas Mamani", estado = "EN_CORTE"),
        Lote(prenda = "Chalina trenzada", talla = "S", cantidad = 45, fechaCorte = hoy.minusDays(2).toString(), tejedora = "Rosa Quispe", estado = "EN_TEJIDO"),
        Lote(prenda = "Poncho tradicional", talla = "L", cantidad = 12, fechaCorte = hoy.minusDays(3).toString(), tejedora = "Juana Condori", estado = "TERMINADO"),
        Lote(prenda = "Gorro con orejeras", talla = "S", cantidad = 80, fechaCorte = hoy.toString(), tejedora = "Martha Apaza", estado = "EN_CORTE"),
        Lote(prenda = "Cárdigan de alpaca", talla = "XL", cantidad = 20, fechaCorte = hoy.minusDays(1).toString(), tejedora = "Lucía Ccama", estado = "EN_TEJIDO"),
    ).forEach { l ->
        val id = ids.incrementAndGet()
        lotes[id] = Registro(l.copy(id = id), hoy)
    }
}

/** Devuelve el error de la primera regla incumplida, o null si el lote es válido. */
private val CARACTERES_PRENDA = Regex("^[\\p{L}\\p{N} .,'/()-]+$")

private fun validar(l: Lote): ErrorCampo? = when {
    l.prenda.isBlank() -> ErrorCampo("prenda", "La prenda es obligatoria")
    l.prenda.trim().length !in 3..60 -> ErrorCampo("prenda", "La prenda debe tener entre 3 y 60 caracteres")
    !l.prenda.trim().first().isLetter() || !CARACTERES_PRENDA.matches(l.prenda.trim()) ||
        l.prenda.count { it.isLetter() } < 3 -> ErrorCampo("prenda", "La prenda debe ser un nombre válido (empieza con letra)")
    l.talla !in TALLAS -> ErrorCampo("talla", "La talla debe ser S, M, L o XL")
    l.cantidad !in 1..200 -> ErrorCampo("cantidad", "El lote debe tener entre 1 y 200 prendas")
    runCatching { LocalDate.parse(l.fechaCorte) }.isFailure -> ErrorCampo("fecha_corte", "La fecha de corte debe tener formato YYYY-MM-DD")
    l.tejedora.isBlank() -> ErrorCampo("tejedora", "La tejedora es obligatoria")
    l.estado !in ESTADOS -> ErrorCampo("estado", "El estado debe ser EN_CORTE, EN_TEJIDO o TERMINADO")
    else -> null
}

fun Application.modulo() {
    install(CallLogging)
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true })
    }
    routing {
        route("/api/lotes") {
            get {
                delay(LATENCIA_MS)
                val fecha = call.request.queryParameters["fecha"]?.let {
                    runCatching { LocalDate.parse(it) }.getOrNull()
                        ?: return@get call.respond(HttpStatusCode.BadRequest, ErrorCampo("fecha", "Formato de fecha inválido (YYYY-MM-DD)"))
                } ?: LocalDate.now()
                val pagina = call.request.queryParameters["pagina"]?.toIntOrNull()?.coerceAtLeast(1) ?: 1
                val delDia = lotes.values.filter { it.fechaRegistro == fecha }.map { it.lote }.sortedBy { it.id }
                val contenido = delDia.drop((pagina - 1) * TAM_PAGINA).take(TAM_PAGINA)
                call.respond(Pagina(contenido, pagina, delDia.size))
            }
            post {
                delay(LATENCIA_MS)
                val entrada = runCatching { call.receive<Lote>() }.getOrElse {
                    return@post call.respond(HttpStatusCode.BadRequest, ErrorCampo("cuerpo", "JSON inválido"))
                }
                validar(entrada)?.let { return@post call.respond(HttpStatusCode.BadRequest, it) }
                val id = ids.incrementAndGet()
                val nuevo = entrada.copy(id = id)
                lotes[id] = Registro(nuevo, LocalDate.now())
                call.respond(HttpStatusCode.Created, nuevo)
            }
            put("/{id}") {
                delay(LATENCIA_MS)
                val id = call.parameters["id"]?.toLongOrNull()
                val actual = id?.let { lotes[it] }
                    ?: return@put call.respond(HttpStatusCode.NotFound, ErrorSimple("No existe el lote ${call.parameters["id"]}"))
                if (actual.lote.estado == "TERMINADO") {
                    return@put call.respond(HttpStatusCode.Conflict, ErrorSimple("El lote esta terminado y no se puede modificar"))
                }
                val entrada = runCatching { call.receive<Lote>() }.getOrElse {
                    return@put call.respond(HttpStatusCode.BadRequest, ErrorCampo("cuerpo", "JSON inválido"))
                }
                validar(entrada)?.let { return@put call.respond(HttpStatusCode.BadRequest, it) }
                val editado = entrada.copy(id = id)
                lotes[id] = actual.copy(lote = editado)
                call.respond(HttpStatusCode.OK, editado)
            }
            delete("/{id}") {
                delay(LATENCIA_MS)
                val id = call.parameters["id"]?.toLongOrNull()
                val actual = id?.let { lotes[it] }
                    ?: return@delete call.respond(HttpStatusCode.NotFound, ErrorSimple("No existe el lote ${call.parameters["id"]}"))
                if (actual.lote.estado == "EN_TEJIDO") {
                    return@delete call.respond(HttpStatusCode.Conflict, ErrorSimple("El lote esta en tejido y no se puede eliminar"))
                }
                lotes.remove(id)
                call.respond(HttpStatusCode.NoContent)
            }
        }
    }
}
