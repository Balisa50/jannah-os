package com.jannahos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Synthetic pocket readings, 25 a second: the thigh upright, tilted in sujud, or flat when sitting. */
class RakahCounterTest {
    private class Body(val c: RakahCounter, val upsideDown: Boolean = false) {
        var t = 0L
        private val rnd = Random(5)
        private fun hold(seconds: Double, x: Float, y: Float, z: Float) {
            val s = if (upsideDown) -1 else 1
            repeat((seconds * 25).toInt()) {
                fun n() = (rnd.nextFloat() - 0.5f) * 0.8f
                c.add(t, x + n(), s * y + n(), z + n()); t += 40
            }
        }
        fun stand(s: Double) = hold(s, 1f, 9.6f, 1f)
        fun sujud(s: Double) = hold(s, 1f, 8.2f, 5.2f)
        fun sit(s: Double) = hold(s, 2f, 1.5f, 9.4f)
        fun rakah(tashahhud: Double = 0.0) {
            stand(28.0); sujud(6.0); sit(4.0); sujud(6.0)
            if (tashahhud > 0) sit(tashahhud)
        }
        fun pray(n: Int) = (1..n).forEach { rakah(if (it == n) 35.0 else if (it == 2) 15.0 else 0.0) }
    }

    @Test
    fun everyPrayerIsCountedWhicheverWayUpThePhoneIs() {
        for (n in 2..4) for (flip in listOf(false, true)) {
            val b = Body(RakahCounter(n), flip)
            b.pray(n)
            assertEquals(n, b.c.rakahs)
            assertFalse("still sitting in tashahhud", b.c.finished)
            b.stand(8.0)
            assertTrue("$n rak'ahs, flipped $flip", b.c.finished)
        }
    }

    @Test
    fun standingForTheThirdRakahIsNotTheEnd() {
        val b = Body(RakahCounter(4))
        b.rakah(); b.rakah(20.0); b.stand(20.0)
        assertFalse(b.c.finished)
    }

    @Test
    fun sittingAboutLyingDownAndShakingAreNotPrayer() {
        val chair = Body(RakahCounter(2)); chair.stand(30.0); chair.sit(900.0); chair.stand(30.0)
        assertFalse(chair.c.finished)
        val bed = Body(RakahCounter(2)); bed.sit(1200.0)
        assertFalse(bed.c.finished)
        val shake = RakahCounter(2)
        var t = 0L
        repeat(25 * 120) { shake.add(t, 0f, if (it % 8 < 4) 15f else 2f, if (it % 8 < 4) 2f else 15f); t += 40 }
        assertFalse(shake.finished)
    }

    @Test
    fun fridayDhuhrIsTwoRakahs() {
        assertEquals(2, RakahCounter.expected("Dhuhr", true))
        assertEquals(4, RakahCounter.expected("Dhuhr", false))
        assertEquals(3, RakahCounter.expected("Maghrib", true))
    }
}
