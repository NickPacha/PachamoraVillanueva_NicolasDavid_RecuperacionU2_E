package pe.edu.upeu.tejidosaltiplano.data.local

import android.content.Context
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers

/** Construye la base Room en Android (archivo en el almacenamiento interno de la app). */
fun crearBaseDeDatos(context: Context): AppDatabase {
    val appContext = context.applicationContext
    val archivo = appContext.getDatabasePath(AppDatabase.NOMBRE)
    return Room.databaseBuilder<AppDatabase>(context = appContext, name = archivo.absolutePath)
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
}
