package com.jannahos.siraj.layer

import android.content.Context
import com.jannahos.SalahScheduler
import com.jannahos.Settings
import java.util.Calendar

/**
 * A span of time in which SIRAJ protects the user's attention.
 *
 *  - SALAH: from the adhan until the prayer is realistically over
 *    (iqamah gap + [LayerConfig.afterPrayerMinutes]).
 *  - NIGHT: from Isha + [LayerConfig.nightDelayMinutes] until the next Fajr.
 *  - MANUAL: started by the user ("I'm about to pray") for a fixed duration.
 */
data class ProtectedWindow(
    val kind: Kind,
    val prayer: String,
    val start: Long,
    val end: Long
) {
    enum class Kind { SALAH, NIGHT, MANUAL }

    operator fun contains(time: Long): Boolean = time in start until end
}

data class DayTimes(val times: Map<String, Long>, val isFriday: Boolean)

object PrayerWindows {
    private val prayerOrder = listOf("fajr", "dhuhr", "asr", "maghrib", "isha")
    private const val JUMUAH_GAP_MINUTES = 45

    fun label(key: String): String = key.replaceFirstChar { it.uppercase() }

    /** Pure: every window produced by a run of consecutive days. */
    fun windowsFor(
        days: List<DayTimes>,
        config: LayerConfig,
        iqamahFor: ((prayer: String, adhan: Long, jumuah: Boolean) -> Long)? = null
    ): List<ProtectedWindow> {
        val result = mutableListOf<ProtectedWindow>()
        days.forEachIndexed { index, day ->
            for (key in prayerOrder) {
                val adhan = day.times[key] ?: continue
                val jumuah = key == "dhuhr" && day.isFriday
                val gap = if (jumuah) JUMUAH_GAP_MINUTES else config.iqamahGapMinutes
                val iqamah = iqamahFor?.invoke(key, adhan, jumuah) ?: (adhan + gap * 60_000L)
                val end = iqamah + config.afterPrayerMinutes * 60_000L
                result += ProtectedWindow(
                    ProtectedWindow.Kind.SALAH,
                    if (jumuah) "Jumu'ah" else label(key),
                    adhan,
                    end
                )
            }
            if (config.nightEnabled) {
                val isha = day.times["isha"]
                val nextFajr = days.getOrNull(index + 1)?.times?.get("fajr")
                if (isha != null && nextFajr != null) {
                    val start = isha + config.nightDelayMinutes * 60_000L
                    if (start < nextFajr) {
                        result += ProtectedWindow(ProtectedWindow.Kind.NIGHT, "Night", start, nextFajr)
                    }
                }
            }
        }
        return result
    }

    /** Pure: the window in force at [now]. Manual beats salah beats night. */
    fun activeAt(windows: List<ProtectedWindow>, manualUntil: Long, now: Long): ProtectedWindow? {
        if (manualUntil > now) {
            return ProtectedWindow(ProtectedWindow.Kind.MANUAL, "Prayer", now, manualUntil)
        }
        val current = windows.filter { now in it }
        return current.firstOrNull { it.kind == ProtectedWindow.Kind.SALAH }
            ?: current.firstOrNull { it.kind == ProtectedWindow.Kind.NIGHT }
    }

    /** Pure: the next salah window that starts after [now]. */
    fun nextSalah(windows: List<ProtectedWindow>, now: Long): ProtectedWindow? =
        windows.filter { it.kind == ProtectedWindow.Kind.SALAH && it.start > now }.minByOrNull { it.start }

    fun windowsAround(context: Context, now: Long = System.currentTimeMillis()): List<ProtectedWindow> {
        val lat = Settings.lat(context)
        val lon = Settings.lon(context)
        if (lat == 0.0 && lon == 0.0) return emptyList()
        val days = (-1..1).map { offset ->
            val date = Calendar.getInstance().apply {
                timeInMillis = now
                add(Calendar.DAY_OF_YEAR, offset)
            }
            DayTimes(
                SalahScheduler.timesForDate(context, lat, lon, date),
                date.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY
            )
        }
        return windowsFor(days, LayerSettings.config(context)) { key, adhan, _ ->
            com.jannahos.siraj.prayer.PrayerProfile.iqamahAt(context, key, adhan, com.jannahos.siraj.prayer.PrayerProfile.dayOf(adhan))
        }
    }

    fun active(context: Context, now: Long = System.currentTimeMillis()): ProtectedWindow? =
        activeAt(windowsAround(context, now), LayerSettings.manualUntil(context), now)
}
