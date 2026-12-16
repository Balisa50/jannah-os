package com.jannahos.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.em
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

private val scheme = darkColorScheme(
    background = JannahColors.Cream,
    surface = JannahColors.Surface,
    surfaceVariant = JannahColors.SurfaceAlt,
    onBackground = JannahColors.Ink,
    onSurface = JannahColors.Ink,
    onSurfaceVariant = JannahColors.Muted,
    primary = JannahColors.Orange,
    onPrimary = JannahColors.OnOrange,
    secondary = JannahColors.OrangeDeep,
    onSecondary = JannahColors.OnOrange,
    error = JannahColors.Danger,
    outline = JannahColors.Border,
    outlineVariant = JannahColors.Divider
)

private val defaults = Typography()
private val typography = Typography(
    displayLarge = defaults.displayLarge.copy(fontFamily = Barlow),
    displayMedium = defaults.displayMedium.copy(fontFamily = Barlow),
    displaySmall = defaults.displaySmall.copy(fontFamily = Barlow),
    headlineLarge = defaults.headlineLarge.copy(fontFamily = Barlow),
    headlineMedium = defaults.headlineMedium.copy(fontFamily = Barlow),
    headlineSmall = defaults.headlineSmall.copy(fontFamily = Barlow),
    titleLarge = defaults.titleLarge.copy(fontFamily = Barlow),
    titleMedium = defaults.titleMedium.copy(fontFamily = Barlow),
    titleSmall = defaults.titleSmall.copy(fontFamily = Barlow),
    bodyLarge = defaults.bodyLarge.copy(fontFamily = Barlow),
    bodyMedium = defaults.bodyMedium.copy(fontFamily = Barlow),
    bodySmall = defaults.bodySmall.copy(fontFamily = Barlow),
    labelLarge = defaults.labelLarge.copy(fontFamily = Barlow),
    labelMedium = defaults.labelMedium.copy(fontFamily = Barlow),
    labelSmall = defaults.labelSmall.copy(fontFamily = Barlow)
)

@Composable
fun JannahTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = typography) {
        // Line height follows the text's own size. Material's fixed 24sp made big titles overlap when they wrapped.
        CompositionLocalProvider(LocalTextStyle provides LocalTextStyle.current.copy(lineHeight = 1.25.em)) {
            Box(Modifier.fillMaxSize().background(JannahColors.Cream)) { content() }
        }
    }
}
