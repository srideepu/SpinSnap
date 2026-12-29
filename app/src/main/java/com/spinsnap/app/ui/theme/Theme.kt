package com.spinsnap.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Amber = Color(0xFFFF9F1C)
val OffWhite = Color(0xFFFAFAFA)
val CardGrey = Color(0xFFF0F0F0)
val DarkText = Color(0xFF1A1A1A)
val DangerRed = Color(0xFFD32F2F)

private val SpinSnapLightColors = lightColorScheme(
    primary = Amber,
    onPrimary = Color.White,
    primaryContainer = Amber,
    onPrimaryContainer = Color.White,
    secondary = Amber,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE0B2),
    onSecondaryContainer = DarkText,
    tertiary = Amber,
    background = OffWhite,
    onBackground = DarkText,
    surface = CardGrey,
    onSurface = DarkText,
    surfaceVariant = CardGrey,
    onSurfaceVariant = DarkText,
    error = DangerRed,
    onError = Color.White
)

@Composable
fun SpinSnapTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SpinSnapLightColors,
        content = content
    )
}
