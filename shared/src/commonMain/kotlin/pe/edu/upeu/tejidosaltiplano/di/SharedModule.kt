package pe.edu.upeu.tejidosaltiplano.di

import org.koin.dsl.module
import pe.edu.upeu.tejidosaltiplano.data.local.AppDatabase
import pe.edu.upeu.tejidosaltiplano.data.remote.LotesApi
import pe.edu.upeu.tejidosaltiplano.data.remote.crearHttpClient
import pe.edu.upeu.tejidosaltiplano.data.remote.httpClientEngine
import pe.edu.upeu.tejidosaltiplano.data.repository.LotesRepository

/**
 * Dependencias compartidas. Todo es `single`: el HttpClient se crea una sola vez
 * para toda la app. AppDatabase, Reloj y ProveedorUrl los aporta cada plataforma.
 */
val sharedModule = module {
    single { crearHttpClient(engine = httpClientEngine(), proveedorUrl = get()) }
    single { LotesApi(get()) }
    single { get<AppDatabase>().loteDao() }
    single { LotesRepository(api = get(), dao = get(), reloj = get()) }
}
