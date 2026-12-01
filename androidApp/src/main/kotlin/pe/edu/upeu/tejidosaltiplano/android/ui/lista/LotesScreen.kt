package pe.edu.upeu.tejidosaltiplano.android.ui.lista

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pe.edu.upeu.tejidosaltiplano.domain.Catalogos
import pe.edu.upeu.tejidosaltiplano.domain.Lote

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LotesScreen(
    viewModel: LotesViewModel,
    onNuevo: () -> Unit,
    onEditar: (Lote) -> Unit,
) {
    // TAREA 2 · La pantalla reacciona al flujo observable del ViewModel
    val estado by viewModel.uiState.collectAsStateWithLifecycle()
    val eliminando by viewModel.eliminando.collectAsStateWithLifecycle()
    val aviso by viewModel.aviso.collectAsStateWithLifecycle()

    val snackbar = remember { SnackbarHostState() }
    var porEliminar by remember { mutableStateOf<Lote?>(null) }
    var editandoServidor by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.mensajes.collect { snackbar.showSnackbar(it, duration = SnackbarDuration.Short) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Lotes del día", fontWeight = FontWeight.SemiBold)
                        Text("TejidosAltiplano", style = MaterialTheme.typography.labelMedium)
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::sincronizar) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Actualizar")
                    }
                    IconButton(onClick = { editandoServidor = true }) {
                        Icon(Icons.Filled.Settings, contentDescription = "Servidor")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onNuevo) {
                Icon(Icons.Filled.Add, contentDescription = "Registrar lote")
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (val e = estado) {
                LotesUiState.Cargando -> EstadoCargando()
                is LotesUiState.Vacio -> EstadoMensaje(e.mensaje, textoBoton = "Actualizar", onBoton = viewModel::sincronizar)
                is LotesUiState.Error -> EstadoMensaje(
                    e.mensaje, textoBoton = "Reintentar", onBoton = viewModel::sincronizar, esError = true,
                )
                is LotesUiState.Exito -> ListaLotes(
                    estado = e,
                    eliminando = eliminando,
                    onEditar = onEditar,
                    onEliminar = { porEliminar = it },
                )
            }
        }
    }

    // TAREA 4 · La eliminación pide confirmación antes de enviarse
    porEliminar?.let { lote ->
        AlertDialog(
            onDismissRequest = { porEliminar = null },
            title = { Text("¿Eliminar lote?") },
            text = {
                Text(
                    "Se eliminará el lote ${lote.id?.let { "#$it" } ?: "(pendiente)"} · ${lote.prenda} " +
                        "de ${lote.tejedora}. Esta acción no se puede deshacer.",
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.eliminar(lote); porEliminar = null }) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { porEliminar = null }) { Text("Cancelar") } },
        )
    }

    if (editandoServidor) {
        DialogoServidor(
            actual = viewModel.urlServidor(),
            onGuardar = { viewModel.cambiarServidor(it); editandoServidor = false },
            onCerrar = { editandoServidor = false },
        )
    }

    aviso?.let { a ->
        AlertDialog(
            onDismissRequest = viewModel::cerrarAviso,
            icon = { Icon(Icons.Filled.Warning, contentDescription = null) },
            title = { Text(a.titulo) },
            text = { Text(a.mensaje) },
            confirmButton = { TextButton(onClick = viewModel::cerrarAviso) { Text("Entendido") } },
        )
    }
}

/** Permite apuntar la app a la PC desde un celular físico (misma red WiFi). */
@Composable
private fun DialogoServidor(actual: String, onGuardar: (String) -> Unit, onCerrar: () -> Unit) {
    var texto by remember { mutableStateOf(actual) }
    AlertDialog(
        onDismissRequest = onCerrar,
        icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
        title = { Text("Dirección del servidor") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Emulador: 10.0.2.2\nCelular: la IP de tu PC en la misma red WiFi (ipconfig → Dirección IPv4). " +
                        "Si no escribes puerto se usa el 8080.",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = texto,
                    onValueChange = { texto = it },
                    label = { Text("Servidor") },
                    placeholder = { Text("192.168.1.5") },
                    singleLine = true,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onGuardar(texto) }) { Text("Guardar") } },
        dismissButton = {
            Row {
                TextButton(onClick = { onGuardar("10.0.2.2") }) { Text("Emulador") }
                TextButton(onClick = onCerrar) { Text("Cancelar") }
            }
        },
    )
}

@Composable
private fun EstadoCargando() {
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator()
        Spacer(Modifier.height(16.dp))
        Text("Cargando lotes del día…")
    }
}

@Composable
private fun EstadoMensaje(mensaje: String, textoBoton: String, onBoton: () -> Unit, esError: Boolean = false) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(if (esError) "⚠️" else "🧶", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(12.dp))
        Text(
            mensaje,
            textAlign = TextAlign.Center,
            color = if (esError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onBoton) { Text(textoBoton) }
    }
}

@Composable
private fun ListaLotes(
    estado: LotesUiState.Exito,
    eliminando: Set<Long>,
    onEditar: (Lote) -> Unit,
    onEliminar: (Lote) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        if (estado.actualizando) LinearProgressIndicator(Modifier.fillMaxWidth())

        // TAREA 5 · Sin red: se avisa que son datos de la última sincronización
        if (estado.sinConexion) {
            Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "📴 Sin conexión · mostrando datos guardados" +
                        (estado.ultimaSincronizacion?.let { " (última sincronización: $it)" } ?: ""),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        } else {
            estado.ultimaSincronizacion?.let {
                Text(
                    "✓ Sincronizado: $it",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        estado.advertencia?.let {
            Text(
                it,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        // Cuando entra un lote nuevo arriba (registrado o pendiente), la lista sube para mostrarlo
        val listState = rememberLazyListState()
        val primero = estado.lotes.firstOrNull()?.idLocal
        LaunchedEffect(primero) { if (primero != null) listState.animateScrollToItem(0) }

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(estado.lotes, key = { it.idLocal }) { lote ->
                FilaLote(
                    lote = lote,
                    eliminando = lote.idLocal in eliminando,
                    onEditar = { onEditar(lote) },
                    onEliminar = { onEliminar(lote) },
                )
            }
        }
    }
}

@Composable
private fun FilaLote(lote: Lote, eliminando: Boolean, onEditar: () -> Unit, onEliminar: () -> Unit) {
    val colorFondo = if (lote.pendiente) Color(0xFFFFF4D6) else MaterialTheme.colorScheme.surfaceContainerLow
    Card(colors = CardDefaults.cardColors(containerColor = colorFondo), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        lote.id?.let { "#$it" } ?: "—",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(lote.prenda, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                Text(
                    "Talla ${lote.talla} · ${lote.cantidad} prendas · corte ${lote.fechaCorte}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text("Tejedora: ${lote.tejedora}", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Etiqueta(Catalogos.etiquetaEstado(lote.estado), MaterialTheme.colorScheme.secondaryContainer)
                    when {
                        lote.errorSincronizacion != null -> Etiqueta("Rechazado por el servicio", MaterialTheme.colorScheme.errorContainer)
                        lote.pendiente -> Etiqueta("⏳ Pendiente de envío", Color(0xFFFFE08A))
                        else -> Etiqueta("✓ Sincronizado", Color(0xFFD7F0DA))
                    }
                }
                lote.errorSincronizacion?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (eliminando) {
                CircularProgressIndicator(Modifier.padding(12.dp).size(24.dp), strokeWidth = 2.dp)
            } else {
                IconButton(onClick = onEditar) { Icon(Icons.Filled.Edit, contentDescription = "Editar") }
                IconButton(onClick = onEliminar) {
                    Icon(Icons.Filled.Delete, contentDescription = "Eliminar", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun Etiqueta(texto: String, fondo: Color) {
    Surface(color = fondo, shape = MaterialTheme.shapes.small) {
        Text(texto, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall)
    }
}
