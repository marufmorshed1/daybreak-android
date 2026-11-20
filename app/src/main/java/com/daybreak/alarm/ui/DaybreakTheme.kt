package com.daybreak.alarm.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Colors = lightColorScheme(
    primary = Color(0xFF557A60), onPrimary = Color.White,
    secondary = Color(0xFFEAF0E8), onSecondary = Color(0xFF38553F),
    background = Color(0xFFF7F7F4), onBackground = Color(0xFF232823),
    surface = Color(0xFFFCFCFA), onSurface = Color(0xFF232823),
    surfaceVariant = Color(0xFFEFF1EB), onSurfaceVariant = Color(0xFF798078),
    outline = Color(0xFFE3E7DF), error = Color(0xFFA3554F),
)

@Composable
fun DaybreakTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}
