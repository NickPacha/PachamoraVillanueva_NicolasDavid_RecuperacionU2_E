package pe.edu.upeu.tejidosaltiplano.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import org.koin.androidx.compose.koinViewModel
import pe.edu.upeu.tejidosaltiplano.android.ui.formulario.FormularioScreen
import pe.edu.upeu.tejidosaltiplano.android.ui.formulario.FormularioViewModel
import pe.edu.upeu.tejidosaltiplano.android.ui.lista.LotesScreen
import pe.edu.upeu.tejidosaltiplano.android.ui.lista.LotesViewModel
import pe.edu.upeu.tejidosaltiplano.android.ui.tema.TejidosTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TejidosTheme {
                val listaVm: LotesViewModel = koinViewModel()
                val formVm: FormularioViewModel = koinViewModel()

                // Navegación simple: null = lista; -1 = nuevo; otro = idLocal a editar
                var formulario by rememberSaveable { mutableStateOf<Long?>(null) }

                val abierto = formulario
                if (abierto == null) {
                    LotesScreen(
                        viewModel = listaVm,
                        onNuevo = { formulario = FormularioViewModel.NUEVO },
                        onEditar = { lote -> formulario = lote.idLocal },
                    )
                } else {
                    LaunchedEffect(abierto) { formVm.abrir(abierto) }
                    val cerrar = { formVm.cerrar(); formulario = null }
                    BackHandler { cerrar() }
                    FormularioScreen(
                        viewModel = formVm,
                        onVolver = cerrar,
                        onGuardado = { mensaje ->
                            cerrar()
                            listaVm.mostrarMensaje(mensaje)
                        },
                    )
                }
            }
        }
    }
}
