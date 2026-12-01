package pe.edu.upeu.tejidosaltiplano.android.red

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * TAREA 5 · Emite true/false según haya red. Sirve para sincronizar al volver la conexión.
 * Lleva la cuenta de las redes disponibles (no consulta la "red activa" en el callback,
 * que al activar el modo avión todavía puede aparecer como conectada por un instante).
 */
class ObservadorConectividad(context: Context) {

    private val cm = context.getSystemService(ConnectivityManager::class.java)

    fun hayRed(): Boolean {
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun observar(): Flow<Boolean> = callbackFlow {
        val redes = mutableSetOf<Network>()
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                synchronized(redes) { redes.add(network) }
                trySend(true)
            }

            override fun onLost(network: Network) {
                val quedan = synchronized(redes) { redes.remove(network); redes.isNotEmpty() }
                trySend(quedan)
            }
        }
        trySend(hayRed())
        val solicitud = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        cm.registerNetworkCallback(solicitud, callback)
        awaitClose { cm.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()
}
