package com.victorsr.redcontrol.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Estados de dispositivo (coinciden con los íconos del dashboard).
val EstadoActivo = Color(0xFF2E7D32)     // 🟢
val EstadoPorVencer = Color(0xFFF57F17)  // 🟠
val EstadoCortado = Color(0xFFC62828)    // ⛔
val EstadoLibre = Color(0xFF9E9E9E)      // 🔴 virtual / libre

private val LightColors = lightColorScheme(
    primary = Color(0xFF0D47A1),
    secondary = Color(0xFF1565C0),
    tertiary = Color(0xFF00838F),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF90CAF9),
    secondary = Color(0xFF64B5F6),
    tertiary = Color(0xFF4DD0E1),
)

@Composable
fun RedControlTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
