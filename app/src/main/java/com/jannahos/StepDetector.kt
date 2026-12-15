package com.jannahos

import kotlin.math.sqrt

/**
 * Counts walking steps from raw accelerometer readings, with no permission and no step-counter
 * hardware. A step is a rise of the acceleration above its running average; steps only count
 * when they keep a walking rhythm (0.3 to 1.5 s apart), so shaking the phone in bed or a single
 * bump doesn't add up. Pure, so it is tested on synthetic signals.
 */
class StepDetector(
    private val threshold: Float = 1.6f,      // m/s^2 above the running average
    private val minGapMs: Long = 300,
    private val maxGapMs: Long = 1_500
) {
    private var average = 9.81f
    private var above = false
    private var lastStepAt = -1L
    var streak = 0
        private set

    /** Feed one reading; returns the current run of rhythmic steps. */
    fun add(timeMs: Long, x: Float, y: Float, z: Float): Int {
        val m = sqrt(x * x + y * y + z * z)
        average += (m - average) * 0.08f            // slow low-pass: gravity plus posture
        val rise = m - average
        // Hysteresis: a peak ends only when it falls well back, so noise can't count one step twice.
        if (!above && rise > threshold) {
            above = true
            val gap = if (lastStepAt < 0) Long.MAX_VALUE else timeMs - lastStepAt
            when {
                gap < minGapMs -> streak = 0                 // shaking, not walking: start over
                gap <= maxGapMs -> streak++
                else -> streak = 1                           // first step after a pause
            }
            lastStepAt = timeMs
        } else if (above && rise < threshold * 0.4f) {
            above = false
        }
        return streak
    }
}
