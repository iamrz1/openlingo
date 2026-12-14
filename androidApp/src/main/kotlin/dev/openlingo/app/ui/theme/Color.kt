package dev.openlingo.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * OpenLingoColors are the design's color tokens. Blue is the action color, gold marks progress,
 * green is right, coral is wrong. A "lip" is the darker color of a button's hard bottom edge.
 */
data class OpenLingoColors(
    val bg: Color,
    val card: Color,
    val line: Color,
    val ink: Color,
    val muted: Color,
    val blue: Color,
    val blueLip: Color,
    val blueDeep: Color,
    val blueSoft: Color,
    val gold: Color,
    val goldLip: Color,
    val green: Color,
    val greenLip: Color,
    val greenSoft: Color,
    val coral: Color,
    val coralLip: Color,
    val coralSoft: Color,
    val goldSoft: Color,
    val goldDeep: Color,
)

val LightColors = OpenLingoColors(
    bg = Color(0xFFF3F7FC),
    card = Color(0xFFFFFFFF),
    line = Color(0xFFD6E0EC),
    ink = Color(0xFF14202E),
    muted = Color(0xFF5B6B80),
    blue = Color(0xFF1E6FD9),
    blueLip = Color(0xFF1556A8),
    blueDeep = Color(0xFF11457E),
    blueSoft = Color(0xFFE3EEFC),
    gold = Color(0xFFF5B21B),
    goldLip = Color(0xFFC98A00),
    green = Color(0xFF2FA564),
    greenLip = Color(0xFF1F7A48),
    greenSoft = Color(0xFFDDF4E7),
    coral = Color(0xFFE5484D),
    coralLip = Color(0xFFB8262B),
    coralSoft = Color(0xFFFDE6E7),
    goldSoft = Color(0xFFFFF3D1),
    goldDeep = Color(0xFF7A5400),
)

val DarkColors = OpenLingoColors(
    bg = Color(0xFF0E1620),
    card = Color(0xFF16212E),
    line = Color(0xFF2A3A4D),
    ink = Color(0xFFE6EDF5),
    muted = Color(0xFF9AABBF),
    blue = Color(0xFF3D86E8),
    blueLip = Color(0xFF1F5BB0),
    blueDeep = Color(0xFF9CC4F5),
    blueSoft = Color(0xFF1B2E45),
    gold = Color(0xFFF5B21B),
    goldLip = Color(0xFFA87200),
    green = Color(0xFF3DB872),
    greenLip = Color(0xFF1F7A48),
    greenSoft = Color(0xFF163527),
    coral = Color(0xFFEE5A5F),
    coralLip = Color(0xFFA32228),
    coralSoft = Color(0xFF3A1D20),
    goldSoft = Color(0xFF3A2E10),
    goldDeep = Color(0xFFF3CC6B),
)

val LocalOpenLingoColors = staticCompositionLocalOf { LightColors }

/** OL gives screens access to the design tokens, next to MaterialTheme. */
object OL {
    val colors: OpenLingoColors
        @Composable
        @ReadOnlyComposable
        get() = LocalOpenLingoColors.current
}

@Composable
fun ProvideOpenLingoColors(colors: OpenLingoColors, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalOpenLingoColors provides colors, content = content)
}
