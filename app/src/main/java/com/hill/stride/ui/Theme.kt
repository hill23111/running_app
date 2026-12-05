package com.hill.stride.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Brand = Color(0xFFFF5A1F)

private val colors = darkColorScheme(
    primary = Brand,
    onPrimary = Color.White,
    secondary = Color(0xFF4FC3F7),
    background = Color(0xFF101418),
    surface = Color(0xFF101418),
    surfaceVariant = Color(0xFF1C2228),
    surfaceContainer = Color(0xFF1C2228),
    onBackground = Color(0xFFE6E8EA),
    onSurface = Color(0xFFE6E8EA),
    onSurfaceVariant = Color(0xFFA9B1B8),
)

@Composable
fun StrideTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, content = content)
}
