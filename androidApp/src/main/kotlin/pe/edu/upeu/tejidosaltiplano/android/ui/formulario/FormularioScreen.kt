package pe.edu.upeu.tejidosaltiplano.android.ui.formulario

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pe.edu.upeu.tejidosaltiplano.domain.Catalogos

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormularioScreen(
    viewModel: FormularioViewModel,
    onVolver: () -> Unit,
    onGuardado: (String) -> Unit,
) {
    val s by viewModel.estado.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.eventos.collect { evento ->
            when (evento) {
                is EventoFormulario.Guardado -> onGuardado(evento.mensaje)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (s.esEdicion) "Editar lote ${s.idServicio?.let { "#$it" } ?: "(pendiente)"}" else "Registrar lote") },
                navigationIcon = {
                    IconButton(onClick = onVolver) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
    ) { padding ->
        if (s.cargando) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            s.errorGeneral?.let {
                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.medium) {
                    Text(it, Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
            if (s.pendiente) {
                Text(
                    "Este lote aún no se envió al servicio: el cambio se guarda en el equipo y se enviará al sincronizar.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Campo(
                "Prenda", s.prenda, viewModel::onPrenda, s.errores[Campos.PRENDA], s.enviando,
                ayuda = "Empieza con letra · letras, números, espacios y . , - ' / ( )",
            )
            Selector("Talla", s.talla, Catalogos.TALLAS, { it }, viewModel::onTalla, s.errores[Campos.TALLA], s.enviando)
            // TAREA 3 · Aquí aparece el mensaje del 400 del servicio (campo "cantidad")
            Campo(
                "Cantidad de prendas", s.cantidad, viewModel::onCantidad, s.errores[Campos.CANTIDAD], s.enviando,
                teclado = KeyboardType.Number, ayuda = "Entre 1 y 200 prendas",
            )
            Campo(
                "Fecha de corte (AAAA-MM-DD)", s.fechaCorte, viewModel::onFechaCorte, s.errores[Campos.FECHA_CORTE], s.enviando,
                teclado = KeyboardType.Number,
            )
            Campo("Tejedora", s.tejedora, viewModel::onTejedora, s.errores[Campos.TEJEDORA], s.enviando)
            Selector(
                "Estado", s.estado, Catalogos.ESTADOS, Catalogos::etiquetaEstado, viewModel::onEstado,
                s.errores[Campos.ESTADO], s.enviando,
            )

            Spacer(Modifier.height(8.dp))
            // TAREA 3 · Desactivado mientras la petición está en curso → sin envíos repetidos
            Button(
                onClick = viewModel::guardar,
                enabled = !s.enviando,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                if (s.enviando) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.size(10.dp))
                    Text("Guardando…")
                } else {
                    Text(if (s.esEdicion) "Guardar cambios" else "Registrar lote")
                }
            }
        }
    }
}

@Composable
private fun Campo(
    etiqueta: String,
    valor: String,
    onCambio: (String) -> Unit,
    error: String?,
    deshabilitado: Boolean,
    teclado: KeyboardType = KeyboardType.Text,
    ayuda: String? = null,
) {
    OutlinedTextField(
        value = valor,
        onValueChange = onCambio,
        label = { Text(etiqueta) },
        isError = error != null,
        supportingText = (error ?: ayuda)?.let { texto -> { Text(texto) } },
        enabled = !deshabilitado,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = teclado),
        modifier = Modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Selector(
    etiqueta: String,
    valor: String,
    opciones: List<String>,
    mostrar: (String) -> String,
    onCambio: (String) -> Unit,
    error: String?,
    deshabilitado: Boolean,
) {
    var abierto by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = abierto, onExpandedChange = { if (!deshabilitado) abierto = it }) {
        OutlinedTextField(
            value = mostrar(valor),
            onValueChange = {},
            readOnly = true,
            label = { Text(etiqueta) },
            isError = error != null,
            supportingText = error?.let { texto -> { Text(texto) } },
            enabled = !deshabilitado,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = abierto) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
            opciones.forEach { opcion ->
                DropdownMenuItem(text = { Text(mostrar(opcion)) }, onClick = { onCambio(opcion); abierto = false })
            }
        }
    }
}
