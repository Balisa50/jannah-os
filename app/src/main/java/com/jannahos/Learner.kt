package com.jannahos

import android.content.Context
import org.json.JSONObject
import java.util.Calendar
import kotlin.math.ln
import kotlin.math.max
import kotlin.random.Random

/**
 * What SIRAJ learns about this one person, on this phone only.
 *
 * Reminder timing is a small contextual bandit (Thompson sampling): for each prayer, on
 * weekdays and weekends, it tries first-reminder times of 60, 45 or 30 minutes before the
 * adhan and keeps the one that gets the person to answer before iqamah. Answered on time
 * scores 1, answered late 0.5, missed 0.
 *
 * Reactance: if the person seems to be fighting the lock (emergencies used up, "I chose not
 * to pray", the blocker switched off), the lock eases for three days instead of pushing
 * harder, so they don't uninstall the help they need.
 */
object Learner {
    private const val PREFS = "siraj_learner"
    val LEADS = listOf(60, 45, 30)
    private const val DAY_MS = 24L * 60 * 60_000L
    const val EASE_DAYS = 3

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ---- Thompson sampling over Beta(successes + 1, failures + 1)

    data class Arm(val wins: Double, val losses: Double)

    /** Pure: a Beta(a, b) draw for a, b >= 1, via two Gamma draws. */
    fun beta(a: Double, b: Double, rnd: Random): Double {
        val x = gamma(a, rnd); val y = gamma(b, rnd)
        return x / (x + y)
    }

    /** Marsaglia-Tsang Gamma(k, 1) for k >= 1. */
    private fun gamma(k: Double, rnd: Random): Double {
        val d = k - 1.0 / 3; val c = 1 / kotlin.math.sqrt(9 * d)
        while (true) {
            var x: Double; var v: Double
            do {
                // Standard normal via Box-Muller.
                val u1 = max(rnd.nextDouble(), 1e-12); val u2 = rnd.nextDouble()
                x = kotlin.math.sqrt(-2 * ln(u1)) * kotlin.math.cos(2 * Math.PI * u2)
                v = 1 + c * x
            } while (v <= 0)
            v *= v * v
            val u = rnd.nextDouble()
            if (u < 1 - 0.0331 * x * x * x * x || ln(u) < 0.5 * x * x + d * (1 - v + ln(v))) return d * v
        }
    }

    /** Pure: the arm whose sampled success rate is highest. */
    fun choose(arms: List<Arm>, rnd: Random): Int =
        arms.indices.maxByOrNull { beta(arms[it].wins + 1, arms[it].losses + 1, rnd) } ?: 0

    private fun context(prayer: String, day: Calendar): String {
        val dow = day.get(Calendar.DAY_OF_WEEK)
        val weekend = dow == Calendar.SATURDAY || dow == Calendar.SUNDAY
        return prayer.lowercase() + if (weekend) ":we" else ":wd"
    }

    private fun arms(c: Context, ctx: String): List<Arm> {
        val o = runCatching { JSONObject(prefs(c).getString("arms:$ctx", "{}")!!) }.getOrDefault(JSONObject())
        return LEADS.map { lead -> Arm(o.optDouble("w$lead", 0.0), o.optDouble("l$lead", 0.0)) }
    }

    /** The first-reminder lead (minutes) for the prayer whose adhan is at [adhanAt]; fixed once chosen. */
    fun leadFor(c: Context, prayer: String, adhanAt: Long, rnd: Random = Random.Default): Int {
        val p = prefs(c)
        val key = "lead:$adhanAt"
        p.getInt(key, -1).takeIf { it > 0 }?.let { return it }
        val ctx = context(prayer, Calendar.getInstance().apply { timeInMillis = adhanAt })
        val lead = LEADS[choose(arms(c, ctx), rnd)]
        p.edit().putInt(key, lead).putString("ctx:$adhanAt", ctx).apply()
        return lead
    }

    /** Scores the lead used for that prayer: 1 on time, 0.5 late, 0 missed. Each prayer counts once. */
    fun reward(c: Context, adhanAt: Long, score: Double) {
        val p = prefs(c)
        val lead = p.getInt("lead:$adhanAt", -1)
        val ctx = p.getString("ctx:$adhanAt", null)
        if (lead <= 0 || ctx == null) return
        val o = runCatching { JSONObject(p.getString("arms:$ctx", "{}")!!) }.getOrDefault(JSONObject())
        o.put("w$lead", o.optDouble("w$lead", 0.0) + score)
        o.put("l$lead", o.optDouble("l$lead", 0.0) + (1 - score))
        val e = p.edit().putString("arms:$ctx", o.toString()).remove("lead:$adhanAt").remove("ctx:$adhanAt")
        // Forget choices older than three days that never got a result.
        val now = System.currentTimeMillis()
        p.all.keys.filter { it.startsWith("lead:") || it.startsWith("ctx:") }
            .filter { k -> k.substringAfter(':').toLongOrNull()?.let { now - it > EASE_DAYS * DAY_MS } ?: false }
            .forEach { e.remove(it) }
        e.apply()
    }

    /** For Settings: the lead that works best so far for a prayer on weekdays, if it has learned enough. */
    fun bestLead(c: Context, prayer: String): Int? {
        val arms = arms(c, prayer.lowercase() + ":wd")
        if (arms.sumOf { it.wins + it.losses } < 5) return null
        return LEADS[arms.indices.maxByOrNull { (arms[it].wins + 1) / (arms[it].wins + arms[it].losses + 2) } ?: 0]
    }

    // ---- Reactance: ease off instead of pushing someone into uninstalling

    data class Signals(val heavyEmergencyDays: Int, val choseNotToPray: Int, val blockerSwitchedOff: Boolean)

    /** Pure: whether the person seems to be fighting the lock. */
    fun fighting(s: Signals): Boolean =
        s.heavyEmergencyDays >= 2 || s.choseNotToPray >= 3 || s.blockerSwitchedOff

    /** Records that today ran out of (or nearly out of) emergencies. */
    fun noteEmergency(c: Context, usedToday: Int, day: String) {
        if (usedToday < 2) return
        val p = prefs(c)
        val days = p.getStringSet("heavy_days", emptySet()).orEmpty() + day
        p.edit().putStringSet("heavy_days", days.sorted().takeLast(7).toSet()).apply()
    }

    /** The blocker has run at least once, so finding it off later means it was switched off. */
    fun noteBlockerOn(c: Context) = prefs(c).edit().putBoolean("blocker_seen", true).apply()

    private fun signals(c: Context, now: Long): Signals {
        val fmt = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US)
        val lastWeek = (0..6).map { fmt.format(java.util.Date(now - it * DAY_MS)) }.toSet()
        val heavy = prefs(c).getStringSet("heavy_days", emptySet()).orEmpty().count { it in lastWeek }
        val chose = PrayerLog.misses(c).count { it.reason == PrayerLog.Reason.CHOSE && now - it.at < 7 * DAY_MS }
        val off = PrayerWindow.blockOn(c) && prefs(c).getBoolean("blocker_seen", false) && !AppBlocker.enabled(c)
        return Signals(heavy, chose, off)
    }

    /** True while the lock is eased. Starts a three-day ease when the person is fighting it. */
    fun easing(c: Context, now: Long = System.currentTimeMillis()): Boolean {
        val p = prefs(c)
        val until = p.getLong("ease_until", 0L)
        if (until > now) return true
        if (PrayerLog.keepStrict(c)) return false
        if (now - p.getLong("ease_ended", 0L) < 7 * DAY_MS) return false // at most once a week
        if (!fighting(signals(c, now))) return false
        p.edit().putLong("ease_until", now + EASE_DAYS * DAY_MS).putLong("ease_ended", now + EASE_DAYS * DAY_MS).apply()
        return true
    }
}
