package com.jannahos

/** Countdown text shared by Today and the prayer screen. */
object SalahClock {
    /** Pure: "1:42:10" with hours, "07:32" under an hour. Never negative. */
    fun hms(ms: Long): String {
        val total = (ms.coerceAtLeast(0L) + 999L) / 1000L
        val h = total / 3600; val m = (total % 3600) / 60; val s = total % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }
}
