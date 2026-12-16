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
 * How a prayer alert feels: a level the person picks and how long it lasts. Sent as an alarm-type
 * vibration so it still comes through when the phone is on silent. [PrayerSound] keeps it going.
 */
object PrayerVibration {
    /** Mildest to strongest. Names are stored in settings; CALL is the default. */
    enum class Style {
        GENTLE, HEAVY_TEXT, RING, CALL, OFF;

        val label: String get() = when (this) {
            GENTLE -> tr("Mild"); HEAVY_TEXT -> tr("Heavy text"); RING -> tr("Like a ring"); CALL -> tr("Violent"); OFF -> tr("Off")
        }
    }

    /** ALERT: the adhan and iqamah, for the whole chosen time. FULL: early reminders. SHORT: one burst. */
    enum class Strength { ALERT, FULL, SHORT }

    data class Pattern(val timings: LongArray, val amplitudes: IntArray) {
        val totalMs: Long get() = timings.sum()
        val isEmpty: Boolean get() = timings.isEmpty()
    }

    private const val MAX = 255
    const val REMINDER_MS = 20_000L
    val SECONDS_CHOICES = listOf(30, 45, 60)

    /** One burst, ending in its rest, so repeating it makes the full vibration. */
    private fun burst(style: Style): List<Pair<Long, Int>> = when (style) {
        Style.OFF -> emptyList()
        Style.GENTLE -> listOf(500L to 110, 1_000L to 0)
        Style.HEAVY_TEXT -> listOf(300L to MAX, 150L to 0, 300L to MAX, 150L to 0, 600L to MAX, 1_200L to 0)
        Style.RING -> listOf(1_000L to MAX, 800L to 0)
        // Full power with almost no rest: a hard rattle, then a long slam.
        Style.CALL -> listOf(90L to MAX, 50L to 0, 90L to MAX, 50L to 0, 90L to MAX, 50L to 0, 1_400L to MAX, 250L to 0)
    }

    /** Pure: whole bursts, at least one, for as close to [ms] as fits. */
    fun patternFor(style: Style, ms: Long): Pattern {
        val unit = burst(style)
        if (unit.isEmpty()) return Pattern(LongArray(0), IntArray(0))
        val all = List((ms / unit.sumOf { it.first }).toInt().coerceAtLeast(1)) { unit }.flatten()
        return Pattern(LongArray(all.size) { all[it].first }, IntArray(all.size) { all[it].second })
    }

    private const val PREFS = "siraj_alert_style"
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun style(c: Context): Style = runCatching { Style.valueOf(prefs(c).getString("style", null)!!) }.getOrDefault(Style.CALL)
    fun setStyle(c: Context, s: Style) = prefs(c).edit().putString("style", s.name).apply()
    fun seconds(c: Context): Int = prefs(c).getInt("seconds", 60)
    fun setSeconds(c: Context, v: Int) = prefs(c).edit().putInt("seconds", v).apply()

    fun lengthMs(c: Context, strength: Strength): Long = when (strength) {
        Strength.ALERT -> seconds(c) * 1_000L
        Strength.FULL -> REMINDER_MS
        Strength.SHORT -> 0L
    }

    private fun vibrator(c: Context): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (c.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            c.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

    /** Vibrates now for about [ms] (0: one burst) and returns how long that really is. */
    fun play(c: Context, ms: Long, style: Style = style(c)): Long {
        val p = patternFor(style, ms)
        if (p.isEmpty) return 0L
        val v = vibrator(c)?.takeIf { it.hasVibrator() } ?: return p.totalMs
        // Leading 0 ms delay: createWaveform treats the first entry as "off".
        val timings = longArrayOf(0L) + p.timings
        val amplitudes = intArrayOf(0) + p.amplitudes
        runCatching {
            val effect = if (v.hasAmplitudeControl()) VibrationEffect.createWaveform(timings, amplitudes, -1)
            else VibrationEffect.createWaveform(timings, -1)
            if (Build.VERSION.SDK_INT >= 33) {
                v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
            }
        }
        return p.totalMs
    }

    fun stop(c: Context) {
        runCatching { vibrator(c)?.cancel() }
    }
}

/** Swiping the prayer card away stops its alert. */
class StopVibrationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = PrayerSound.calm(context)
}
