package cl.maestria.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

internal val Claro = lightColorScheme(
    primary = Color(0xFF1F6A62),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFBCE9E1),
    onPrimaryContainer = Color(0xFF00201D),
    secondary = Color(0xFF7A5900),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFE6E0),
    onSecondaryContainer = Color(0xFF0B1F1C),
    tertiary = Color(0xFFD9A441),
    onTertiary = Color(0xFF2A1C00),
    background = Color(0xFFF6FAF7),
    onBackground = Color(0xFF181D1B),
    surface = Color(0xFFF6FAF7),
    onSurface = Color(0xFF181D1B),
    surfaceVariant = Color(0xFFDAE5E1),
    onSurfaceVariant = Color(0xFF3F4946),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF0F5F2),
    surfaceContainer = Color(0xFFEAEFEC),
    surfaceContainerHigh = Color(0xFFE4EAE6),
    surfaceContainerHighest = Color(0xFFDFE4E1),
    outline = Color(0xFF6F7976),
    outlineVariant = Color(0xFFBEC9C5),
    inverseSurface = Color(0xFF2C3230),
    inverseOnSurface = Color(0xFFEDF2EF),
    inversePrimary = Color(0xFF8AD5C9),
)

internal val Oscuro = darkColorScheme(
    primary = Color(0xFF8AD5C9),
    onPrimary = Color(0xFF003731),
    primaryContainer = Color(0xFF005048),
    onPrimaryContainer = Color(0xFFA6F1E5),
    secondary = Color(0xFFF2C46D),
    onSecondary = Color(0xFF402D00),
    secondaryContainer = Color(0xFF33504A),
    onSecondaryContainer = Color(0xFFCFE6E0),
    tertiary = Color(0xFFC99A3F),
    onTertiary = Color(0xFF2A1C00),
    background = Color(0xFF101413),
    onBackground = Color(0xFFDFE4E1),
    surface = Color(0xFF101413),
    onSurface = Color(0xFFDFE4E1),
    surfaceVariant = Color(0xFF3F4946),
    onSurfaceVariant = Color(0xFFBEC9C5),
    surfaceContainerLowest = Color(0xFF0B0F0E),
    surfaceContainerLow = Color(0xFF181D1B),
    surfaceContainer = Color(0xFF1C211F),
    surfaceContainerHigh = Color(0xFF262B2A),
    surfaceContainerHighest = Color(0xFF313634),
    outline = Color(0xFF899390),
    outlineVariant = Color(0xFF3F4946),
    inverseSurface = Color(0xFFDFE4E1),
    inverseOnSurface = Color(0xFF2C3230),
    inversePrimary = Color(0xFF1F6A62),
)

@Composable
fun TemaMaestria(contenido: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Oscuro else Claro, content = contenido)
}
