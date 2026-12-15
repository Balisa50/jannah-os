package com.jannahos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

class StepDetectorTest {
    /** Vertical acceleration: gravity plus a bounce at [hz] with [amp], sampled at 50 Hz for [seconds]. */
    private fun run(d: StepDetector, hz: Double, amp: Double, seconds: Double, noise: Double = 0.1, start: Long = 0L): Int {
        val rnd = Random(3)
        var last = 0
        var t = 0.0
        while (t < seconds) {
            val z = 9.81 + amp * sin(2 * PI * hz * t) + rnd.nextDouble(-noise, noise)
            last = d.add(start + (t * 1000).toLong(), 0f, 0f, z.toFloat())
            t += 0.02
        }
        return last
    }

    @Test
    fun walkingCountsAboutOneStepPerBounce() {
        val steps = run(StepDetector(), hz = 1.8, amp = 3.5, seconds = 12.0)
        assertTrue("got $steps", steps in 18..23)
    }

    @Test
    fun lyingStillCountsNothing() {
        assertEquals(0, run(StepDetector(), hz = 0.3, amp = 0.3, seconds = 20.0))
    }

    @Test
    fun shakingThePhoneFastDoesNotAddUp() {
        // 6 shakes a second: too fast to be walking.
        val steps = run(StepDetector(), hz = 6.0, amp = 8.0, seconds = 10.0)
        assertTrue("got $steps", steps <= 2)
    }

    @Test
    fun aLongPauseStartsTheRunAgain() {
        val d = StepDetector()
        run(d, hz = 1.8, amp = 3.5, seconds = 4.0)
        run(d, hz = 0.2, amp = 0.2, seconds = 5.0, start = 4_000)
        val after = run(d, hz = 1.8, amp = 3.5, seconds = 2.0, start = 9_000)
        assertTrue("got $after", after <= 5)
    }
}
