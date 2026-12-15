package com.jannahos

import com.jannahos.siraj.prayer.IqamahRule
import com.jannahos.siraj.prayer.MasjidCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SalahFlowTest {
    private val m = 60_000L
    private val today = mapOf(
        "fajr" to 300 * m, "sunrise" to 380 * m, "dhuhr" to 720 * m,
        "asr" to 930 * m, "maghrib" to 1080 * m, "isha" to 1160 * m
    )

    @Test
    fun eachPrayerEndsWhereTheNextTimeBegins() {
        assertEquals(380 * m, SalahFlow.windowEnd("fajr", today, null))
        assertEquals(930 * m, SalahFlow.windowEnd("dhuhr", today, null))
        assertEquals(1080 * m, SalahFlow.windowEnd("asr", today, null))
        assertEquals(1160 * m, SalahFlow.windowEnd("maghrib", today, null))
        // Isha: the middle of the night between Maghrib (18:00) and the next Fajr (05:00 + 24h).
        assertEquals(1080 * m + ((300 + 1440 - 1080) * m) / 2, SalahFlow.windowEnd("isha", today, (300 + 1440) * m))
        assertNull(SalahFlow.windowEnd("isha", today, null))
    }

    @Test
    fun responsesAreForgottenAfterTwoDays() {
        val now = 10L * 24 * 60 * m
        val keys = listOf("going:${now - 60 * m}", "going:${now - 3L * 24 * 60 * m}", "fajr_sound", "iqamah:${now - 3L * 24 * 60 * m}")
        assertEquals(listOf("going:${now - 3L * 24 * 60 * m}", "iqamah:${now - 3L * 24 * 60 * m}"), SalahFlow.stale(keys, now))
    }

    @Test
    fun tahajjudRingsBeforeFajrOrAtTheLastThird() {
        val maghrib = 1080 * m; val fajr = (300 + 1440) * m
        assertEquals(fajr - 60 * m, SalahFlow.tahajjudAt(maghrib, fajr, 60))
        // Night of 11 hours: the last third starts 3 h 40 min before Fajr.
        assertEquals(fajr - (fajr - maghrib) / 3, SalahFlow.tahajjudAt(maghrib, fajr, 0))
    }

    @Test
    fun windowReleasesAtIqamahPlusTheChosenMinutes() {
        assertEquals(1000 * m, PrayerWindow.releaseAt(1000 * m, 0))
        assertEquals(1015 * m, PrayerWindow.releaseAt(1000 * m, 15))
    }

    /** Classes and meetings: the only ring in the app is the Fajr and Tahajjud wake-up. */
    @Test
    fun nothingButTheWakeUpEverRings() {
        val receiver = java.io.File("src/main/java/com/jannahos/PrayerReminderReceiver.kt").readText()
        val rings = receiver.lines().filter { "PrayerSound.wake" in it }
        assertEquals(2, rings.size)
        assert(rings.all { "SalahFlow.fajrSound(context)" in it })
        assert(rings.any { "fajr &&" in it })
    }

    @Test
    fun masjidCodeRoundTrips() {
        val t = MasjidCode.Timetable(
            iqamah = mapOf("fajr" to IqamahRule.After(20), "isha" to IqamahRule.AtTime(20, 0), "jumuah" to IqamahRule.AtTime(13, 15)),
            adjustments = mapOf("asr" to 2, "dhuhr" to 0),
            hanafiAsr = false
        )
        val code = MasjidCode.encode(t)
        assertEquals("SIRAJ1|fajr=a:20|isha=t:20:0|jumuah=t:13:15|adj_asr=2|hanafi=0", code)
        val back = MasjidCode.decode(code)!!
        assertEquals(t.iqamah, back.iqamah)
        assertEquals(mapOf("asr" to 2), back.adjustments)
        assertEquals(false, back.hanafiAsr)
        assertNull(MasjidCode.decode("hello"))
    }

    @Test
    fun countdownsReadClearly() {
        assertEquals("1:42:10", SalahClock.hms((1 * 3600 + 42 * 60 + 10) * 1000L))
        assertEquals("07:32", SalahClock.hms((7 * 60 + 32) * 1000L))
        assertEquals("00:00", SalahClock.hms(-5_000L))
        assertEquals("1 h 5 min", PrayerNotifications.untilWords(65 * m))
        assertEquals("45 min", PrayerNotifications.untilWords(45 * m))
    }
}
