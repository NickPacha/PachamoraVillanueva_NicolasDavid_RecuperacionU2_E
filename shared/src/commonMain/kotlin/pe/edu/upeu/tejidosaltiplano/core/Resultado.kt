package pe.edu.upeu.tejidosaltiplano.core

/** Resultado de una operación contra el servicio o la base local. */
sealed interface Resultado<out T> {
    data class Exito<T>(val datos: T) : Resultado<T>
    data class Fallo(val error: ErrorApp) : Resultado<Nothing>
}

/**
 * Errores ya traducidos (nunca se muestra el nombre de la excepción al usuario).
 * Cada rechazo del servicio tiene su propio tipo para que la UI los distinga
 * entre sí y de un fallo de red.
 */
sealed class ErrorApp(open val mensaje: String) {
    /** 400: el servicio rechazó un campo concreto. */
    data class Validacion(val campo: String?, override val mensaje: String) : ErrorApp(mensaje)

    /** 404: el registro no existe en el servicio. */
    data class NoEncontrado(override val mensaje: String) : ErrorApp(mensaje)

    /** 409: el estado del registro no permite la operación. */
    data class Conflicto(override val mensaje: String) : ErrorApp(mensaje)

    /** No se pudo llegar al servicio (sin red, servicio caído, timeout). */
    data class SinConexion(
        override val mensaje: String = "Sin conexión con el servicio. Revisa tu red e inténtalo de nuevo.",
    ) : ErrorApp(mensaje)

    /** Otro código HTTP inesperado (5xx, etc.). */
    data class Servidor(val codigo: Int, override val mensaje: String) : ErrorApp(mensaje)

    data class Desconocido(
        override val mensaje: String = "Ocurrió un error inesperado. Inténtalo de nuevo.",
    ) : ErrorApp(mensaje)
}
