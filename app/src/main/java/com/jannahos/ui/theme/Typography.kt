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
val Sans = FontFamily(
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

val Serif = FontFamily(
    Font(R.font.newsreader_regular, FontWeight.Light),
    Font(R.font.newsreader_regular, FontWeight.Normal),
    Font(R.font.newsreader_medium, FontWeight.Medium),
    Font(R.font.newsreader_medium, FontWeight.SemiBold),
    Font(R.font.newsreader_medium, FontWeight.Bold)
)

/** Older code calls the interface face Barlow; it is now the sans above. */
val Barlow = Sans

object JannahType {

    /** The one big number on a screen: light, tight, tabular. */
    val hero = TextStyle(
        fontFamily = Sans,
        fontSize = 96.sp,
        fontWeight = FontWeight.Light,
        letterSpacing = (-3).sp,
        lineHeight = 100.sp,
        fontFeatureSettings = "tnum"
    )

    val display = TextStyle(
        fontFamily = Serif,
        fontSize = 40.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = (-0.5).sp,
        lineHeight = 46.sp
    )

    val title = TextStyle(
        fontFamily = Serif,
        fontSize = 26.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = (-0.2).sp,
        lineHeight = 32.sp
    )

    val titleItalic = TextStyle(
        fontFamily = Serif,
        fontSize = 26.sp,
        fontWeight = FontWeight.Normal,
        fontStyle = FontStyle.Normal,
        lineHeight = 32.sp
    )

    val eyebrow = TextStyle(
        fontFamily = Sans,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.6.sp
    )

    val body = TextStyle(
        fontFamily = Sans,
        fontSize = 17.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 25.sp
    )
    val bodySmall = TextStyle(
        fontFamily = Sans,
        fontSize = 15.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 21.sp
    )
    val caption = TextStyle(
        fontFamily = Sans,
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 19.sp
    )
    val micro = TextStyle(
        fontFamily = Sans,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.4.sp
    )
    val button = TextStyle(
        fontFamily = Sans,
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.1.sp
    )

    val arabic = TextStyle(
        fontSize = 28.sp,
        lineHeight = 52.sp,
        textAlign = TextAlign.Center
    )
    val arabicLarge = TextStyle(
        fontSize = 34.sp,
        lineHeight = 64.sp,
        textAlign = TextAlign.Center
    )

    val screenTitle = title; val section = eyebrow; val primary = body
    val secondary = bodySmall; val tertiary = caption
}
