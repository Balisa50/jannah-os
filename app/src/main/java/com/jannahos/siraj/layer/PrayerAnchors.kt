package com.jannahos.siraj.layer

import android.content.Context
import com.jannahos.SalahScheduler
import com.jannahos.Settings
import java.util.Calendar

/**
 * Prayer-anchored time: "after Isha", "before Fajr", "20 minutes after Asr".
 * Plans tied to an existing routine are followed far more reliably than plans
 * tied to a clock time (Gollwitzer 1999, implementation intentions), and for a
 * Muslim the five prayers are the strongest daily anchors there are.
 */
data class PrayerAnchor(val prayer: String, val relation: Relation, val offsetMinutes: Int?) {
    enum class Relation { BEFORE, AFTER }
}

object PrayerAnchors {
    private val prayerNames = mapOf(
        "fajr" to "fajr", "subh" to "fajr", "dhuhr" to "dhuhr", "zuhr" to "dhuhr", "duhr" to "dhuhr",
        "asr" to "asr", "maghrib" to "maghrib", "magrib" to "maghrib", "isha" to "isha", "ishaa" to "isha"
    )
    private val prayerAlternation = prayerNames.keys.sortedByDescending { it.length }.joinToString("|")

    /** Defaults when no explicit offset is given. */
    const val DEFAULT_BEFORE_MINUTES = 15
    const val DEFAULT_AFTER_PRAYER_MINUTES = 10

    private val anchorRegex = Regex(
        """(?:(\d{1,3})\s*min(?:ute)?s?\s+)?(before|after)\s+($prayerAlternation)(?:\s+prayer)?"""
    )

    /**
     * Parses a reminder request. Accepts both word orders:
     *  "remind me after isha to call my mother"
     *  "remind me to call my mother after isha"
     *  "remind me 20 minutes before fajr to pray witr"
     * Returns the anchor and the reminder title, or null.
     */
    fun parseReminder(normalized: String): Pair<PrayerAnchor, String>? {
        if (!normalized.startsWith("remind me ")) return null
        val rest = normalized.removePrefix("remind me ").trim()

        // Anchor first: "<anchor> to <title>"
        Regex("""^(.+?)\s+to\s+(.+)$""").matchEntire(rest)?.let { m ->
            val anchor = anchorRegex.matchEntire(m.groupValues[1].trim())?.let(::toAnchor)
            val title = m.groupValues[2].trim()
            if (anchor != null && title.isNotBlank()) return anchor to title
        }
        // Title first: "to <title> <anchor>"
        Regex("""^to\s+(.+?)\s+((?:\d{1,3}\s*min(?:ute)?s?\s+)?(?:before|after)\s+(?:$prayerAlternation)(?:\s+prayer)?)$""")
            .matchEntire(rest)?.let { m ->
                val anchor = anchorRegex.matchEntire(m.groupValues[2].trim())?.let(::toAnchor)
                val title = m.groupValues[1].trim()
                if (anchor != null && title.isNotBlank()) return anchor to title
            }
        return null
    }

    private fun toAnchor(m: MatchResult): PrayerAnchor? {
        val offset = m.groupValues[1].takeIf { it.isNotBlank() }?.toIntOrNull()
        if (offset != null && offset !in 1..600) return null
        val relation = if (m.groupValues[2] == "before") PrayerAnchor.Relation.BEFORE else PrayerAnchor.Relation.AFTER
        val prayer = prayerNames[m.groupValues[3]] ?: return null
        return PrayerAnchor(prayer, relation, offset)
    }

    /**
     * Pure: the next moment the anchor occurs after [now].
     * "After X" without an offset means after the prayer itself is over
     * (adhan + iqamah gap + [DEFAULT_AFTER_PRAYER_MINUTES]).
     */
    fun resolve(
        anchor: PrayerAnchor,
        today: Map<String, Long>,
        tomorrow: Map<String, Long>,
        iqamahGapMinutes: Int,
        now: Long
    ): Long? {
        fun at(times: Map<String, Long>): Long? {
            val adhan = times[anchor.prayer] ?: return null
            return when (anchor.relation) {
                PrayerAnchor.Relation.BEFORE ->
                    adhan - (anchor.offsetMinutes ?: DEFAULT_BEFORE_MINUTES) * 60_000L
                PrayerAnchor.Relation.AFTER ->
                    if (anchor.offsetMinutes != null) adhan + anchor.offsetMinutes * 60_000L
                    else adhan + (iqamahGapMinutes + DEFAULT_AFTER_PRAYER_MINUTES) * 60_000L
            }
        }
        return at(today)?.takeIf { it > now } ?: at(tomorrow)?.takeIf { it > now }
    }

    fun describe(anchor: PrayerAnchor): String {
        val name = PrayerWindows.label(anchor.prayer)
        val rel = anchor.relation.name.lowercase()
        return if (anchor.offsetMinutes != null) "${anchor.offsetMinutes} min $rel $name" else "$rel $name"
    }

    /** Uses the device's saved location and calculation method. */
    fun resolveOnDevice(context: Context, anchor: PrayerAnchor, now: Long = System.currentTimeMillis()): Long? {
        val lat = Settings.lat(context)
        val lon = Settings.lon(context)
        val today = Calendar.getInstance().apply { timeInMillis = now }
        val tomorrow = Calendar.getInstance().apply { timeInMillis = now; add(Calendar.DAY_OF_YEAR, 1) }
        val todayTimes = SalahScheduler.timesForDate(context, lat, lon, today)
        val gap = todayTimes[anchor.prayer]?.let { adhan ->
            ((com.jannahos.siraj.prayer.PrayerProfile.iqamahAt(context, anchor.prayer, adhan, today) - adhan) / 60_000L).toInt()
        } ?: Settings.getIqamahGap(context)
        return resolve(
            anchor,
            todayTimes,
            SalahScheduler.timesForDate(context, lat, lon, tomorrow),
            gap.coerceIn(1, 180),
            now
        )
    }
}
