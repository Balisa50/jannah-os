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
}
