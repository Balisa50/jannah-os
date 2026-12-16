package com.jannahos

import com.jannahos.PrayerLog.Miss
import com.jannahos.PrayerLog.Reason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrayerLogTest {
    private val day = 24L * 60 * 60_000L
    private val now = 100 * day

    @Test
    fun theHardestPrayerIsTheOneMissedMostThisMonth() {
        val misses = listOf(
            Miss("Asr", now - 2 * day, Reason.WORK), Miss("Asr", now - 5 * day, Reason.WORK),
            Miss("Fajr", now - 3 * day, Reason.ASLEEP), Miss("Isha", now - 60 * day, Reason.FORGOT)
        )
        assertEquals("asr", PrayerLog.weakPrayer(misses, now))
        assertNull(PrayerLog.weakPrayer(listOf(Miss("Fajr", now - day, Reason.ASLEEP)), now))
        assertEquals(Reason.WORK, PrayerLog.usualReason(misses, "Asr", now))
    }

    @Test
    fun answersShapeHowEachPrayerIsHandled() {
        val asleep = PrayerLog.adapt(listOf(Miss("Fajr", now - day, Reason.ASLEEP)), "Fajr", now)
        assertTrue(asleep.loud); assertFalse(asleep.early); assertFalse(asleep.nudges)
        val forgot = PrayerLog.adapt(listOf(Miss("Dhuhr", now - day, Reason.FORGOT)), "Dhuhr", now)
        assertTrue(forgot.early); assertTrue(forgot.nudges)
        val old = PrayerLog.adapt(listOf(Miss("Dhuhr", now - 40 * day, Reason.FORGOT)), "Dhuhr", now)
        assertFalse(old.early)
    }

    /** Seen on a real phone: at Isha it asked what happened with Maghrib. */
    @Test
    fun anOldPrayerIsNeverAskedAboutOnceTheNextBegins() {
        val h = 3_600_000L
        val adhans = listOf(6 * h, 13 * h, 16 * h, 19 * h, 20 * h)
        assertTrue("Maghrib at Isha", PrayerLog.outdated(19 * h, adhans, 20 * h))
        assertFalse("Fajr mid-morning", PrayerLog.outdated(6 * h, adhans, 10 * h))
        assertTrue("Fajr at Dhuhr", PrayerLog.outdated(6 * h, adhans, 13 * h))
        assertFalse("last night's Isha at 2 am", PrayerLog.outdated(-4 * h, adhans, 2 * h))
        assertTrue("last night's Isha at Fajr", PrayerLog.outdated(-4 * h, adhans, 6 * h))
    }

    @Test
    fun theLadderEasesAsTheHabitHolds() {
        assertEquals(PrayerLog.Level.STRONG, PrayerLog.level(0))
        assertEquals(PrayerLog.Level.STRONG, PrayerLog.level(29))
        assertEquals(PrayerLog.Level.STEADY, PrayerLog.level(30))
        assertEquals(PrayerLog.Level.SETTLED, PrayerLog.level(100))
    }

    @Test
    fun thePlanIsRepeatedBack() {
        assertEquals("Your plan: pray Asr at the masjid.", PrayerPlan.line("Asr", PrayerPlan.Place.MASJID))
        assertNull(PrayerPlan.line("Asr", null))
    }
}
