package com.jannahos.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * SIRAJ runs on a dark, warm base. The token names are older than the palette
 * (Cream was once the light canvas); they now hold the dark values so every screen
 * moved to the new direction at once. Read Cream as "canvas" and Ink as "text".
 */
object JannahColors {

    // Canvas: warm near-black, never pure black.
    val Cream      = Color(0xFF0C0A09)
    val Card       = Color(0xFF171311)
    val Surface    = Color(0xFF14110F)
    val SurfaceAlt = Color(0xFF1F1A17)

    // Ember accent, lifted for contrast on the dark base.
    val Orange     = Color(0xFFE0743A)
    val OrangeSoft = Color(0xFF2A1A12)
    val OrangeDeep = Color(0xFFF2A24A)   // used for eyebrows and small labels

    // Text: warm off-white down to faint.
    val Ink    = Color(0xFFF5EFE8)
    val Body   = Color(0xFFD9CFC5)
    val Muted  = Color(0xFF9A8F86)
    val Faint  = Color(0xFF675E57)

    val Border  = Color(0xFF2E2723)
    val Divider = Color(0xFF221C19)

    val Success  = Color(0xFF7EE2A8)
    val Danger   = Color(0xFFF08070)
    val OnOrange = Color(0xFF140D0A)

    // Legacy aliases
    val Void = Cream; val Deep = Cream; val Elevated = Card
    val Ivory = Ink; val Gold = Orange; val GoldDeep = OrangeDeep; val GoldInk = OnOrange
    val Emerald = Success; val Crimson = Danger; val Accent = Orange; val AccentInk = OnOrange
    val DayBg = Cream; val DaySurface = Card; val DayText = Ink; val DayMuted = Muted
    val NightBg = Cream; val NightSurface = Card; val NightText = Ink; val NightMuted = Muted
    val GlassTop = Color(0x14FFFFFF); val GlassBottom = Color(0x0AFFFFFF)
    val GlassEdgeTop = Color(0x1AFFFFFF); val GlassEdgeBot = Color(0x0AFFFFFF)
}
