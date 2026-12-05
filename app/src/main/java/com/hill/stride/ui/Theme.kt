package com.hill.stride.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

val Brand = Color(0xFFFF6A3D)
val BrandPink = Color(0xFFFF3D8B)
val Violet = Color(0xFF7C5CFF)
val Cyan = Color(0xFF3DD6FF)
val Mint = Color(0xFF3DFFB4)
val Ink = Color(0xFF07090F)
val TextPrimary = Color(0xFFF4F6FA)
val TextSecondary = Color(0xFFF4F6FA).copy(alpha = 0.62f)

val BrandGradient = Brush.linearGradient(listOf(Brand, BrandPink))
val CoolGradient = Brush.linearGradient(listOf(Violet, Cyan))

private val colors = darkColorScheme(
    primary = Brand,
    onPrimary = Color.White,
    secondary = Cyan,
    background = Ink,
    surface = Color(0xFF151A24),
    surfaceVariant = Color(0xFF1B2130),
    surfaceContainer = Color(0xFF1B2130),
    surfaceContainerHigh = Color(0xFF202738),
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextSecondary,
    error = Color(0xFFFF6B6B),
)

@Composable
fun StrideTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, content = content)
}
