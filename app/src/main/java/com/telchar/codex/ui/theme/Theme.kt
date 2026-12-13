package com.telchar.codex.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object Forge {
    val Void = Color(0xFF07090D)
    val Deep = Color(0xFF0B1016)
    val Panel = Color(0xFF0F161E)
    val PanelHi = Color(0xFF16202B)
    val Line = Color(0xFF223040)
    val LineHi = Color(0xFF2F4357)
    /** The lead accent. A spark crate can swap it for another metal's glow (see BenchFeel.kt). */
    var glow by mutableStateOf(Color(0xFF5FE3D6))
    val Mithril: Color get() = glow
    val MithrilDim = Color(0xFF2B6F69)
    val Ember = Color(0xFFFF9A3D)
    val Gold = Color(0xFFE8C46A)
    val Silver = Color(0xFFD9E2EA)
    val Rose = Color(0xFFF08BA0)
    val Text = Color(0xFFE8EEF4)
    val Muted = Color(0xFF8A97A6)
    val Faint = Color(0xFF5A6675)
}

val Mono = FontFamily.Monospace

private val TelcharTypography = Typography(
    displaySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Light, fontSize = 34.sp, lineHeight = 38.sp, letterSpacing = 1.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, lineHeight = 30.sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 21.sp, lineHeight = 26.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, lineHeight = 24.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 21.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 21.sp),
    labelLarge = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Medium, fontSize = 13.sp, letterSpacing = 0.5.sp),
    labelMedium = TextStyle(fontFamily = Mono, fontSize = 12.sp, letterSpacing = 0.5.sp),
    labelSmall = TextStyle(fontFamily = Mono, fontSize = 11.sp, letterSpacing = 0.6.sp),
)

private fun telcharColors() = darkColorScheme(
    primary = Forge.Mithril,
    onPrimary = Forge.Void,
    secondary = Forge.Ember,
    onSecondary = Forge.Void,
    tertiary = Forge.Gold,
    background = Forge.Void,
    onBackground = Forge.Text,
    surface = Forge.Panel,
    onSurface = Forge.Text,
    surfaceVariant = Forge.PanelHi,
    onSurfaceVariant = Forge.Muted,
    surfaceContainer = Forge.Deep,
    surfaceContainerHigh = Forge.PanelHi,
    outline = Forge.Line,
    outlineVariant = Forge.Line,
)

@Composable
fun TelcharTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = telcharColors(), typography = TelcharTypography, content = content)
}
