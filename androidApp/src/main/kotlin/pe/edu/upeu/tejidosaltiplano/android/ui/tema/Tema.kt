package pe.edu.upeu.tejidosaltiplano.android.ui.tema

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Paleta inspirada en lana de alpaca: terracota, arena y verde andino. */
private val Colores = lightColorScheme(
    primary = Color(0xFF8A4B2D),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDBCB),
    secondary = Color(0xFF6E5B4B),
    secondaryContainer = Color(0xFFF3E1CF),
    tertiary = Color(0xFF4F6B3A),
    background = Color(0xFFFFFBF8),
    surface = Color(0xFFFFFBF8),
    surfaceContainerLow = Color(0xFFF8F0EA),
)

@Composable
fun TejidosTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colores, content = content)
}
