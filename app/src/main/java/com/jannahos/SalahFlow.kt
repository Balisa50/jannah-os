package com.jannahos

import android.content.Context

/**
 * When each prayer's time runs out, and whether you've said you're going to pray.
 * Nothing is tracked: a response is kept for two days only, so reminders know to stop.
 */
object SalahFlow {
    private const val PREFS = "siraj_salah_flow"
    private const val KEEP_MS = 2 * 24 * 60 * 60_000L
    const val LAST_CHANCE_MINUTES = 20

    /**
     * Pure: when the time for [key] ends. Fajr at sunrise; Dhuhr, Asr and Maghrib at the
     * next prayer; Isha at the middle of the night between Maghrib and the next Fajr
     * ("the time of Isha is until the middle of the night", Sahih Muslim 612).
     */
    fun windowEnd(key: String, today: Map<String, Long>, nextFajr: Long?): Long? = when (key) {
        "fajr" -> today["sunrise"]
        "dhuhr" -> today["asr"]
        "asr" -> today["maghrib"]
        "maghrib" -> today["isha"]
        "isha" -> {
            val maghrib = today["maghrib"]
            if (maghrib != null && nextFajr != null && nextFajr > maghrib) maghrib + (nextFajr - maghrib) / 2 else null
        }
        else -> null
    }

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** "I'm going to pray" for the prayer whose adhan was at [adhanAt]. */
    fun respond(c: Context, adhanAt: Long, now: Long = System.currentTimeMillis()) {
        val p = prefs(c)
        val e = p.edit().putBoolean("going:$adhanAt", true)
        stale(p.all.keys, now).forEach { e.remove(it) }
        e.apply()
    }

    fun responded(c: Context, adhanAt: Long): Boolean = adhanAt > 0 && prefs(c).getBoolean("going:$adhanAt", false)

    /** Pure: response keys older than two days, to erase. */
    fun stale(keys: Collection<String>, now: Long): List<String> =
        keys.filter { k -> k.substringAfter("going:", "").toLongOrNull()?.let { now - it > KEEP_MS } ?: false }

    // Fajr rings loud by default (vibration alone rarely wakes anyone); other alerts are silent.
    fun fajrSound(c: Context) = prefs(c).getBoolean("fajr_sound", true)
    fun setFajrSound(c: Context, v: Boolean) = prefs(c).edit().putBoolean("fajr_sound", v).apply()
}
