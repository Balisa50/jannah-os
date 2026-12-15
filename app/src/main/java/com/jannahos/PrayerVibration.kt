package com.jannahos

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Prayer alerts are felt, not heard: no ringtone and no adhan, so they never disturb a class
 * or a meeting, only vibration strong enough to make you pick up the phone. Sent as an alarm-type
 * vibration so it still comes through when the phone is on silent.
 */
object PrayerVibration {
    /** Names are stored in settings; CALL is the default. */
    enum class Style {
        CALL, HEAVY_TEXT, GENTLE, OFF;

        val label: String get() = when (this) {
            CALL -> tr("Violent"); HEAVY_TEXT -> tr("Strong bursts"); GENTLE -> tr("Gentle"); OFF -> tr("Off")
        }
    }

    /** ALERT: the adhan, ~45 s. FULL: early reminders, ~6 s. SHORT: a quick burst. */
    enum class Strength { ALERT, FULL, SHORT }

    data class Pattern(val timings: LongArray, val amplitudes: IntArray) {
        val totalMs: Long get() = timings.sum()
        val isEmpty: Boolean get() = timings.isEmpty()
    }

    private const val MAX = 255

    private fun pattern(vararg onOff: Pair<Long, Int>): Pattern =
        Pattern(LongArray(onOff.size) { onOff[it].first }, IntArray(onOff.size) { onOff[it].second })

    private fun rings(times: Int, gapMs: Long, vararg unit: Pair<Long, Int>): Pattern {
        val list = ArrayList<Pair<Long, Int>>()
        repeat(times) { i ->
            list += unit
            if (i < times - 1) list += gapMs to 0
        }
        return pattern(*list.toTypedArray())
    }

    private val slam = arrayOf(90L to MAX, 50L to 0, 90L to MAX, 50L to 0, 90L to MAX, 50L to 0, 1_400L to MAX)
    private val heavyBurst = arrayOf(300L to MAX, 150L to 0, 300L to MAX, 150L to 0, 600L to MAX)

    /** Pure: the waveform for a style at a given strength. Starts immediately (no lead-in). */
    fun patternFor(style: Style, strength: Strength): Pattern = when (style) {
        Style.OFF -> Pattern(LongArray(0), IntArray(0))
        Style.GENTLE -> pattern(400L to 120)
        Style.HEAVY_TEXT -> when (strength) {
            Strength.ALERT -> rings(14, 1_500L, *heavyBurst)
            Strength.FULL -> rings(2, 1_000L, *heavyBurst)
            Strength.SHORT -> pattern(*heavyBurst)
        }
        // Full power with almost no rest: a hard rattle, then a long slam.
        Style.CALL -> when (strength) {
            Strength.ALERT -> rings(22, 250L, *slam)
            Strength.FULL -> rings(3, 250L, *slam)
            Strength.SHORT -> pattern(*slam)
        }
    }

    private const val PREFS = "siraj_alert_style"

    fun style(c: Context): Style =
        runCatching { Style.valueOf(c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("style", null)!!) }
            .getOrDefault(Style.CALL)

    fun setStyle(c: Context, s: Style) =
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("style", s.name).apply()

    private fun vibrator(c: Context): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (c.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            c.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

    fun play(c: Context, strength: Strength, style: Style = style(c)) {
        val p = patternFor(style, strength)
        if (p.isEmpty) return
        val v = vibrator(c)?.takeIf { it.hasVibrator() } ?: return
        // Leading 0 ms delay: createWaveform treats the first entry as "off".
        val timings = longArrayOf(0L) + p.timings
        val amplitudes = intArrayOf(0) + p.amplitudes
        val effect = if (v.hasAmplitudeControl()) VibrationEffect.createWaveform(timings, amplitudes, -1)
        else VibrationEffect.createWaveform(timings, -1)
        runCatching {
            if (Build.VERSION.SDK_INT >= 33) {
                v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
            }
        }
    }

    fun stop(c: Context) {
        runCatching { vibrator(c)?.cancel() }
    }
}

/** Swiping the prayer card away stops its vibration. */
class StopVibrationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = PrayerVibration.stop(context)
}
