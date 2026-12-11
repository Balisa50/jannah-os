package com.jannahos.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * SIRAJ palette: cool neutral near-black surfaces and a single calm green accent.
 * No warm browns, no gradients. Token names are older than the palette (Cream was
 * once the light canvas, Orange the old accent); read Cream as "canvas", Ink as
 * "text" and Orange as "accent".
 */
object JannahColors {

    // Canvas and surfaces: neutral, slightly cool, never pure black.
    val Cream      = Color(0xFF0D0F12)
    val Card       = Color(0xFF161A1F)
    val Surface    = Color(0xFF14171B)
    val SurfaceAlt = Color(0xFF1C2127)

    // Accent: one calm green.
    val Orange     = Color(0xFF2FBF8F)
    val OrangeSoft = Color(0xFF123528)
    val OrangeDeep = Color(0xFF5FD3AA)   // labels and small accents on dark

    // Text.
    val Ink    = Color(0xFFF2F4F5)
    val Body   = Color(0xFFC9CFD6)
    val Muted  = Color(0xFF9AA3AD)
    val Faint  = Color(0xFF5E6670)

    val Border  = Color(0xFF232931)
    val Divider = Color(0xFF1B2026)

    val Success  = Color(0xFF7EE2A8)
    val Danger   = Color(0xFFF08070)
    val OnOrange = Color(0xFF06140F)

    // Legacy aliases
    val Void = Cream; val Deep = Cream; val Elevated = Card
    val Ivory = Ink; val Gold = Orange; val GoldDeep = OrangeDeep; val GoldInk = OnOrange
    val Emerald = Success; val Crimson = Danger; val Accent = Orange; val AccentInk = OnOrange
    val DayBg = Cream; val DaySurface = Card; val DayText = Ink; val DayMuted = Muted
    val NightBg = Cream; val NightSurface = Card; val NightText = Ink; val NightMuted = Muted
    val GlassTop = Color(0x14FFFFFF); val GlassBottom = Color(0x0AFFFFFF)
    val GlassEdgeTop = Color(0x1AFFFFFF); val GlassEdgeBot = Color(0x0AFFFFFF)
}
