package com.jannahos

/** Display names for prayer keys. (Prayer check-off tracking was removed: SIRAJ does not score worship.) */
object SalahTracker {
    fun label(prayer: String): String = when (prayer) {
        "fajr" -> "Fajr"
        "dhuhr" -> "Dhuhr"
        "asr" -> "Asr"
        "maghrib" -> "Maghrib"
        "isha" -> "Isha"
        else -> prayer
    }
}
