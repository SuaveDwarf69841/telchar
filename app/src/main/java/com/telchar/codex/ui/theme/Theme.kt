package com.telchar.codex.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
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
    /** Secondary text. 6.6:1 on panels, so labels stay easy to read at a glance. */
    val Muted = Color(0xFF9AA6B4)
    /** Least important text, still above the 4.5:1 WCAG AA line on every panel. */
    val Faint = Color(0xFF7C8999)
    /** Long-form reading text: a touch softer than headings so a paragraph doesn't glare. */
    val Body = Color(0xFFCBD5DF)
}

/** One spacing scale for every screen, so gaps read as a rhythm instead of noise. */
object Space {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    /** Side margin of screen content. */
    val gutter = 16.dp
}

/**
 * True when the phone's "Remove animations" setting is on (animator scale 0). Looping pulses
 * and celebratory pops stay still then, since constant motion pulls focus away from reading.
 */
@Composable
fun rememberReduceMotion(): Boolean {
    val ctx = LocalContext.current
    val system = remember(ctx) {
        runCatching { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
    }
    return system || com.telchar.codex.data.Comfort.stillMotion.value
}

val Mono = FontFamily.Monospace

private val TelcharTypography = Typography(
    displaySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Light, fontSize = 34.sp, lineHeight = 38.sp, letterSpacing = 1.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, lineHeight = 30.sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 21.sp, lineHeight = 26.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, lineHeight = 24.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp, letterSpacing = 0.1.sp),
    titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 19.sp, letterSpacing = 0.1.sp),
    // reading text: generous line height (about 1.5x) keeps the eye on the line it is reading
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 17.sp, lineHeight = 26.sp, letterSpacing = 0.15.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 15.sp, lineHeight = 23.sp, letterSpacing = 0.15.sp),
    // small print (update notes, achievement blurbs): set here so it matches the ramp instead of Material's 12sp default
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 13.5.sp, lineHeight = 20.sp, letterSpacing = 0.2.sp),
    labelLarge = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Medium, fontSize = 13.sp, letterSpacing = 0.5.sp),
    labelMedium = TextStyle(fontFamily = Mono, fontSize = 12.sp, letterSpacing = 0.5.sp),
    labelSmall = TextStyle(fontFamily = Mono, fontSize = 11.5.sp, lineHeight = 15.sp, letterSpacing = 0.6.sp),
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
    surfaceContainerLow = Forge.Deep,
    surfaceContainerHighest = Forge.PanelHi,
)

@Composable
fun TelcharTheme(content: @Composable () -> Unit) {
    // "Larger text" scales every sp on top of the phone's own font size setting
    val density = androidx.compose.ui.platform.LocalDensity.current
    val scale = if (com.telchar.codex.data.Comfort.largeText.value) 1.15f else 1f
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density, density.fontScale * scale),
    ) {
        MaterialTheme(colorScheme = telcharColors(), typography = TelcharTypography, content = content)
    }
}
