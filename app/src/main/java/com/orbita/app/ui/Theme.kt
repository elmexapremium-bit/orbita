package com.orbita.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** Paleta "espacio profundo": fondo casi negro violeta y un orbe de violeta a coral. */
object Space {
    val Deep = Color(0xFF0C0B1D)
    val Panel = Color(0xFF17152E)
    val PanelHi = Color(0xFF221F42)
    val Violet = Color(0xFF8E6BFF)
    val Coral = Color(0xFFFF6B8B)
    val Amber = Color(0xFFFFC56B)
    val Cyan = Color(0xFF6BE3FF)
    val Star = Color(0xFFEDEBFF)
    val Dim = Color(0xFF9A96C2)

    val orb = Brush.linearGradient(listOf(Violet, Coral))
    val bar = Brush.horizontalGradient(listOf(Cyan, Violet, Coral))
}

@Composable
fun OrbitaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Space.Violet,
            secondary = Space.Coral,
            tertiary = Space.Amber,
            background = Space.Deep,
            surface = Space.Panel,
            surfaceVariant = Space.PanelHi,
            onBackground = Space.Star,
            onSurface = Space.Star,
            onSurfaceVariant = Space.Dim,
        ),
        content = content,
    )
}
