package pe.edu.upeu.tejidosaltiplano

import kotlinx.coroutines.test.runTest
import pe.edu.upeu.tejidosaltiplano.core.ErrorApp
import pe.edu.upeu.tejidosaltiplano.core.Resultado
import pe.edu.upeu.tejidosaltiplano.data.remote.ApiConfig
import pe.edu.upeu.tejidosaltiplano.data.remote.LotesApi
import pe.edu.upeu.tejidosaltiplano.data.remote.jsonTejidos
import pe.edu.upeu.tejidosaltiplano.data.remote.dto.LoteDto
import pe.edu.upeu.tejidosaltiplano.data.remote.dto.PaginaLotesDto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class LotesApiTest {

    @Test
    fun `DTO resuelve fecha_corte y tolera campos desconocidos`() {
        val json = """{ "contenido": [ { "id": 92, "prenda": "Chompa cuello alto", "talla": "M",
            "cantidad": 30, "fecha_corte": "2026-12-01", "tejedora": "Felicitas Mamani",
            "estado": "EN_CORTE", "campoNuevo": true } ], "pagina": 1, "total": 14, "otro": 1 }"""
        val pagina = jsonTejidos.decodeFromString<PaginaLotesDto>(json)
        assertEquals("2026-12-01", pagina.contenido.single().fechaCorte)
        assertEquals(92, pagina.contenido.single().id)
    }

    @Test
    fun `normaliza la direccion del servidor`() {
        assertEquals("http://192.168.1.5:8080/", ApiConfig.normalizar("192.168.1.5"))
        assertEquals("http://192.168.1.5:9000/", ApiConfig.normalizar("http://192.168.1.5:9000/"))
        assertEquals(ApiConfig.BASE_URL, ApiConfig.normalizar("  "))
        assertEquals("http://192.168.1.5:8080/", ApiConfig.normalizar("http://192.168.1.5:8080/api/lotes"))
        assertEquals("http://192.168.1.5:8080/", ApiConfig.normalizar("192.168.1.5/api/lotes"))
    }

    @Test
    fun `listar devuelve los lotes`() = runTest {
        val srv = ServicioSimulado().apply { sembrar(lote(), lote("Chalina")) }
        val r = LotesApi(srv.client).listar()
        assertIs<Resultado.Exito<List<LoteDto>>>(r)
        assertEquals(2, r.datos.size)
    }

    @Test
    fun `400 se traduce a Validacion con su campo`() = runTest {
        val r = LotesApi(ServicioSimulado().client).registrar(lote(cantidad = 500))
        val e = assertIs<ErrorApp.Validacion>((r as Resultado.Fallo).error)
        assertEquals("cantidad", e.campo)
        assertEquals("El lote debe tener entre 1 y 200 prendas", e.mensaje)
    }

    @Test
    fun `409 al eliminar un lote EN_TEJIDO`() = runTest {
        val srv = ServicioSimulado().apply { sembrar(lote(estado = "EN_TEJIDO")) }
        val r = LotesApi(srv.client).eliminar(srv.lotes.keys.first())
        val e = assertIs<ErrorApp.Conflicto>((r as Resultado.Fallo).error)
        assertEquals("El lote esta en tejido y no se puede eliminar", e.mensaje)
    }

    @Test
    fun `404 al editar un id inexistente es distinto del 409 y de la red`() = runTest {
        val api = LotesApi(ServicioSimulado().client)
        assertIs<ErrorApp.NoEncontrado>((api.actualizar(9999, lote()) as Resultado.Fallo).error)
    }

    @Test
    fun `sin red se traduce a SinConexion, no a una excepcion`() = runTest {
        val srv = ServicioSimulado().apply { enLinea = false }
        assertIs<ErrorApp.SinConexion>((LotesApi(srv.client).listar() as Resultado.Fallo).error)
    }
}
