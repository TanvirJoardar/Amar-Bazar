package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

private val LightColorScheme = lightColorScheme(
    primary = LightBazarColors.pr,
    onPrimary = LightBazarColors.card,
    primaryContainer = LightBazarColors.pr2,
    onPrimaryContainer = LightBazarColors.pr,
    secondary = LightBazarColors.ac,
    onSecondary = LightBazarColors.card,
    background = LightBazarColors.bg,
    onBackground = LightBazarColors.tx,
    surface = LightBazarColors.card,
    onSurface = LightBazarColors.tx,
    surfaceVariant = LightBazarColors.bg,
    onSurfaceVariant = LightBazarColors.mu,
    outline = LightBazarColors.bd,
    error = LightBazarColors.rd,
    onError = LightBazarColors.card
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkBazarColors.pr,
    onPrimary = DarkBazarColors.bg,
    primaryContainer = DarkBazarColors.pr2,
    onPrimaryContainer = DarkBazarColors.pr,
    secondary = DarkBazarColors.ac,
    onSecondary = DarkBazarColors.bg,
    background = DarkBazarColors.bg,
    onBackground = DarkBazarColors.tx,
    surface = DarkBazarColors.card,
    onSurface = DarkBazarColors.tx,
    surfaceVariant = DarkBazarColors.bg,
    onSurfaceVariant = DarkBazarColors.mu,
    outline = DarkBazarColors.bd,
    error = DarkBazarColors.rd,
    onError = DarkBazarColors.card
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkBazarColors else LightBazarColors
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalBazarColors provides colors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            content = content
        )
    }
}
