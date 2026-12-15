package com.jannahos.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.launch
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
private val typography get() = Typography(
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

/** Changes the language with a short fade, so the mirrored layout never snaps into place in view. */
val LocalLanguageSwitch = androidx.compose.runtime.staticCompositionLocalOf<(com.jannahos.Lang.Language) -> Unit> { {} }

@Composable
fun JannahTheme(content: @Composable () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val alpha = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(1f) }
    val switch: (com.jannahos.Lang.Language) -> Unit = androidx.compose.runtime.remember(scope) {
        { l ->
            scope.launch {
                alpha.animateTo(0f, androidx.compose.animation.core.tween(140))
                com.jannahos.Lang.set(ctx, l)
                // Let the new layout settle while nothing is visible.
                repeat(2) { androidx.compose.runtime.withFrameNanos { } }
                alpha.animateTo(1f, androidx.compose.animation.core.tween(240))
                com.jannahos.SirajWidget.refreshAll(ctx)
            }
        }
    }
    // Arabic lays every screen out right to left. Arabic letters fall back to the phone's own
    // Naskh font, which sits well beside DM Sans and Newsreader.
    androidx.compose.runtime.CompositionLocalProvider(
        LocalLanguageSwitch provides switch,
        androidx.compose.ui.platform.LocalLayoutDirection provides
            if (com.jannahos.Lang.rtl) androidx.compose.ui.unit.LayoutDirection.Rtl else androidx.compose.ui.unit.LayoutDirection.Ltr
    ) {
        MaterialTheme(colorScheme = scheme, typography = typography) {
            androidx.compose.foundation.layout.Box(
                Modifier.fillMaxSize().background(JannahColors.Cream).graphicsLayer { this.alpha = alpha.value }
            ) { content() }
        }
    }
}
