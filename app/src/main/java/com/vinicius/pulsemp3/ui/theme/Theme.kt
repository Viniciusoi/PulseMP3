package com.vinicius.pulsemp3.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA58AFF),
    onPrimary = Color(0xFF171321),
    secondary = Color(0xFFB49AFF),
    background = Color(0xFF100E19),
    onBackground = Color(0xFFF7F4FF),
    surface = Color(0xFF15111F),
    onSurface = Color(0xFFF7F4FF),
    surfaceVariant = Color(0xFF242137),
    onSurfaceVariant = Color(0xFFB9B3C8)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF4054B2),
    secondary = Color(0xFF52618B),
    background = Color(0xFFF7F8FC),
    surface = Color(0xFFFFFFFF)
)

@Composable
fun PulseTheme(content: @Composable () -> Unit) {
    val darkTheme = isSystemInDarkTheme()
    val colors = if (darkTheme) DarkColors else LightColors
    MaterialTheme(colorScheme = colors, content = content)
}
