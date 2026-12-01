package pe.edu.upeu.tejidosaltiplano.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/**
 * TAREA 1 · Único lugar donde vive la dirección base del servicio.
 * Desde el emulador, 10.0.2.2 apunta al localhost de la PC.
 */
object ApiConfig {
    const val BASE_URL = "http://10.0.2.2:8080/"
}

/** Json compartido: tolera campos que no estén en el DTO. */
val jsonTejidos = Json {
    ignoreUnknownKeys = true   // campos extra del servicio no rompen el parseo
    explicitNulls = false      // no envía "id": null en el POST
    coerceInputValues = true
    isLenient = true
}

/**
 * TAREA 1 · Crea el cliente HTTP de toda la app.
 * Koin lo registra como `single`, así que se crea UNA sola vez y se reutiliza.
 */
fun crearHttpClient(
    engine: HttpClientEngine = httpClientEngine(),
    baseUrl: String = ApiConfig.BASE_URL,
): HttpClient = HttpClient(engine) {
    // Las respuestas 4xx/5xx se traducen a mano en LotesApi (no lanzan excepción)
    expectSuccess = false

    install(ContentNegotiation) {
        json(jsonTejidos)
    }
    install(HttpTimeout) {
        connectTimeoutMillis = 5_000
        requestTimeoutMillis = 15_000
        socketTimeoutMillis = 15_000
    }
    install(Logging) {
        level = LogLevel.INFO
    }
    defaultRequest {
        url(baseUrl)
        contentType(ContentType.Application.Json)
    }
}
