package com.jannahos

import com.jannahos.PrayerVibration.Style
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrayerVibrationTest {
    private fun power(s: Style): Double {
        val p = PrayerVibration.patternFor(s, 60_000L)
        return p.timings.indices.sumOf { p.timings[it] * p.amplitudes[it].toDouble() } / p.totalMs
    }

    @Test
    fun everyLevelFillsTheWholeMinute() {
        for (s in Style.values().filter { it != Style.OFF }) for (sec in PrayerVibration.SECONDS_CHOICES) {
            val ms = PrayerVibration.patternFor(s, sec * 1_000L).totalMs
            assertTrue("$s $sec: $ms", ms in sec * 1_000L - 3_000L..sec * 1_000L)
        }
    }

    @Test
    fun levelsGetStrongerInOrder() {
        val levels = listOf(Style.GENTLE, Style.HEAVY_TEXT, Style.RING, Style.CALL).map { power(it) }
        assertEquals(levels.sorted(), levels)
        assertTrue("violent almost never rests", levels.last() > 255 * 0.75)
    }

    @Test
    fun offIsSilentAndPatternsAreWellFormed() {
        assertTrue(PrayerVibration.patternFor(Style.OFF, 60_000L).isEmpty)
        for (s in Style.values()) for (ms in listOf(0L, 5_000L, 60_000L)) {
            val p = PrayerVibration.patternFor(s, ms)
            assertEquals(p.timings.size, p.amplitudes.size)
            assertTrue(p.timings.all { it > 0 } && p.amplitudes.all { it in 0..255 })
        }
    }

    @Test
    fun theChimeIsLoudCleanAndEndsAtIqamah() {
        val pcm = PrayerSound.phrase()
        assertTrue(pcm.maxOf { it.toInt() } in 24_000..32_000)
        assertTrue("no click at either end", Math.abs(pcm.first().toInt()) < 200 && Math.abs(pcm.last().toInt()) < 200)
        assertTrue(pcm.size * 1000L / PrayerSound.SAMPLE_RATE < PrayerSound.CHIME_EVERY_MS)
        val m = 60_000L
        assertEquals(15 * m, PrayerSound.chimeAt(0L, 20 * m))
        // Maghrib's iqamah can follow within minutes: the chime waits for the adhan alert.
        assertEquals(65_000L, PrayerSound.chimeAt(0L, 5 * m))
        assertNull(PrayerSound.chimeAt(0L, m))
    }
}
