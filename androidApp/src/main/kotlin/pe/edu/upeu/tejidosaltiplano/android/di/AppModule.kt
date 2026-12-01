package pe.edu.upeu.tejidosaltiplano.android.di

import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import pe.edu.upeu.tejidosaltiplano.android.red.ConfigServidor
import pe.edu.upeu.tejidosaltiplano.android.red.ObservadorConectividad
import pe.edu.upeu.tejidosaltiplano.android.ui.formulario.FormularioViewModel
import pe.edu.upeu.tejidosaltiplano.android.ui.lista.LotesViewModel
import pe.edu.upeu.tejidosaltiplano.data.local.crearBaseDeDatos
import pe.edu.upeu.tejidosaltiplano.data.remote.ProveedorUrl
import pe.edu.upeu.tejidosaltiplano.data.repository.Reloj

val appModule = module {
    single { crearBaseDeDatos(androidContext()) }
    single<Reloj> { Reloj { System.currentTimeMillis() } }
    single { ObservadorConectividad(androidContext()) }
    single { ConfigServidor(androidContext()) }
    single<ProveedorUrl> { get<ConfigServidor>() }

    viewModelOf(::LotesViewModel)
    viewModelOf(::FormularioViewModel)
}
