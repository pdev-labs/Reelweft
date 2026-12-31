package com.pdevlabs.moviebox.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Ink = Color(0xFF0B0D10)
val InkRaised = Color(0xFF14181E)
val InkCard = Color(0xFF1A1F27)
val Amber = Color(0xFFFFC857)
val AmberSoft = Color(0xFFFFE3A3)
val Mist = Color(0xFFF5F7FA)
val Muted = Color(0xFF9AA4B2)
val OutlineSoft = Color(0xFF2B323D)
val Danger = Color(0xFFFF6B6B)
val Good = Color(0xFF66D19E)

private val MovieBoxColors = darkColorScheme(
    primary = Amber,
    onPrimary = Color(0xFF1B1400),
    primaryContainer = Color(0xFF3D2E08),
    onPrimaryContainer = AmberSoft,
    secondary = Color(0xFF9FC2FF),
    onSecondary = Color(0xFF0A1C36),
    background = Ink,
    onBackground = Mist,
    surface = InkRaised,
    onSurface = Mist,
    surfaceVariant = InkCard,
    onSurfaceVariant = Muted,
    outline = OutlineSoft,
    error = Danger,
    onError = Color(0xFF2B0000),
)

@Composable
fun MovieBoxTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MovieBoxColors,
        content = content,
    )
}
