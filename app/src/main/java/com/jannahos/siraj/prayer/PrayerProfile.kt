package com.jannahos.siraj.prayer

import android.content.Context
import com.jannahos.Settings
import java.util.Calendar

/**
 * How a masjid sets iqamah. There is no global iqamah database: every masjid
 * publishes its own board. SIRAJ follows the user's masjid, prayer by prayer.
 */
sealed interface IqamahRule {
    data class After(val minutes: Int) : IqamahRule
    data class AtTime(val hour: Int, val minute: Int) : IqamahRule

    fun encode(): String = when (this) {
        is After -> "a:$minutes"
        is AtTime -> "t:$hour:$minute"
    }

    fun label(): String = when (this) {
        is After -> "+$minutes min"
        is AtTime -> "%d:%02d".format(hour, minute)
    }

    companion object {
        fun decode(s: String?): IqamahRule? {
            if (s.isNullOrBlank()) return null
            val p = s.split(':')
            return when (p.firstOrNull()) {
                "a" -> p.getOrNull(1)?.toIntOrNull()?.let { After(it.coerceIn(1, 180)) }
                "t" -> {
                    val h = p.getOrNull(1)?.toIntOrNull() ?: return null
                    val m = p.getOrNull(2)?.toIntOrNull() ?: return null
                    if (h in 0..23 && m in 0..59) AtTime(h, m) else null
                }
                else -> null
            }
        }

        /**
         * Pure: when iqamah happens for an adhan at [adhanMillis] on [day].
         * A fixed time earlier than the adhan (seasonal boards drift) falls back
         * to 10 minutes after the adhan rather than an impossible time.
         */
        fun resolve(rule: IqamahRule, adhanMillis: Long, day: Calendar): Long = when (rule) {
            is After -> adhanMillis + rule.minutes * 60_000L
            is AtTime -> {
                val c = (day.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, rule.hour); set(Calendar.MINUTE, rule.minute)
                    set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }
                if (c.timeInMillis > adhanMillis) c.timeInMillis else adhanMillis + 10 * 60_000L
            }
        }
    }
}

/**
 * The user's prayer profile: Asr madhab, per-prayer minute adjustments (as official
 * timetables publish) and per-prayer iqamah. Read by the calculator, alarms, lock-screen
 * card, Today, Prayer, Salah Shield windows and prayer-anchored reminders.
 */
object PrayerProfile {
    private const val PREFS = "siraj_prayer_profile"
    val PRAYERS = listOf("fajr", "dhuhr", "asr", "maghrib", "isha")
    const val JUMUAH = "jumuah"

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun hanafiAsr(c: Context): Boolean = prefs(c).getBoolean("hanafi_asr", false)
    fun setHanafiAsr(c: Context, v: Boolean) = prefs(c).edit().putBoolean("hanafi_asr", v).apply()

    /** Minutes added to the calculated adhan time, -30..30. */
    fun adjustment(c: Context, prayer: String): Int = prefs(c).getInt("adj_$prayer", 0)
    fun setAdjustment(c: Context, prayer: String, minutes: Int) =
        prefs(c).edit().putInt("adj_$prayer", minutes.coerceIn(-30, 30)).apply()

    fun defaultRule(prayer: String, legacyGap: Int): IqamahRule =
        if (prayer == JUMUAH) IqamahRule.After(45) else IqamahRule.After(legacyGap.coerceIn(5, 60))

    fun iqamahRule(c: Context, prayer: String): IqamahRule =
        IqamahRule.decode(prefs(c).getString("iqamah_$prayer", null))
            ?: defaultRule(prayer, Settings.getIqamahGap(c))

    /** True only when the user entered their masjid's rule; the default is a guess, not shown as iqamah. */
    fun hasIqamahRule(c: Context, prayer: String): Boolean =
        IqamahRule.decode(prefs(c).getString("iqamah_$prayer", null)) != null

    fun setIqamahRule(c: Context, prayer: String, rule: IqamahRule) =
        prefs(c).edit().putString("iqamah_$prayer", rule.encode()).apply()

    /** Iqamah for one prayer on [day]; Friday Dhuhr uses the Jumu'ah rule. */
    fun iqamahAt(c: Context, prayer: String, adhanMillis: Long, day: Calendar): Long {
        val jumuah = prayer == "dhuhr" && day.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY
        return IqamahRule.resolve(iqamahRule(c, if (jumuah) JUMUAH else prayer), adhanMillis, day)
    }

    fun dayOf(millis: Long): Calendar = Calendar.getInstance().apply { timeInMillis = millis }
}
