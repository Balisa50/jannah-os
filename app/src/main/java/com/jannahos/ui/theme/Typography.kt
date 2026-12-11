package com.jannahos.ui.theme

import com.jannahos.R
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp

/** Barlow (SIL OFL 1.1, licenses/Barlow-OFL.txt): one family for every Latin string. */
val Barlow = FontFamily(
    Font(R.font.barlow_light, FontWeight.Light),
    Font(R.font.barlow_light, FontWeight.ExtraLight),
    Font(R.font.barlow_light, FontWeight.Thin),
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_semibold, FontWeight.Bold),
    Font(R.font.barlow_semibold, FontWeight.ExtraBold),
    Font(R.font.barlow_semibold, FontWeight.Black)
)

object JannahType {

    /** The one big number on a screen: light, tight, tabular. */
    val hero = TextStyle(
        fontFamily = Barlow,
        fontSize = 104.sp,
        fontWeight = FontWeight.Light,
        letterSpacing = (-4).sp,
        lineHeight = 104.sp,
        fontFeatureSettings = "tnum"
    )

    val display = TextStyle(
        fontFamily = Barlow,
        fontSize = 44.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = (-0.8).sp,
        lineHeight = 50.sp
    )

    val title = TextStyle(
        fontFamily = Barlow,
        fontSize = 28.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = (-0.2).sp,
        lineHeight = 34.sp
    )

    val titleItalic = TextStyle(
        fontFamily = Barlow,
        fontSize = 28.sp,
        fontWeight = FontWeight.Medium,
        fontStyle = FontStyle.Normal,
        letterSpacing = (-0.2).sp,
        lineHeight = 34.sp
    )

    val eyebrow = TextStyle(
        fontFamily = Barlow,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 3.sp
    )

    val body = TextStyle(
        fontFamily = Barlow,
        fontSize = 16.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 23.sp
    )
    val bodySmall = TextStyle(
        fontFamily = Barlow,
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 19.sp
    )
    val caption = TextStyle(
        fontFamily = Barlow,
        fontSize = 13.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 17.sp
    )
    val micro = TextStyle(
        fontFamily = Barlow,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.6.sp
    )
    val button = TextStyle(
        fontFamily = Barlow,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.3.sp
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
