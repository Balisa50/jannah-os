package com.jannahos.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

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
    // Arabic lays every screen out right to left. Arabic letters fall back to the phone's own
    // Naskh font, which sits well beside DM Sans and Newsreader.
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalLayoutDirection provides
            if (com.jannahos.Lang.rtl) androidx.compose.ui.unit.LayoutDirection.Rtl else androidx.compose.ui.unit.LayoutDirection.Ltr
    ) {
        MaterialTheme(colorScheme = scheme, typography = typography, content = content)
    }
}
