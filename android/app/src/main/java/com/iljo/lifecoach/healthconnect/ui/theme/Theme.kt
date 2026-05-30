package com.iljo.lifecoach.healthconnect.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = Color(0xFF1E6B4F),
    onPrimary = Color.White,
    secondary = Color(0xFF426B8A),
    tertiary = Color(0xFF8A5A2B),
    background = Color(0xFFF7FAF8),
    surface = Color.White,
    surfaceVariant = Color(0xFFE6ECE8),
    onSurface = Color(0xFF17211C),
    onSurfaceVariant = Color(0xFF52645A),
    outline = Color(0xFFB8C5BE)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7BD7AE),
    secondary = Color(0xFFA9CAE6),
    tertiary = Color(0xFFE5B680),
    background = Color(0xFF111713),
    surface = Color(0xFF19211C),
    surfaceVariant = Color(0xFF29332D),
    onSurface = Color(0xFFEAF1EC),
    onSurfaceVariant = Color(0xFFC5D0CA)
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(8.dp)
)

@Composable
fun LifeCoachHealthTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colors: ColorScheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colors,
        shapes = AppShapes,
        typography = MaterialTheme.typography,
        content = content
    )
}
