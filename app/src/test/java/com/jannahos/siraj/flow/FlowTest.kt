package com.jannahos.siraj.flow

import com.jannahos.siraj.layer.ProtectedWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FlowTest {
    private val m = 60_000L

    @Test
    fun focusEndsAtIqamahMinusWalkAndReleasesAfterPrayer() {
        val asr = ProtectedWindow(ProtectedWindow.Kind.SALAH, "Asr", start = 100 * m, end = 140 * m)
        val p = FocusUntilSalah.plan(asr, iqamah = 115 * m, walkMinutes = 5, afterPrayerMinutes = 15, now = 60 * m)!!
        assertEquals("Asr", p.prayer)
        assertEquals(110 * m, p.focusEnd)
        assertEquals(130 * m, p.releaseAt)
    }

    @Test
    fun focusNeverEndsInThePastOrAfterIqamahHasPassed() {
        val w = ProtectedWindow(ProtectedWindow.Kind.SALAH, "Asr", 100 * m, 140 * m)
        // Started 2 minutes before iqamah with a 5-minute walk: end one minute from now.
        assertEquals(114 * m, FocusUntilSalah.plan(w, 115 * m, 5, 15, now = 113 * m)!!.focusEnd)
        assertNull(FocusUntilSalah.plan(w, 115 * m, 5, 15, now = 116 * m))
        assertNull(FocusUntilSalah.plan(null, 115 * m, 5, 15, now = 60 * m))
    }

    @Test
    fun parkedLinesExpire() {
        assertTrue(ParkIt.isFresh(savedAt = 0L, now = 60 * m))
        assertFalse(ParkIt.isFresh(savedAt = 0L, now = 9 * 60 * m))
        assertFalse(ParkIt.isFresh(savedAt = 10 * m, now = 0L))
    }

    @Test
    fun accountEntriesEraseAfterSevenDays() {
        val keys = listOf("morning:2026-12-01", "evening:2026-12-02", "morning:2026-12-08", "enabled")
        assertEquals(listOf("morning:2026-12-01", "evening:2026-12-02"), DailyTerms.expiredKeys(keys, "2026-12-09"))
    }

    @Test
    fun istikharaSkipsTheDislikedTimesAfterFajrAndAsr() {
        fun w(name: String, start: Long) = ProtectedWindow(ProtectedWindow.Kind.SALAH, name, start * m, (start + 30) * m)
        val day = listOf(w("Fajr", 300), w("Dhuhr", 720), w("Asr", 930), w("Maghrib", 1080), w("Isha", 1170))
        assertEquals("Dhuhr", Istikhara.nextSlot(day, now = 290 * m)!!.prayer)
        assertEquals("Maghrib", Istikhara.nextSlot(day, now = 800 * m)!!.prayer)
        assertNull(Istikhara.nextSlot(day, now = 1200 * m))
    }

    @Test
    fun aLiveDeedWinsAndARetiredOneGivesWayToTheRoleLine() {
        val student = DayPlan.Role.STUDENT
        assertEquals("After Fajr: read one page", DayPlan.lineFor(student, "Fajr", "read one page", habit = false))
        assertEquals("After salah: ${student.after["fajr"]}", DayPlan.lineFor(student, "Fajr", "read one page", habit = true))
        assertNull(DayPlan.lineFor(DayPlan.Role.NONE, "Fajr", "", habit = false))
    }

    @Test
    fun theHabitQuestionComesRoundEveryFourteenShowings() {
        assertFalse(DayPlan.dueForCheck(0))
        assertFalse(DayPlan.dueForCheck(13))
        assertTrue(DayPlan.dueForCheck(14))
        assertTrue(DayPlan.dueForCheck(28))
    }
}
