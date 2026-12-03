package com.jannahos.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * The app breathes with the day: the canvas takes the colour of the current prayer.
 * Fajr dawn grey, Dhuhr high sky, Asr amber, Maghrib red, Isha night blue.
 * Every stop is dark enough at the bottom that white text stays readable.
 */
enum class PrayerTone(val glow: Color, val mid: Color, val base: Color, val accent: Color) {
    Fajr(Color(0xFF8A93A6), Color(0xFF3B4253), Color(0xFF101218), Color(0xFFC9D3E6)),
    Dhuhr(Color(0xFF5FA7C9), Color(0xFF1F5672), Color(0xFF0A1A24), Color(0xFFBFE6F5)),
    Asr(Color(0xFFF2A24A), Color(0xFFC2410C), Color(0xFF5B1D0A), Color(0xFFFFD9A8)),
    Maghrib(Color(0xFFE5574A), Color(0xFF8E1B2C), Color(0xFF2A0710), Color(0xFFFFC2B8)),
    Isha(Color(0xFF2A2F66), Color(0xFF12142E), Color(0xFF07070F), Color(0xFFB9C0FF));

    /** Radial wash from the top corner, like light coming in at that hour. */
    fun brush(width: Float, height: Float, fromLeft: Boolean = this == Isha || this == Fajr): Brush =
        Brush.radialGradient(
            colorStops = arrayOf(0f to glow, 0.45f to mid, 1f to base),
            center = Offset(if (fromLeft) width * 0.2f else width * 0.8f, 0f),
            radius = maxOf(width, height) * 1.05f
        )

    companion object {
        /** Maps a prayer name ("Fajr", "Sunrise", "Dhuhr", "Jumu'ah", ...) to its tone. */
        fun of(prayerName: String?): PrayerTone = when (prayerName?.lowercase()?.trim()) {
            "fajr", "sunrise", "shuruq", "tahajjud" -> Fajr
            "dhuhr", "zuhr", "jumuah", "jumu'ah", "jummah" -> Dhuhr
            "asr" -> Asr
            "maghrib" -> Maghrib
            "isha" -> Isha
            else -> Isha
        }

        val arabicName = mapOf(
            Fajr to "الفجر", Dhuhr to "الظهر", Asr to "العصر", Maghrib to "المغرب", Isha to "العشاء"
        )
    }
}
