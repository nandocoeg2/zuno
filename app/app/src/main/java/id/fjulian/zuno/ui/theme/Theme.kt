package id.fjulian.zuno.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF8AE8D3),
    onPrimary = Color(0xFF00382F),
    primaryContainer = Color(0xFF0B4E43),
    onPrimaryContainer = Color(0xFFAEF5E3),
    secondary = Color(0xFFABCCC4),
    onSecondary = Color(0xFF173630),
    secondaryContainer = Color(0xFF25483F),
    onSecondaryContainer = Color(0xFFC8E9DF),
    background = Color(0xFF101C19),
    onBackground = Color(0xFFE0EDE9),
    surface = Color(0xFF101C19),
    onSurface = Color(0xFFE0EDE9),
    surfaceVariant = Color(0xFF30423C),
    onSurfaceVariant = Color(0xFFB8CEC6),
    outline = Color(0xFF879D95),
    outlineVariant = Color(0xFF394F47),
    surfaceContainer = Color(0xFF1C2B26),
    surfaceContainerHigh = Color(0xFF263831),
    surfaceContainerHighest = Color(0xFF2D4038)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF006B59),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCBF4E8),
    onPrimaryContainer = Color(0xFF00382F),
    secondary = Color(0xFF42645B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD9EEE7),
    onSecondaryContainer = Color(0xFF193A32),
    background = Color(0xFFF5F8F6),
    onBackground = Color(0xFF152720),
    surface = Color(0xFFF5F8F6),
    onSurface = Color(0xFF152720),
    surfaceVariant = Color(0xFFE0EBE6),
    onSurfaceVariant = Color(0xFF405650),
    outline = Color(0xFF667F75),
    outlineVariant = Color(0xFFCBDCD4),
    surfaceContainer = Color(0xFFE9F0EC),
    surfaceContainerHigh = Color(0xFFE0EBE6),
    surfaceContainerHighest = Color(0xFFD8E7E0)
)

@Composable
fun ZunoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        content = content
    )
}