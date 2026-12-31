package cl.maestria.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Claro = lightColorScheme(
    primary = Color(0xFF1F6A62),
    onPrimary = Color.White,
    secondary = Color(0xFF7A5900),
    background = Color(0xFFF6FAF7),
    onBackground = Color(0xFF181D1B),
    surface = Color(0xFFF6FAF7),
    onSurface = Color(0xFF181D1B),
    onSurfaceVariant = Color(0xFF3F4946),
)

private val Oscuro = darkColorScheme(
    primary = Color(0xFF8AD5C9),
    onPrimary = Color(0xFF003731),
    secondary = Color(0xFFF2C46D),
    background = Color(0xFF101413),
    onBackground = Color(0xFFDFE4E1),
    surface = Color(0xFF101413),
    onSurface = Color(0xFFDFE4E1),
    onSurfaceVariant = Color(0xFFBEC9C5),
)

@Composable
fun TemaMaestria(contenido: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Oscuro else Claro, content = contenido)
}
