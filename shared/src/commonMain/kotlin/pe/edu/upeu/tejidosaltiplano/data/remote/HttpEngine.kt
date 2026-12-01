package pe.edu.upeu.tejidosaltiplano.data.remote

import io.ktor.client.engine.HttpClientEngine

/**
 * TAREA 1 · Motor del cliente HTTP declarado en el módulo compartido.
 * Cada plataforma lo resuelve con `actual` (en Android: OkHttp, ver androidMain).
 */
expect fun httpClientEngine(): HttpClientEngine
