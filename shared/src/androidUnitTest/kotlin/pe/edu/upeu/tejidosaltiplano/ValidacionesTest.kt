package pe.edu.upeu.tejidosaltiplano

import pe.edu.upeu.tejidosaltiplano.domain.Validaciones
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ValidacionesTest {

    @Test
    fun `prendas validas`() {
        listOf("Chompa cuello alto", "Poncho (niño)", "Gorro talla 2", "Cárdigan de alpaca", "Chal 100% alpaca".replace("%", ""))
            .forEach { assertNull(Validaciones.validarPrenda(it), "debería aceptar: $it") }
    }

    @Test
    fun `prendas invalidas`() {
        listOf("", "   ", "12345", "@@@", "2 chompas", "ab", "Chompa!!", "Gorro #2", "a1-2", "x".repeat(61))
            .forEach { assertNotNull(Validaciones.validarPrenda(it), "debería rechazar: '$it'") }
    }

    @Test
    fun `normaliza espacios`() {
        assertEquals("Chompa cuello alto", Validaciones.normalizarTexto("  Chompa   cuello  alto "))
        assertNull(Validaciones.validarPrenda("  Chompa   cuello  alto "))
    }
}
