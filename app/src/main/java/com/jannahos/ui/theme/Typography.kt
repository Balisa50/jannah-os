package com.jannahos.ui.theme

import com.jannahos.R
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp

/**
 * SIRAJ type system. A clean, warm sans for the interface and an elegant serif for headings
 * and key moments. Both SIL OFL 1.1 (licenses/DMSans-OFL.txt, licenses/Newsreader-OFL.txt).
 */
private val DmSans = FontFamily(
    Font(R.font.dm_sans_light, FontWeight.Light),
    Font(R.font.dm_sans_light, FontWeight.ExtraLight),
    Font(R.font.dm_sans_light, FontWeight.Thin),
    Font(R.font.dm_sans_regular, FontWeight.Normal),
    Font(R.font.dm_sans_medium, FontWeight.Medium),
    Font(R.font.dm_sans_semibold, FontWeight.SemiBold),
    Font(R.font.dm_sans_semibold, FontWeight.Bold),
    Font(R.font.dm_sans_semibold, FontWeight.ExtraBold),
    Font(R.font.dm_sans_semibold, FontWeight.Black)
)

private val Newsreader = FontFamily(
    Font(R.font.newsreader_regular, FontWeight.Light),
    Font(R.font.newsreader_regular, FontWeight.Normal),
    Font(R.font.newsreader_medium, FontWeight.Medium),
    Font(R.font.newsreader_medium, FontWeight.SemiBold),
    Font(R.font.newsreader_medium, FontWeight.Bold)
)

/** The Arabic counterparts: IBM Plex Sans Arabic for the interface, Noto Naskh Arabic for headings. Both SIL OFL 1.1. */
private val PlexArabic = FontFamily(
    Font(R.font.plex_arabic_light, FontWeight.Light),
    Font(R.font.plex_arabic_regular, FontWeight.Normal),
    Font(R.font.plex_arabic_medium, FontWeight.Medium),
    Font(R.font.plex_arabic_semibold, FontWeight.SemiBold)
)
private val NaskhArabic = FontFamily(Font(R.font.naskh_arabic_medium, FontWeight.Medium))

// Read live, so switching language switches the typeface with it.
val Sans: FontFamily get() = if (com.jannahos.Lang.rtl) PlexArabic else DmSans
val Serif: FontFamily get() = if (com.jannahos.Lang.rtl) NaskhArabic else Newsreader

/** Older code calls the interface face Barlow; it is now the sans above. */
val Barlow: FontFamily get() = Sans

object JannahType {

    /** The one big number on a screen: light, tight, tabular. */
    val hero get() = TextStyle(
        fontFamily = Sans,
        fontSize = 96.sp,
        fontWeight = FontWeight.Light,
        letterSpacing = (-3).sp,
        lineHeight = 100.sp,
        fontFeatureSettings = "tnum"
    )

    val display get() = TextStyle(
        fontFamily = Serif,
        fontSize = 40.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = (-0.5).sp,
        lineHeight = 46.sp
    )

    val title get() = TextStyle(
        fontFamily = Serif,
        fontSize = 26.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = (-0.2).sp,
        lineHeight = 32.sp
    )

    val titleItalic get() = TextStyle(
        fontFamily = Serif,
        fontSize = 26.sp,
        fontWeight = FontWeight.Normal,
        fontStyle = FontStyle.Normal,
        lineHeight = 32.sp
    )

    val eyebrow get() = TextStyle(
        fontFamily = Sans,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.6.sp
    )

    val body get() = TextStyle(
        fontFamily = Sans,
        fontSize = 17.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 25.sp
    )
    val bodySmall get() = TextStyle(
        fontFamily = Sans,
        fontSize = 15.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 21.sp
    )
    val caption get() = TextStyle(
        fontFamily = Sans,
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 19.sp
    )
    val micro get() = TextStyle(
        fontFamily = Sans,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.4.sp
    )
    val button get() = TextStyle(
        fontFamily = Sans,
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.1.sp
    )

    val arabic get() = TextStyle(
        fontSize = 28.sp,
        lineHeight = 52.sp,
        textAlign = TextAlign.Center
    )
    val arabicLarge get() = TextStyle(
        fontSize = 34.sp,
        lineHeight = 64.sp,
        textAlign = TextAlign.Center
    )

}
