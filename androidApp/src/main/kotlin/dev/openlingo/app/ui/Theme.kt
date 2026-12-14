package dev.openlingo.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import dev.openlingo.app.ui.theme.DarkColors
import dev.openlingo.app.ui.theme.LightColors
import dev.openlingo.app.ui.theme.OpenLingoColors
import dev.openlingo.app.ui.theme.OpenLingoTypography
import dev.openlingo.app.ui.theme.ProvideOpenLingoColors

/**
 * OpenLingoTheme applies the app's own look. It does not use Material You colors on purpose, so the app
 * keeps its identity on every phone.
 */
@Composable
fun OpenLingoTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val colors = if (dark) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colors.toMaterial(dark),
        typography = OpenLingoTypography,
    ) {
        ProvideOpenLingoColors(colors, content)
    }
}

private fun OpenLingoColors.toMaterial(dark: Boolean) =
    if (dark) {
        darkColorScheme(
            primary = blue,
            onPrimary = Color.White,
            primaryContainer = blueSoft,
            onPrimaryContainer = blueDeep,
            secondary = gold,
            onSecondary = Color.Black,
            background = bg,
            onBackground = ink,
            surface = card,
            onSurface = ink,
            surfaceVariant = blueSoft,
            onSurfaceVariant = muted,
            surfaceContainerLow = card,
            surfaceContainer = card,
            surfaceContainerHigh = card,
            surfaceContainerHighest = card,
            outline = line,
            outlineVariant = line,
            error = coral,
            onError = Color.White,
            errorContainer = coralSoft,
            onErrorContainer = coralLip,
        )
    } else {
        lightColorScheme(
            primary = blue,
            onPrimary = Color.White,
            primaryContainer = blueSoft,
            onPrimaryContainer = blueDeep,
            secondary = gold,
            onSecondary = Color.Black,
            background = bg,
            onBackground = ink,
            surface = card,
            onSurface = ink,
            surfaceVariant = blueSoft,
            onSurfaceVariant = muted,
            surfaceContainerLow = card,
            surfaceContainer = card,
            surfaceContainerHigh = card,
            surfaceContainerHighest = card,
            outline = line,
            outlineVariant = line,
            error = coral,
            onError = Color.White,
            errorContainer = coralSoft,
            onErrorContainer = coralLip,
        )
    }
