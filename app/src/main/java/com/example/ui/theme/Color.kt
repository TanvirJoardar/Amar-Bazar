package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

data class BazarColors(
    val bg: Color,
    val card: Color,
    val tx: Color,
    val mu: Color,
    val pr: Color,
    val pr2: Color,
    val ac: Color,
    val rd: Color,
    val bd: Color,
    val deleteBg: Color,
    val heroGradient: Brush = Brush.linearGradient(
        colors = listOf(Color(0xFF0F9D68), Color(0xFF087A50))
    )
)

val LightBazarColors = BazarColors(
    bg = Color(0xFFF4F7F5),
    card = Color(0xFFFFFFFF),
    tx = Color(0xFF14231C),
    mu = Color(0xFF6B7C74),
    pr = Color(0xFF0F9D68),
    pr2 = Color(0xFFD9F3E8),
    ac = Color(0xFFF59E0B),
    rd = Color(0xFFE5484D),
    bd = Color(0xFFE2E9E5),
    deleteBg = Color(0xFFFDE8E8)
)

val DarkBazarColors = BazarColors(
    bg = Color(0xFF0E1512),
    card = Color(0xFF17211C),
    tx = Color(0xFFE8F1EC),
    mu = Color(0xFF8FA299),
    pr = Color(0xFF2FC58A),
    pr2 = Color(0xFF17352A),
    ac = Color(0xFFF59E0B),
    rd = Color(0xFFE5484D),
    bd = Color(0xFF25332C),
    deleteBg = Color(0xFF381E1F)
)

val LocalBazarColors = staticCompositionLocalOf { LightBazarColors }

object BazarTheme {
    val colors: BazarColors
        @Composable
        @ReadOnlyComposable
        get() = LocalBazarColors.current
}
