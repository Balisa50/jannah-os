package com.jannahos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NextPrayerCardTest {
    private val today = mapOf("fajr" to 100L, "dhuhr" to 200L, "asr" to 300L, "maghrib" to 400L, "isha" to 500L)

    @Test
    fun pointsAtTheComingPrayer() {
        assertEquals("fajr" to 100L, NextPrayerCard.next(today, 1_100L, 50L))
        assertEquals("asr" to 300L, NextPrayerCard.next(today, 1_100L, 200L))
        assertEquals("fajr" to 1_100L, NextPrayerCard.next(today, 1_100L, 600L))
        assertNull(NextPrayerCard.next(emptyMap(), null, 0L))
    }
}
