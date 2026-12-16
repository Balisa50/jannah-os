package com.jannahos

import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** What the person was promised: a real alert at every prayer. Guards against it being removed again. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PrayerAlertTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val app = shadowOf(ctx as android.app.Application)

    /** The alert service request each alarm leads to, if any. */
    private fun fire(type: String, prayer: String = "Dhuhr"): Intent? {
        while (app.nextStartedService != null) Unit
        val now = System.currentTimeMillis()
        PrayerReminderReceiver().onReceive(ctx, Intent().putExtra("type", type).putExtra("prayer", prayer)
            .putExtra(PrayerReminderReceiver.EXTRA_ADHAN_AT, if (type == "pre") now + 600_000L else now)
            .putExtra(PrayerReminderReceiver.EXTRA_IQAMAH_AT, now + 300_000L)
            .putExtra(PrayerReminderReceiver.EXTRA_ENDS_AT, now + 3_600_000L))
        return generateSequence { app.nextStartedService }.firstOrNull { it.component?.className == PrayerSoundService::class.java.name }
    }

    private fun left(i: Intent?, key: String) = (i!!.getLongExtra(key, 0L) - System.currentTimeMillis()).coerceAtLeast(0L)

    @Test
    fun everyPrayerVibratesForAMinuteAndOnlyFajrRings() {
        for (p in listOf("Dhuhr", "Asr", "Maghrib", "Isha")) {
            val i = fire("adhan", p)
            assertTrue("$p vibrates", left(i, "vibrate") in 50_000L..60_000L)
            assertEquals("$p is vibration only", 0L, left(i, "ring"))
        }
        assertTrue(left(fire("adhan", "Fajr"), "ring") > 50_000L)
        assertTrue(left(fire("pre"), "vibrate") > 10_000L)
        assertTrue(left(fire("iqamah"), "vibrate") > 50_000L)
    }

    @Test
    fun onlyFajrAndIshaEverAskWhatHappened() {
        for (p in listOf("Dhuhr", "Asr", "Maghrib")) { fire("missed", p); assertNull(p, PrayerLog.pending(ctx)) }
        fire("missed", "Isha"); assertEquals("Isha", PrayerLog.pending(ctx)?.prayer)
        fire("missed", "Fajr"); assertEquals("the newest one", "Fajr", PrayerLog.pending(ctx)?.prayer)
    }

    @Test
    fun anyPrayerCanRingAndTheChimeRunsToIqamah() {
        PrayerSound.setRings(ctx, "Asr", true)
        assertTrue(left(fire("adhan", "Asr"), "ring") > 50_000L)
        assertEquals(0L, left(fire("adhan", "Dhuhr"), "ring"))
        assertTrue(left(fire("chime"), "chime") > 280_000L)
        PrayerSound.setChimeOn(ctx, false)
        assertNull(fire("chime"))
    }

    @Test
    fun theVibrationKeepsGoingUntilItsTimeIsUpOrTheyPickUp() {
        val now = System.currentTimeMillis()
        val c = Robolectric.buildService(PrayerSoundService::class.java, Intent().putExtra("vibrate", now + 60_000L)).create().startCommand(0, 1)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(30))
        val half = c.get().pulses
        assertTrue("sent again and again: $half", half >= 5)
        PrayerSound.calm(ctx)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(10))
        assertEquals(half, c.get().pulses)
        assertTrue(shadowOf(c.get()).isStoppedBySelf)
        c.destroy()
        assertNull(PrayerSoundService.running)
    }

    @Test
    fun openingTheAppDoesNotEndTheFajrWalk() {
        val now = System.currentTimeMillis()
        val c = Robolectric.buildService(PrayerSoundService::class.java, Intent().putExtra("vibrate", now + 600_000L).putExtra("walk", true)).create().startCommand(0, 1)
        PrayerSound.calm(ctx)
        assertFalse(shadowOf(c.get()).isStoppedBySelf)
        c.destroy()
    }
}
