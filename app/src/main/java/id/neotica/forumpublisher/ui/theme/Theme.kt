package id.neotica.forumpublisher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val NeoticaDarkColors = darkColorScheme(
    primary = NeoticaAccent,
    onPrimary = Color.White,
    primaryContainer = NeoticaAccentSoft,
    onPrimaryContainer = Color.White,
    secondary = Color(0xFF8C9AE8),
    onSecondary = Color(0xFF101532),
    secondaryContainer = NeoticaSurfaceAlt,
    onSecondaryContainer = NeoticaTextPrimary,
    tertiary = NeoticaSuccess,
    onTertiary = Color(0xFF0B1F17),
    background = NeoticaBackground,
    onBackground = NeoticaTextPrimary,
    surface = NeoticaSurface,
    onSurface = NeoticaTextPrimary,
    surfaceVariant = NeoticaSurfaceAlt,
    onSurfaceVariant = NeoticaTextSecondary,
    surfaceContainer = NeoticaSurface,
    surfaceContainerHigh = NeoticaSurfaceAlt,
    surfaceContainerHighest = NeoticaSurfaceAlt,
    surfaceContainerLow = NeoticaSurface,
    outline = NeoticaBorder,
    outlineVariant = NeoticaBorder,
    error = NeoticaError,
    onError = Color.White,
    errorContainer = Color(0xFF4A1F2A),
    onErrorContainer = Color(0xFFFFD7DD),
)

@Composable
fun NeoticaForumTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NeoticaDarkColors,
        typography = Typography(),
        content = content,
    )
}
