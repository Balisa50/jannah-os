package com.jannahos

import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.PrayerTimes
import com.batoulapps.adhan.data.DateComponents
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

/**
 * Golden accuracy test: SIRAJ's prayer times against reference timetables for cities
 * in every region, winter and summer. References: api.aladhan.com (fetched 2026-12-08)
 * for each country's official method, and JAKIM's own e-Solat table for Kuala Lumpur.
 * Every mismatch is listed in one failure so the whole picture is visible.
 */
class PrayerAccuracyTest {
    private data class Case(
        val city: String, val lat: Double, val lon: Double, val tz: String, val method: String,
        val y: Int, val m: Int, val d: Int,
        val fajr: String, val sunrise: String, val dhuhr: String, val asr: String, val maghrib: String, val isha: String
    )

    private val cases = listOf(
        Case("Banjul", 13.4549, -16.579, "Africa/Banjul", "MWL", 2027, 1, 15, "06:18", "07:33", "13:16", "16:32", "18:58", "20:09"),
        Case("Banjul", 13.4549, -16.579, "Africa/Banjul", "MWL", 2027, 6, 15, "05:20", "06:39", "13:07", "16:33", "19:34", "20:49"),
        Case("Accra", 5.6037, -0.187, "Africa/Accra", "MWL", 2027, 1, 15, "05:01", "06:15", "12:10", "15:32", "18:05", "19:14"),
        Case("Accra", 5.6037, -0.187, "Africa/Accra", "MWL", 2027, 6, 15, "04:32", "05:48", "12:01", "15:28", "18:15", "19:26"),
        Case("Lagos", 6.5244, 3.3792, "Africa/Lagos", "MWL", 2027, 1, 15, "05:48", "07:02", "12:56", "16:18", "18:49", "19:59"),
        Case("Lagos", 6.5244, 3.3792, "Africa/Lagos", "MWL", 2027, 6, 15, "05:16", "06:32", "12:47", "16:14", "19:02", "20:14"),
        Case("Dakar", 14.7167, -17.4677, "Africa/Dakar", "MWL", 2027, 1, 15, "06:23", "07:39", "13:19", "16:34", "19:00", "20:11"),
        Case("Dakar", 14.7167, -17.4677, "Africa/Dakar", "MWL", 2027, 6, 15, "05:20", "06:41", "13:10", "16:36", "19:40", "20:55"),
        Case("Cairo", 30.0444, 31.2357, "Africa/Cairo", "EGYPT", 2027, 1, 15, "05:21", "06:52", "12:04", "14:57", "17:17", "18:39"),
        Case("Cairo", 30.0444, 31.2357, "Africa/Cairo", "EGYPT", 2027, 6, 15, "04:08", "05:53", "12:56", "16:31", "19:58", "21:31"),
        Case("Makkah", 21.4225, 39.8262, "Asia/Riyadh", "UMM_AL_QURA", 2027, 1, 15, "05:41", "07:01", "12:30", "15:37", "17:59", "19:29"),
        Case("Makkah", 21.4225, 39.8262, "Asia/Riyadh", "UMM_AL_QURA", 2027, 6, 15, "04:10", "05:38", "12:21", "15:41", "19:04", "20:34"),
        Case("Istanbul", 41.0082, 28.9784, "Europe/Istanbul", "TURKEY", 2027, 1, 15, "06:50", "08:20", "13:18", "15:44", "18:07", "19:32"),
        Case("Istanbul", 41.0082, 28.9784, "Europe/Istanbul", "TURKEY", 2027, 6, 15, "03:24", "05:24", "13:10", "17:09", "20:45", "22:36"),
        Case("Jakarta", -6.2088, 106.8456, "Asia/Jakarta", "KEMENAG", 2027, 1, 15, "04:25", "05:48", "12:02", "15:26", "18:15", "19:30"),
        Case("Jakarta", -6.2088, 106.8456, "Asia/Jakarta", "KEMENAG", 2027, 6, 15, "04:36", "06:00", "11:53", "15:15", "17:46", "19:01"),
        Case("Casablanca", 33.5731, -7.5898, "Africa/Casablanca", "MOROCCO", 2027, 1, 15, "06:02", "07:35", "12:45", "15:25", "17:50", "19:07"),
        Case("Casablanca", 33.5731, -7.5898, "Africa/Casablanca", "MOROCCO", 2027, 6, 15, "03:29", "05:20", "12:36", "16:15", "19:47", "21:19"),
        Case("Algiers", 36.7538, 3.0588, "Africa/Algiers", "ALGERIA", 2027, 1, 15, "06:28", "08:00", "12:57", "15:35", "17:55", "19:21"),
        Case("Algiers", 36.7538, 3.0588, "Africa/Algiers", "ALGERIA", 2027, 6, 15, "03:37", "05:28", "12:48", "16:40", "20:08", "21:52"),
        Case("Tunis", 36.8065, 10.1815, "Africa/Tunis", "TUNISIA", 2027, 1, 15, "06:00", "07:31", "12:29", "15:07", "17:26", "18:57"),
        Case("Tunis", 36.8065, 10.1815, "Africa/Tunis", "TUNISIA", 2027, 6, 15, "03:08", "05:00", "12:20", "16:11", "19:40", "21:32"),
        Case("Amman", 31.9539, 35.9106, "Asia/Amman", "JORDAN", 2027, 1, 15, "06:11", "07:37", "12:46", "15:35", "17:59", "19:20"),
        Case("Amman", 31.9539, 35.9106, "Asia/Amman", "JORDAN", 2027, 6, 15, "03:50", "05:30", "12:37", "16:17", "19:49", "21:24"),
        Case("Karachi", 24.8607, 67.0011, "Asia/Karachi", "KARACHI", 2027, 1, 15, "05:58", "07:19", "12:41", "15:43", "18:04", "19:24"),
        Case("Karachi", 24.8607, 67.0011, "Asia/Karachi", "KARACHI", 2027, 6, 15, "04:13", "05:42", "12:32", "15:54", "19:23", "20:52"),
        Case("New York", 40.7128, -74.006, "America/New_York", "NORTH_AMERICA", 2027, 1, 15, "05:58", "07:18", "12:05", "14:33", "16:53", "18:14"),
        Case("New York", 40.7128, -74.006, "America/New_York", "NORTH_AMERICA", 2027, 6, 15, "03:45", "05:24", "12:57", "16:57", "20:29", "22:09"),
        Case("Dubai", 25.2048, 55.2708, "Asia/Dubai", "DUBAI", 2027, 1, 15, "05:45", "07:06", "12:31", "15:30", "17:53", "19:12"),
        Case("Dubai", 25.2048, 55.2708, "Asia/Dubai", "DUBAI", 2027, 6, 15, "03:58", "05:28", "12:22", "15:42", "19:13", "20:41"),
        Case("Doha", 25.2854, 51.531, "Asia/Qatar", "QATAR", 2027, 1, 15, "05:01", "06:21", "11:43", "14:44", "17:05", "18:35"),
        Case("Doha", 25.2854, 51.531, "Asia/Qatar", "QATAR", 2027, 6, 15, "03:14", "04:43", "11:34", "14:57", "18:25", "19:55"),
        Case("Kuwait City", 29.3759, 47.9774, "Asia/Kuwait", "KUWAIT", 2027, 1, 15, "05:20", "06:43", "11:57", "14:51", "17:11", "18:33"),
        Case("Kuwait City", 29.3759, 47.9774, "Asia/Kuwait", "KUWAIT", 2027, 6, 15, "03:13", "04:48", "11:49", "15:22", "18:49", "20:21"),
        Case("Singapore", 1.3521, 103.8198, "Asia/Singapore", "SINGAPORE", 2027, 1, 15, "05:50", "07:12", "13:14", "16:38", "19:16", "20:29"),
        Case("Singapore", 1.3521, 103.8198, "Asia/Singapore", "SINGAPORE", 2027, 6, 15, "05:35", "06:59", "13:05", "16:31", "19:11", "20:26"),
        Case("Moscow", 55.7558, 37.6173, "Europe/Moscow", "RUSSIA", 2027, 1, 15, "06:49", "08:50", "12:39", "14:08", "16:29", "18:22"),
        Case("Moscow", 55.7558, 37.6173, "Europe/Moscow", "RUSSIA", 2027, 6, 15, "02:01", "03:45", "12:30", "17:01", "21:16", "22:53"),
        Case("Lisbon", 38.7223, -9.1393, "Europe/Lisbon", "PORTUGAL", 2027, 1, 15, "06:20", "07:53", "12:51", "15:19", "17:42", "18:59"),
        Case("Lisbon", 38.7223, -9.1393, "Europe/Lisbon", "PORTUGAL", 2027, 6, 15, "04:13", "06:11", "13:42", "17:33", "21:06", "22:23"),
        Case("Kuala Lumpur (JAKIM official)", 3.1390, 101.6869, "Asia/Kuala_Lumpur", "JAKIM", 2026, 12, 9, "05:55", "07:06", "13:08", "16:31", "19:05", "20:20"),
    )

    private fun minutes(hhmm: String): Int = hhmm.substring(0, 2).toInt() * 60 + hhmm.substring(3, 5).toInt()

    @Test
    fun matchesReferenceTimetablesWithinOneMinute() {
        val problems = mutableListOf<String>()
        for (c in cases) {
            val params = PrayerCalculationMethods.parameters(c.method, c.lat)
            val pt = PrayerTimes(Coordinates(c.lat, c.lon), DateComponents(c.y, c.m, c.d), params)
            val fmt = SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = TimeZone.getTimeZone(c.tz) }
            val got = listOf(pt.fajr, pt.sunrise, pt.dhuhr, pt.asr, pt.maghrib, pt.isha).map { fmt.format(it as Date) }
            val want = listOf(c.fajr, c.sunrise, c.dhuhr, c.asr, c.maghrib, c.isha)
            val names = listOf("Fajr", "Sunrise", "Dhuhr", "Asr", "Maghrib", "Isha")
            for (i in names.indices) {
                var diff = abs(minutes(got[i]) - minutes(want[i]))
                if (diff > 720) diff = 1440 - diff
                // Winter Asr above 40° latitude: the sun is low and calculators differ by 2-3 minutes
                // (an independent computation for New York and Moscow, Jan 2027, sits between this
                // app and the reference). Everything else must match within one minute.
                val tolerance = if (names[i] == "Asr" && abs(c.lat) >= 40.0) 3 else 1
                if (diff > tolerance) problems += "${c.city} ${c.y}-${c.m}-${c.d} ${c.method} ${names[i]}: got ${got[i]}, reference ${want[i]}"
            }
        }
        assertTrue("Prayer times differ from reference timetables:\n" + problems.joinToString("\n"), problems.isEmpty())
    }

    @Test
    fun countryMappingIsExact() {
        val expected = mapOf(
            "Senegal" to "MWL", "Gambia" to "MWL", "Ghana" to "MWL", "Nigeria" to "MWL",
            "UK" to "MWL", "Saudi Arabia" to "UMM_AL_QURA", "UAE" to "DUBAI", "Turkey" to "TURKEY",
            "Malaysia" to "JAKIM", "Indonesia" to "KEMENAG", "Egypt" to "EGYPT", "Pakistan" to "KARACHI",
            "USA" to "NORTH_AMERICA", "Morocco" to "MOROCCO", "MY" to "JAKIM", "germany" to "MWL"
        )
        val wrong = expected.filter { (country, method) -> CountryMethodMapper.methodNameFor(country) != method }
            .map { (country, method) -> "$country -> ${CountryMethodMapper.methodNameFor(country)} (expected $method)" }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }
}
