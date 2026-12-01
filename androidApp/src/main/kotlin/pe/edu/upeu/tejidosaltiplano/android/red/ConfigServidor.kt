package pe.edu.upeu.tejidosaltiplano.android.red

import android.content.Context
import pe.edu.upeu.tejidosaltiplano.data.remote.ApiConfig
import pe.edu.upeu.tejidosaltiplano.data.remote.ProveedorUrl

/**
 * Dirección del servicio guardada en el equipo.
 * - Emulador: http://10.0.2.2:8080/ (valor por defecto).
 * - Celular físico: la IP de la PC en la misma red WiFi, p. ej. http://192.168.1.5:8080/
 */
class ConfigServidor(context: Context) : ProveedorUrl {

    private val prefs = context.getSharedPreferences("config_servidor", Context.MODE_PRIVATE)

    @Volatile
    private var actual: String = prefs.getString(CLAVE, null)?.let(ApiConfig::normalizar) ?: ApiConfig.BASE_URL

    override fun url(): String = actual

    /** Guarda la nueva dirección (normalizada) y la devuelve. */
    fun guardar(entrada: String): String {
        val url = ApiConfig.normalizar(entrada)
        actual = url
        prefs.edit().putString(CLAVE, url).apply()
        return url
    }

    private companion object {
        const val CLAVE = "url_base"
    }
}
