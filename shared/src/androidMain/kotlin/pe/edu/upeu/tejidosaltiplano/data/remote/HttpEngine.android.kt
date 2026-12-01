package pe.edu.upeu.tejidosaltiplano.data.remote

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp

/** TAREA 1 · Implementación `actual` del motor en Android. */
actual fun httpClientEngine(): HttpClientEngine = OkHttp.create()
