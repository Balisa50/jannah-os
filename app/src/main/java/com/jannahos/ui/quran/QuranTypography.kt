package com.jannahos.ui.quran

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.jannahos.R
import com.jannahos.ui.theme.JannahColors

/** Quran typography shared by the reader and Smart Notes. Amiri Quran suits the bundled Tanzil Uthmani text. */
object QuranTypography {
    val AmiriQuran = FontFamily(Font(R.font.amiri_quran))

    fun arabic(size: TextUnit = 28.sp) = TextStyle(
        fontFamily = AmiriQuran,
        fontSize = size,
        lineHeight = (size.value * 2.05f).sp,
        textAlign = TextAlign.Justify,
        textDirection = TextDirection.Rtl,
        color = JannahColors.Ink,
        letterSpacing = 0.em
    )
}
