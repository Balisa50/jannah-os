package com.jannahos.siraj.layer

import com.jannahos.siraj.actions.SirajDeviceAction
import com.jannahos.ui.screens.parseDeviceAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LayerLogicTest {
    private val min = 60_000L
    private val hour = 60 * min
    private val day0 = 1_800_000_000_000L // arbitrary midnight-ish origin

    private fun day(offsetDays: Int, friday: Boolean = false): DayTimes {
        val base = day0 + offsetDays * 24 * hour
        return DayTimes(
            mapOf(
                "fajr" to base + 5 * hour,
                "dhuhr" to base + 12 * hour + 30 * min,
                "asr" to base + 16 * hour,
                "maghrib" to base + 18 * hour + 30 * min,
                "isha" to base + 19 * hour + 45 * min
            ),
            friday
        )
    }

    private val config = LayerConfig(iqamahGapMinutes = 10, afterPrayerMinutes = 15, nightEnabled = true, nightDelayMinutes = 60)

    // ── Windows ──────────────────────────────────────────────────────────

    @Test
    fun salahWindowRunsFromAdhanThroughPrayer() {
        val windows = PrayerWindows.windowsFor(listOf(day(0)), config)
        val asr = windows.first { it.prayer == "Asr" }
        assertEquals(day0 + 16 * hour, asr.start)
        assertEquals(day0 + 16 * hour + 25 * min, asr.end)
    }

    @Test
    fun jumuahUsesLongerGap() {
        val windows = PrayerWindows.windowsFor(listOf(day(0, friday = true)), config)
        val jumuah = windows.first { it.prayer == "Jumu'ah" }
        assertEquals(jumuah.start + (45 + 15) * min, jumuah.end)
    }

    @Test
    fun nightWindowSpansIshaToNextFajr() {
        val windows = PrayerWindows.windowsFor(listOf(day(0), day(1)), config)
        val night = windows.single { it.kind == ProtectedWindow.Kind.NIGHT }
        assertEquals(day0 + 20 * hour + 45 * min, night.start)
        assertEquals(day0 + 24 * hour + 5 * hour, night.end)
    }

    @Test
    fun manualBeatsSalahBeatsNight() {
        val windows = PrayerWindows.windowsFor(listOf(day(0), day(1)), config)
        val inIsha = day0 + 19 * hour + 50 * min
        assertEquals(ProtectedWindow.Kind.SALAH, PrayerWindows.activeAt(windows, 0L, inIsha)?.kind)
        assertEquals(ProtectedWindow.Kind.MANUAL, PrayerWindows.activeAt(windows, inIsha + 10 * min, inIsha)?.kind)
        val lateNight = day0 + 23 * hour
        assertEquals(ProtectedWindow.Kind.NIGHT, PrayerWindows.activeAt(windows, 0L, lateNight)?.kind)
        assertNull(PrayerWindows.activeAt(windows, 0L, day0 + 14 * hour))
    }

    // ── Shield ───────────────────────────────────────────────────────────

    private fun hold(
        pkg: String = "com.whatsapp",
        category: String? = "msg",
        ongoing: Boolean = false,
        kind: ProtectedWindow.Kind = ProtectedWindow.Kind.SALAH,
        allowed: Set<String> = emptySet(),
        left: Long = 10 * min
    ) = ShieldPolicy.shouldHold(pkg, "com.jannah.ramadan", category, ongoing, true, false, allowed, kind, left)

    @Test
    fun shieldHoldsOrdinaryMessagesDuringPrayer() = assertTrue(hold())

    @Test
    fun shieldNeverHoldsCallsAlarmsOrOngoing() {
        assertFalse(hold(category = "call"))
        assertFalse(hold(category = "alarm"))
        assertFalse(hold(ongoing = true))
        assertFalse(hold(pkg = "com.google.android.dialer"))
    }

    @Test
    fun shieldRespectsAllowListNightAndOwnPackage() {
        assertFalse(hold(allowed = setOf("com.whatsapp")))
        assertFalse(hold(kind = ProtectedWindow.Kind.NIGHT))
        assertFalse(hold(pkg = "com.jannah.ramadan"))
        assertFalse(hold(left = 10_000L))
    }

    @Test
    fun summaryLineIsShortAndSorted() {
        assertEquals(
            "4 from WhatsApp · 2 from Gmail · 2 from B · 2 more",
            ShieldSummary.line(listOf("Gmail" to 2, "WhatsApp" to 4, "X" to 1, "A" to 1, "B" to 2))
        )
        assertEquals("", ShieldSummary.line(emptyList()))
    }

    // ── Intention Gate ───────────────────────────────────────────────────

    @Test
    fun gateOnlyInsideWindowForChosenAppsWithoutPass() {
        val w = ProtectedWindow(ProtectedWindow.Kind.SALAH, "Asr", 0L, 100L)
        val apps = setOf("com.zhiliaoapp.musically")
        assertTrue(IntentionGate.shouldGate(true, "com.zhiliaoapp.musically", apps, w, null, 50L))
        assertFalse(IntentionGate.shouldGate(false, "com.zhiliaoapp.musically", apps, w, null, 50L))
        assertFalse(IntentionGate.shouldGate(true, "com.other", apps, w, null, 50L))
        assertFalse(IntentionGate.shouldGate(true, "com.zhiliaoapp.musically", apps, null, null, 50L))
        assertFalse(IntentionGate.shouldGate(true, "com.zhiliaoapp.musically", apps, w, 60L, 50L))
    }

    @Test
    fun gateContextLineSpeaksPlainly() {
        assertEquals("It is Asr time. This window closes in 12 min.",
            IntentionGate.contextLine("SALAH", "Asr", 12 * min, 0L))
        assertEquals("It is late. Fajr is in 5h 30m.",
            IntentionGate.contextLine("NIGHT", "Night", 330 * min, 0L))
    }

    // ── Prayer anchors ───────────────────────────────────────────────────

    @Test
    fun parsesAnchorFirstAndTitleFirst() {
        val (a1, t1) = PrayerAnchors.parseReminder("remind me after isha to call my mother")!!
        assertEquals(PrayerAnchor("isha", PrayerAnchor.Relation.AFTER, null), a1)
        assertEquals("call my mother", t1)

        val (a2, t2) = PrayerAnchors.parseReminder("remind me to go to the shop before maghrib")!!
        assertEquals(PrayerAnchor("maghrib", PrayerAnchor.Relation.BEFORE, null), a2)
        assertEquals("go to the shop", t2)

        val (a3, _) = PrayerAnchors.parseReminder("remind me 20 minutes before fajr to pray witr")!!
        assertEquals(PrayerAnchor("fajr", PrayerAnchor.Relation.BEFORE, 20), a3)

        val (a4, _) = PrayerAnchors.parseReminder("remind me after zuhr to revise")!!
        assertEquals("dhuhr", a4.prayer)
    }

    @Test
    fun doesNotStealClockReminders() {
        assertNull(PrayerAnchors.parseReminder("remind me in 15 minutes to call home"))
        assertNull(PrayerAnchors.parseReminder("remind me to call home"))
    }

    @Test
    fun resolvesToNextOccurrence() {
        val today = day(0).times
        val tomorrow = day(1).times
        val afterIsha = PrayerAnchor("isha", PrayerAnchor.Relation.AFTER, null)
        // Before Isha: today, after the prayer (gap 10 + 10).
        assertEquals(today["isha"]!! + 20 * min, PrayerAnchors.resolve(afterIsha, today, tomorrow, 10, day0 + 15 * hour))
        // After it has passed: tomorrow.
        assertEquals(tomorrow["isha"]!! + 20 * min, PrayerAnchors.resolve(afterIsha, today, tomorrow, 10, day0 + 22 * hour))

        val beforeFajr = PrayerAnchor("fajr", PrayerAnchor.Relation.BEFORE, 30)
        assertEquals(tomorrow["fajr"]!! - 30 * min, PrayerAnchors.resolve(beforeFajr, today, tomorrow, 10, day0 + 22 * hour))
    }

    // ── SIRAJ command integration ────────────────────────────────────────

    @Test
    fun sirajUnderstandsPrayerAnchoredReminder() {
        val at = System.currentTimeMillis() + 3 * hour
        val parsed = parseDeviceAction("Remind me after Isha to call my mother") { at }
        val action = parsed?.first as? SirajDeviceAction.ScheduleReminder
        assertNotNull(action)
        assertEquals("call my mother", action!!.title)
        assertEquals(at, action.triggerAtMillis)
        assertTrue(parsed.second.contains("after Isha"))
    }

    @Test
    fun sirajUnderstandsPrayNowAndShield() {
        assertEquals(
            SirajDeviceAction.StartPrayNow(LayerSettings.PRAY_NOW_MINUTES),
            parseDeviceAction("I'm going to pray")?.first
        )
        assertEquals(SirajDeviceAction.SetSalahShield(true), parseDeviceAction("enable salah shield")?.first)
        assertEquals(SirajDeviceAction.SetSalahShield(false), parseDeviceAction("turn off salah shield")?.first)
    }
}
