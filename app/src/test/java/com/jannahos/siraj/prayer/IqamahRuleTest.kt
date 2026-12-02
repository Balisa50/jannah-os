package com.jannahos.siraj.prayer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class IqamahRuleTest {
    private fun day(h: Int, m: Int): Calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear(); set(2026, Calendar.DECEMBER, 2, h, m, 0)
    }

    @Test
    fun fixedTimeMatchesTheMasjidBoard() {
        // Ghana example: Isha adhan 18:59, masjid iqamah 19:10.
        val adhan = day(18, 59).timeInMillis
        val iqamah = IqamahRule.resolve(IqamahRule.AtTime(19, 10), adhan, day(0, 0))
        assertEquals(day(19, 10).timeInMillis, iqamah)
    }

    @Test
    fun minutesAfterAdhan() {
        val adhan = day(18, 59).timeInMillis
        assertEquals(day(19, 14).timeInMillis, IqamahRule.resolve(IqamahRule.After(15), adhan, day(0, 0)))
    }

    @Test
    fun fixedTimeBeforeAdhanFallsBackSafely() {
        val adhan = day(19, 20).timeInMillis
        assertEquals(day(19, 30).timeInMillis, IqamahRule.resolve(IqamahRule.AtTime(19, 10), adhan, day(0, 0)))
    }

    @Test
    fun encodesAndDecodes() {
        assertEquals(IqamahRule.AtTime(19, 10), IqamahRule.decode(IqamahRule.AtTime(19, 10).encode()))
        assertEquals(IqamahRule.After(20), IqamahRule.decode("a:20"))
        assertNull(IqamahRule.decode("t:25:00"))
        assertNull(IqamahRule.decode(""))
        assertEquals("19:10", IqamahRule.AtTime(19, 10).label())
    }
}
