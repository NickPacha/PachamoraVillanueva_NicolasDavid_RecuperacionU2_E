package pe.edu.upeu.tejidosaltiplano.android

import android.app.Application
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import pe.edu.upeu.tejidosaltiplano.android.di.appModule
import pe.edu.upeu.tejidosaltiplano.di.sharedModule

class TejidosApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@TejidosApp)
            modules(sharedModule, appModule)
        }
    }
}
