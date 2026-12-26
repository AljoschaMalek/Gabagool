package com.gabagool.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gabagool.app.R

// Paper and ink. Everything in the app is built from these few.
val Paper = Color(0xFFF6EBDD)
val LabelPaper = Color(0xFFFFF8EE)
val Ink = Color(0xFF2A0E10)
val InkSoft = Color(0xFF7A5350)
val Hairline = Color(0xFFDCC4B2)
val Oxblood = Color(0xFF8E2B2D)
val OverRed = Color(0xFFB3261E)

// Little Gabe, same values as the launcher icon.
val SalamiMeat = Color(0xFFB23B3B)
val SalamiRim = Color(0xFF6E1F22)
val SalamiFat = Color(0xFFF6DCD0)
val SalamiCheek = Color(0xFFF28B82)
val SalamiEaten = Color(0xFFC9AD9C)

/** Every Material role is set on purpose: any that are left out fall back to Material's stock purple. */
private val GabagoolColors = lightColorScheme(
    primary = Oxblood,
    onPrimary = LabelPaper,
    primaryContainer = SalamiFat,
    onPrimaryContainer = Ink,
    inversePrimary = SalamiCheek,
    secondary = Ink,
    onSecondary = LabelPaper,
    secondaryContainer = Ink,
    onSecondaryContainer = LabelPaper,
    tertiary = Oxblood,
    onTertiary = LabelPaper,
    tertiaryContainer = SalamiFat,
    onTertiaryContainer = Ink,
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = Paper,
    onSurfaceVariant = InkSoft,
    surfaceTint = LabelPaper,
    inverseSurface = Ink,
    inverseOnSurface = LabelPaper,
    error = OverRed,
    onError = LabelPaper,
    errorContainer = SalamiFat,
    onErrorContainer = OverRed,
    outline = Ink,
    outlineVariant = Hairline,
    scrim = Ink,
    surfaceBright = LabelPaper,
    surfaceDim = Hairline,
    surfaceContainer = LabelPaper,
    surfaceContainerHigh = LabelPaper,
    surfaceContainerHighest = SalamiFat,
    surfaceContainerLow = Paper,
    surfaceContainerLowest = LabelPaper
)

val Archivo = FontFamily(
    Font(R.font.archivo_regular, FontWeight.Normal),
    Font(R.font.archivo_semibold, FontWeight.SemiBold),
    Font(R.font.archivo_extrabold, FontWeight.ExtraBold),
    Font(R.font.archivo_black, FontWeight.Black)
)

/** Archivo with equal-width figures, so columns of numbers line up. */
private fun TextStyle.inArchivo() = copy(fontFamily = Archivo, fontFeatureSettings = "tnum")

private val GabagoolTypography = Typography().run {
    copy(
        displayLarge = displayLarge.inArchivo(),
        displayMedium = displayMedium.inArchivo(),
        displaySmall = displaySmall.inArchivo(),
        headlineLarge = headlineLarge.inArchivo(),
        headlineMedium = headlineMedium.inArchivo(),
        headlineSmall = headlineSmall.inArchivo().copy(fontWeight = FontWeight.Black),
        titleLarge = titleLarge.inArchivo().copy(fontWeight = FontWeight.ExtraBold),
        titleMedium = titleMedium.inArchivo().copy(fontWeight = FontWeight.ExtraBold),
        titleSmall = titleSmall.inArchivo().copy(fontWeight = FontWeight.SemiBold),
        bodyLarge = bodyLarge.inArchivo(),
        bodyMedium = bodyMedium.inArchivo(),
        bodySmall = bodySmall.inArchivo(),
        labelLarge = labelLarge.inArchivo().copy(fontWeight = FontWeight.SemiBold),
        labelMedium = labelMedium.inArchivo().copy(fontWeight = FontWeight.SemiBold),
        labelSmall = labelSmall.inArchivo().copy(fontWeight = FontWeight.Normal)
    )
}

private val Square = RoundedCornerShape(0.dp)
private val GabagoolShapes = Shapes(Square, Square, Square, Square, Square)

@Composable
fun GabagoolTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = GabagoolColors,
        typography = GabagoolTypography,
        shapes = GabagoolShapes,
        content = content
    )
}
