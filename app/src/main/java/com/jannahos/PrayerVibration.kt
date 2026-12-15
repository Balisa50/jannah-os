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
 * Prayer alerts are felt, not heard: no adhan audio, only vibration strong enough to make
 * you pick up the phone, like an incoming call or a heavy message. Sent as an alarm-type
 * vibration so it still comes through when the phone is on silent.
 */
object PrayerVibration {
    enum class Style(val label: String, val description: String) {
        CALL(tr("Like a call"), tr("Strong, ring-like pulses for about 10 seconds.")),
        HEAVY_TEXT(tr("Heavy text"), tr("Three hard bursts, twice.")),
        GENTLE(tr("Gentle"), tr("One soft pulse.")),
        OFF(tr("Off"), tr("No vibration. The card still appears on the lock screen."))
    }

    /** The approach (15 min before) and the adhan get the full pattern; reminders a short one. */
    /** ALERT: the adhan, ~45 s of call-like pulses. FULL: early reminders, ~10 s. SHORT: a quick burst. */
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
        // An incoming call: one-second buzzes with short pauses.
        Style.CALL -> when (strength) {
            Strength.ALERT -> rings(25, 800L, 1_000L to MAX)
            Strength.FULL -> rings(6, 800L, 1_000L to MAX)
            Strength.SHORT -> pattern(*heavyBurst)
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
