package com.jannahos

import com.jannahos.PrayerVibration.Strength
import com.jannahos.PrayerVibration.Style
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PrayerVibrationTest {
    @Test
    fun callStyleRingsSixTimesAtFullStrength() {
        val p = PrayerVibration.patternFor(Style.CALL, Strength.FULL)
        val rings = p.timings.indices.count { p.amplitudes[it] > 0 }
        assertEquals(6, rings)
        assertTrue(p.amplitudes.filter { it > 0 }.all { it == 255 })
        assertEquals(10_000L, p.totalMs)
    }

    @Test
    fun remindersAreShorterThanTheApproach() {
        for (s in listOf(Style.CALL, Style.HEAVY_TEXT)) {
            assertTrue(PrayerVibration.patternFor(s, Strength.SHORT).totalMs < PrayerVibration.patternFor(s, Strength.FULL).totalMs)
        }
    }

    @Test
    fun offIsSilentAndPatternsAreWellFormed() {
        assertTrue(PrayerVibration.patternFor(Style.OFF, Strength.FULL).isEmpty)
        for (s in Style.values()) for (st in Strength.values()) {
            val p = PrayerVibration.patternFor(s, st)
            assertEquals(p.timings.size, p.amplitudes.size)
            assertTrue(p.timings.all { it > 0 })
            assertTrue(p.amplitudes.all { it in 0..255 })
        }
    }
}
