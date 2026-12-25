package com.gabagool.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val EmeraldPrimary = Color(0xFF34D399)
val EmeraldDim = Color(0xFF10B981)
val AmberProtein = Color(0xFFF59E0B)
val CyanFiber = Color(0xFF38BDF8)
val VioletCarbs = Color(0xFFA78BFA)
val RoseOver = Color(0xFFF87171)
val MaintenanceSage = Color(0xFF6EE7B7)

val SurfaceDark = Color(0xFF101513)
val SurfaceCard = Color(0xFF19221E)
val SurfaceElevated = Color(0xFF222E29)
val TextPrimary = Color(0xFFECFDF5)
val TextSecondary = Color(0xFF9CAFA6)

private val GabagoolDarkColors = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color(0xFF06281C),
    primaryContainer = Color(0xFF123C2D),
    onPrimaryContainer = Color(0xFFA7F3D0),
    secondary = AmberProtein,
    onSecondary = Color(0xFF2B1900),
    tertiary = CyanFiber,
    onTertiary = Color(0xFF042636),
    background = SurfaceDark,
    onBackground = TextPrimary,
    surface = SurfaceCard,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    error = RoseOver,
    onError = Color(0xFF2D0606),
    outline = Color(0xFF33443D)
)

@Composable
fun GabagoolTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = GabagoolDarkColors,
        content = content
    )
}
