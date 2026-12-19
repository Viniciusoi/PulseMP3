package com.vinicius.pulsemp3.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val PulseColors = darkColorScheme(
    primary = Color(0xFF9D8CFF),
    onPrimary = Color(0xFF171525),
    secondary = Color(0xFF9D8CFF),
    onSecondary = Color(0xFF171525),
    background = Color(0xFF100F1A),
    onBackground = Color(0xFFF4F3FA),
    surface = Color(0xFF1B1A29),
    onSurface = Color(0xFFF4F3FA),
    surfaceVariant = Color(0xFF24223A),
    onSurfaceVariant = Color(0xFFA9A7BD),
    outline = Color(0xFF49465F)
)

private val BaseTypography = Typography()
private val PulseTypography = BaseTypography.copy(
    headlineLarge = BaseTypography.headlineLarge.copy(fontSize = 34.sp, fontWeight = FontWeight.Bold),
    headlineMedium = BaseTypography.headlineMedium.copy(fontSize = 26.sp, fontWeight = FontWeight.Bold),
    titleMedium = BaseTypography.titleMedium.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodySmall = BaseTypography.bodySmall.copy(fontSize = 13.sp),
    labelSmall = BaseTypography.labelSmall.copy(fontSize = 13.sp)
)

@Composable
fun PulseTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = PulseColors, typography = PulseTypography, content = content)
}
