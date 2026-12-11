package com.jannahos.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor

/**
 * One flat canvas for every prayer: the time of day is shown in words and numbers,
 * not by tinting the screen. The enum stays so callers can still ask for a prayer's
 * Arabic name; every tone draws the same neutral canvas with the green accent.
 */
enum class PrayerTone(val glow: Color, val mid: Color, val base: Color, val accent: Color) {
    Fajr(JannahColors.Orange, JannahColors.Cream, JannahColors.Cream, JannahColors.OrangeDeep),
    Dhuhr(JannahColors.Orange, JannahColors.Cream, JannahColors.Cream, JannahColors.OrangeDeep),
    Asr(JannahColors.Orange, JannahColors.Cream, JannahColors.Cream, JannahColors.OrangeDeep),
    Maghrib(JannahColors.Orange, JannahColors.Cream, JannahColors.Cream, JannahColors.OrangeDeep),
    Isha(JannahColors.Orange, JannahColors.Cream, JannahColors.Cream, JannahColors.OrangeDeep);

    @Suppress("UNUSED_PARAMETER")
    fun brush(width: Float, height: Float, fromLeft: Boolean = false): Brush = SolidColor(base)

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
