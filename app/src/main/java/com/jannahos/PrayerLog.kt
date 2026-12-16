package com.jannahos

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * The person's own prayer record, kept only on this phone (90 days): missed prayers and
 * the reason they gave, and how many prayers in a row they've answered. It drives the
 * lost-time screen, weak-prayer detection and the strictness ladder. Nothing leaves the phone.
 */
object PrayerLog {
    private const val PREFS = "siraj_prayer_log"
    private const val KEEP_MS = 90L * 24 * 60 * 60_000L
    private const val DAY_MS = 24L * 60 * 60_000L

    enum class Reason {
        ASLEEP, WORK, TRAVEL, FAMILY, UNWELL, FORGOT, CHOSE;

        val label: String get() = when (this) {
            ASLEEP -> tr("I was asleep")
            WORK -> tr("I was at work or studying")
            TRAVEL -> tr("I was travelling or on the road")
            FAMILY -> tr("I was busy with family or home")
            UNWELL -> tr("I was unwell or exhausted")
            FORGOT -> tr("I forgot")
            CHOSE -> tr("I chose not to pray")
        }
    }

    data class Miss(val prayer: String, val at: Long, val reason: Reason?)

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun misses(c: Context): List<Miss> = runCatching {
        val arr = JSONArray(prefs(c).getString("misses", "[]"))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Miss(o.getString("p"), o.getLong("t"), o.optString("r").takeIf { it.isNotBlank() }?.let { r -> runCatching { Reason.valueOf(r) }.getOrNull() })
        }
    }.getOrDefault(emptyList())

    private fun save(c: Context, list: List<Miss>, now: Long) {
        val arr = JSONArray()
        list.filter { now - it.at < KEEP_MS }.forEach { m ->
            arr.put(JSONObject().put("p", m.prayer).put("t", m.at).put("r", m.reason?.name ?: ""))
        }
        prefs(c).edit().putString("misses", arr.toString()).apply()
    }

    // ---- A prayer whose time ended with no answer waits for the person to say what happened.

    data class Pending(val prayer: String, val adhanAt: Long)

    /** Pure: once another prayer has begun, the one before it is never asked about. */
    fun outdated(pendingAt: Long, todayAdhans: Collection<Long>, now: Long): Boolean =
        now - pendingAt > DAY_MS || todayAdhans.any { it <= now && it > pendingAt + 10 * 60_000L }

    fun pending(c: Context, now: Long = System.currentTimeMillis()): Pending? {
        val p = prefs(c)
        val at = p.getLong("pending_at", 0L)
        if (at <= 0) return null
        val lat = Settings.lat(c); val lon = Settings.lon(c)
        val adhans = if (lat == 0.0 && lon == 0.0) emptyList()
            else SalahScheduler.todayTimes(c, lat, lon).filterKeys { k -> SalahTracker.ALL.any { it.equals(k, true) } }.values
        if (outdated(at, adhans, now)) { clearPending(c); return null }
        return Pending(p.getString("pending_prayer", "").orEmpty(), at)
    }

    fun setPending(c: Context, prayer: String, adhanAt: Long) =
        prefs(c).edit().putString("pending_prayer", prayer).putLong("pending_at", adhanAt).apply()

    /** Answered after all (from a card): don't ask what happened. */
    fun clearPendingFor(c: Context, adhanAt: Long) { if (pending(c)?.adhanAt == adhanAt) clearPending(c) }

    private fun clearPending(c: Context) = prefs(c).edit().remove("pending_prayer").remove("pending_at").apply()

    /** The person says why they missed it. Recorded here only; the ladder steps back. */
    fun recordMiss(c: Context, prayer: String, adhanAt: Long, reason: Reason, now: Long = System.currentTimeMillis()) {
        save(c, misses(c) + Miss(prayer, adhanAt, reason), now)
        Learner.reward(c, adhanAt, 0.0)
        prefs(c).edit().putInt("in_a_row", 0).apply()
        clearPending(c)
    }

    /** They had prayed after all (late or without tapping). */
    fun prayedAfterAll(c: Context) {
        pending(c)?.let { Learner.reward(c, it.adhanAt, 0.5) }
        answered(c)
        clearPending(c)
    }

    /** Called whenever the person answers a prayer ("I'm going" / "I prayed"). */
    fun answered(c: Context) {
        val p = prefs(c)
        p.edit().putInt("in_a_row", p.getInt("in_a_row", 0) + 1).apply()
    }

    fun inARow(c: Context) = prefs(c).getInt("in_a_row", 0)

    // ---- What the record tells us

    /** Pure: the prayer missed most in the last 30 days (at least twice), or null. */
    fun weakPrayer(misses: List<Miss>, now: Long): String? =
        misses.filter { now - it.at < 30 * DAY_MS }
            .groupingBy { it.prayer.lowercase() }.eachCount()
            .filter { it.value >= 2 }
            .maxByOrNull { it.value }?.key

    /** Pure: the reason that keeps coming back for a prayer (at least twice in 30 days). */
    fun usualReason(misses: List<Miss>, prayer: String, now: Long): Reason? =
        misses.filter { it.prayer.equals(prayer, true) && now - it.at < 30 * DAY_MS && it.reason != null }
            .groupingBy { it.reason!! }.eachCount()
            .filter { it.value >= 2 }
            .maxByOrNull { it.value }?.key

    fun weakPrayer(c: Context, now: Long = System.currentTimeMillis()) = weakPrayer(misses(c), now)

    /** How SIRAJ adapts a prayer from the person's own answers over the last 30 days. */
    data class Adapt(val loud: Boolean, val early: Boolean, val nudges: Boolean)

    /** Pure: asleep -> louder; work or a weak prayer -> earlier; forgot -> earlier and nudges. */
    fun adapt(misses: List<Miss>, prayer: String, now: Long): Adapt {
        val recent = misses.filter { it.prayer.equals(prayer, true) && now - it.at < 30 * DAY_MS }
        val reasons = recent.mapNotNull { it.reason }.toSet()
        val weak = weakPrayer(misses, now) == prayer.lowercase()
        return Adapt(
            loud = Reason.ASLEEP in reasons || weak,
            early = Reason.WORK in reasons || Reason.FORGOT in reasons || weak,
            nudges = Reason.FORGOT in reasons
        )
    }

    fun adapt(c: Context, prayer: String, now: Long = System.currentTimeMillis()) = adapt(misses(c), prayer, now)

    // ---- Strictness ladder: strong at first, lighter as the habit holds, back up after a miss.

    /** STRONG: the person's own settings. STEADY: from 5 min before iqamah. SETTLED: only the hardest prayer. */
    enum class Level { STRONG, STEADY, SETTLED }

    /** Pure. */
    fun level(inARow: Int): Level = when {
        inARow >= 100 -> Level.SETTLED
        inARow >= 30 -> Level.STEADY
        else -> Level.STRONG
    }

    fun keepStrict(c: Context) = prefs(c).getBoolean("keep_strict", false)
    fun setKeepStrict(c: Context, v: Boolean) = prefs(c).edit().putBoolean("keep_strict", v).apply()

    fun level(c: Context): Level = if (keepStrict(c)) Level.STRONG else level(inARow(c))
}
