package com.jannahos

import com.jannahos.PrayerNotifications.Stage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class PrayerNotificationsTest {
    private val now = 1_000_000_000_000L
    private val min = 60_000L

    @Test
    fun soonStageCountsDownToAdhan() {
        val c = PrayerNotifications.describe(null, "Asr", Stage.SOON, now + 15 * min, now + 25 * min, now)
        assertEquals("Asr in 15 min", c.title)
        assertEquals(now + 15 * min, c.countdownTo)
    }

    @Test
    fun adhanAndReminderCountDownToIqamah() {
        val adhan = PrayerNotifications.describe(null, "Dhuhr", Stage.ADHAN, now, now + 10 * min, now)
        assertEquals("Dhuhr · Adhan", adhan.title)
        assertEquals(now + 10 * min, adhan.countdownTo)

        val reminder = PrayerNotifications.describe(null, "Dhuhr", Stage.REMINDER, now - 6 * min, now + 4 * min, now)
        assertEquals("Dhuhr · Iqamah in 4 min", reminder.title)
        assertEquals(now + 4 * min, reminder.countdownTo)
    }

    @Test
    fun unknownTimesFromOlderAlarmsStillProduceReadableText() {
        val c = PrayerNotifications.describe(null, "Isha", Stage.REMINDER, 0L, 0L, now)
        assertEquals("Isha · Iqamah approaching", c.title)
        assertEquals(0L, c.countdownTo)
    }

    /** A phone that held Maghrib's alerts back until Isha must drop them, not announce Maghrib. */
    @Test
    fun lateAlertsNeverAnnounceTheWrongPrayer() {
        val maghrib = now; val isha = now + 70 * min
        for (type in listOf("adhan", "reminder", "iqamah", "lock", "lastchance"))
            assertTrue(type, PrayerReminderReceiver.isStale(type, maghrib, isha, isha))
        assertTrue(PrayerReminderReceiver.isStale("pre", maghrib, isha, maghrib + min))
        assertTrue(!PrayerReminderReceiver.isStale("adhan", maghrib, isha, maghrib + 5 * min))
        assertTrue(!PrayerReminderReceiver.isStale("pre", maghrib, isha, maghrib - 10 * min))
        assertTrue(!PrayerReminderReceiver.isStale("missed", maghrib, isha, isha))
    }

    @Test
    fun iqamahHasNoCountdown() {
        val c = PrayerNotifications.describe(null, "Fajr", Stage.IQAMAH, now - 10 * min, now, now)
        assertEquals("Fajr · Iqamah now", c.title)
        assertEquals(0L, c.countdownTo)
    }

    @Test
    fun alarmRequestCodesNeverCollideAcrossConsecutiveDays() {
        val seen = HashSet<Int>()
        val day = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 25) }
        repeat(14) {
            val key = PrayerReminderScheduler.dateKey(day)
            for (index in 0..4) for (code in PrayerReminderScheduler.SLOTS) {
                assertTrue("duplicate code", seen.add(PrayerReminderScheduler.requestCode(key, index, code)))
            }
            day.add(Calendar.DAY_OF_YEAR, 1)
        }
    }
}
