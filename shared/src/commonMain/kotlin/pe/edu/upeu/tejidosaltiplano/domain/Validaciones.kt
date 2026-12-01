package pe.edu.upeu.tejidosaltiplano.domain

/**
 * Reglas de formato que valida la app antes de enviar.
 * (Las reglas de negocio RN-01..RN-03 las valida el servicio.)
 */
object Validaciones {

    const val PRENDA_MIN = 3
    const val PRENDA_MAX = 60

    /** Letras (con tildes y ñ), números, espacios y . , - ' / ( ) */
    private val CARACTERES_PRENDA = Regex("^[\\p{L}\\p{N} .,'/()-]+$")
    private val ESPACIOS = Regex("\\s+")

    /** Quita espacios al inicio/fin y deja un solo espacio entre palabras. */
    fun normalizarTexto(valor: String): String = valor.trim().replace(ESPACIOS, " ")

    /**
     * Prenda válida: "Chompa cuello alto", "Poncho (niño)", "Gorro talla 2".
     * Inválida: "12345", "@@@", "2 chompas", "ab".
     * Devuelve el mensaje de error o null si es válida.
     */
    fun validarPrenda(valor: String): String? {
        val prenda = normalizarTexto(valor)
        return when {
            prenda.isEmpty() -> "Ingresa la prenda"
            prenda.length < PRENDA_MIN -> "La prenda debe tener al menos $PRENDA_MIN caracteres"
            prenda.length > PRENDA_MAX -> "La prenda no puede pasar de $PRENDA_MAX caracteres"
            !prenda.first().isLetter() -> "La prenda debe empezar con una letra"
            !CARACTERES_PRENDA.matches(prenda) -> "Solo se permiten letras, números, espacios y . , - ' / ( )"
            prenda.count { it.isLetter() } < PRENDA_MIN -> "Escribe el nombre de la prenda (mínimo $PRENDA_MIN letras)"
            else -> null
        }
    }
}
