package com.jannahos

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Pure: counts rak'ahs from a phone in a trouser pocket, where its long side follows the thigh.
 *
 * Standing, bowing and prostrating all keep the thigh more or less upright; only sitting lays it
 * flat. Every rak'ah has a sitting between its two prostrations, and the second and last have a
 * long one after. So sittings less than [SAME_RAKAH_MS] apart (one prostration) belong to one
 * rak'ah, and a longer upright stretch (standing and reciting) begins the next.
 *
 * A prayer is finished when enough rak'ahs are done, the last sitting was long enough for the
 * tashahhud, and the person has got up. Sitting in a chair, lying down or waving the phone
 * doesn't make that pattern.
 */
class RakahCounter(private val expected: Int) {
    var rakahs = 0
        private set
    var finished = false
        private set
    var startedAt = 0L
        private set
    var endedAt = 0L
        private set

    private var gx = 0f; private var gy = 0f; private var gz = 0f
    private var primed = false
    private var sitting = false
    private var changeSince = 0L
    private var since = 0L
    private var lastSitEnd = 0L
    private var lastSitMs = 0L
    private var uprightFrom = 0L

    /** One accelerometer reading. Returns true once the prayer is finished. */
    fun add(t: Long, x: Float, y: Float, z: Float): Boolean {
        if (finished) return true
        if (!primed) { gx = x; gy = y; gz = z; primed = true; since = t; uprightFrom = t; return false }
        // Slow low-pass: which way is down.
        gx += (x - gx) * 0.1f; gy += (y - gy) * 0.1f; gz += (z - gz) * 0.1f
        val g = sqrt(gx * gx + gy * gy + gz * gz)
        if (g < 4f) return false
        val upright = abs(gy) / g
        val now = when { upright < 0.5f -> true; upright > 0.7f -> false; else -> sitting }
        if (now == sitting) changeSince = 0L
        else {
            if (changeSince == 0L) changeSince = t
            // Held for over a second: a real change of posture, not a jolt.
            if (t - changeSince >= HOLD_MS) { change(now, changeSince); changeSince = 0L }
        }
        if (!sitting && rakahs >= expected && lastSitMs >= TASHAHHUD_MS && t - lastSitEnd >= UP_MS) {
            finished = true
            endedAt = lastSitEnd
        }
        return finished
    }

    private fun change(toSitting: Boolean, at: Long) {
        if (toSitting) {
            val upright = at - uprightFrom
            when {
                // A long time without sitting, or sitting right after picking the phone up: not a prayer so far.
                rakahs == 0 || upright > RESTART_MS -> if (upright >= SAME_RAKAH_MS) { rakahs = 1; startedAt = at } else rakahs = 0
                upright >= SAME_RAKAH_MS -> rakahs++
            }
        } else {
            lastSitMs = at - since
            lastSitEnd = at
            uprightFrom = at
            // Nobody sits this long inside a prayer.
            if (lastSitMs > LONGEST_SIT_MS) rakahs = 0
        }
        sitting = toSitting
        since = at
    }

    companion object {
        private const val HOLD_MS = 1_100L
        const val SAME_RAKAH_MS = 16_000L
        private const val TASHAHHUD_MS = 10_000L
        private const val UP_MS = 4_000L
        private const val RESTART_MS = 6 * 60_000L
        private const val LONGEST_SIT_MS = 5 * 60_000L

        /** Friday's Dhuhr is Jumu'ah, two rak'ahs. */
        fun expected(prayer: String, friday: Boolean): Int = when (prayer.lowercase()) {
            "fajr" -> 2
            "maghrib" -> 3
            "dhuhr" -> if (friday) 2 else 4
            else -> 4
        }
    }
}
