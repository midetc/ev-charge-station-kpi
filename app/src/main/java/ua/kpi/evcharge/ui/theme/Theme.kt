package ua.kpi.evcharge.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Colors = lightColorScheme(
    primary = Color(0xFF0F6E56),
    onPrimary = Color.White,
    secondary = Color(0xFF1B3A4B),
    onSecondary = Color.White,
    background = Color(0xFFF3F6F4),
    surface = Color.White,
    error = Color(0xFFB42318)
)

@Composable
fun EvChargeTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}
