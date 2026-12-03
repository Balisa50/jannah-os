package com.jannahos.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeScreenTest {
    @Test
    fun untilTextReadsNaturally() {
        val m = 60_000L
        assertEquals("now", untilText(30_000L, 0L))
        assertEquals("12 min", untilText(12 * m, 0L))
        assertEquals("1h 05m", untilText(65 * m, 0L))
        assertEquals("now", untilText(0L, 5 * m))
    }

    @Test
    fun prayerCountdownIsZeroPadded() {
        assertEquals("02:14:09", clockCountdown((2 * 3600 + 14 * 60 + 9) * 1000L, 0L))
        assertEquals("00:00:00", clockCountdown(0L, 10_000L))
    }

    @Test
    fun heroCountdownRoundsUpToTheMinute() {
        val m = 60_000L
        assertEquals("1:28", countdownText(88 * m, 0L))
        assertEquals("0:01", countdownText(10_000L, 0L))
        assertEquals("0:00", countdownText(0L, 5 * m))
    }

    @Test
    fun currentPrayerIsTheLastOneCalled() {
        val t = mapOf("fajr" to 100L, "dhuhr" to 200L, "asr" to 300L, "maghrib" to 400L, "isha" to 500L)
        assertEquals("isha", currentPrayerKey(t, 50L))
        assertEquals("fajr", currentPrayerKey(t, 100L))
        assertEquals("asr", currentPrayerKey(t, 350L))
        assertEquals("isha", currentPrayerKey(t, 900L))
    }
}
