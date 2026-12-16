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
        if (adhanAt > 0 && !responded(c, adhanAt)) {
            PrayerLog.answered(c)
            val iqamah = iqamahFor(c, adhanAt)
            Learner.reward(c, adhanAt, if (iqamah == null || now <= iqamah + 60_000L) 1.0 else 0.5)
        }
        PrayerLog.clearPendingFor(c, adhanAt)
        val p = prefs(c)
        val e = p.edit().putBoolean("going:$adhanAt", true)
        stale(p.all.keys, now).forEach { e.remove(it) }
        e.apply()
    }

    /**
     * "I'm going to pray", from a card or the prayer screen: the alerts stop. Silence and paused
     * apps stay until "I prayed", leaving the masjid, or the end of the window.
     */
    fun going(c: Context, prayer: String, adhanAt: Long) {
        respond(c, adhanAt)
        PrayerVibration.stop(c)
        PrayerSound.stop(c)
        PrayerNotifications.clear(c, prayer)
    }

    /** What should notice this prayer after the tap: the walk to the masjid, the pocket, or nothing. */
    fun follower(c: Context, prayer: String, adhanAt: Long, iqamahAt: Long): android.content.Intent? = when {
        adhanAt <= 0 -> null
        Masjid.ready(c, prayer) -> MasjidWatch.intent(c, prayer, adhanAt, iqamahAt)
        PocketWatch.enabled(c) -> PocketWatch.intent(c, prayer, adhanAt, going = true)
        else -> null
    }

    fun responded(c: Context, adhanAt: Long): Boolean = adhanAt > 0 && prefs(c).getBoolean("going:$adhanAt", false)

    /** Pure: response keys older than two days, to erase. */
    fun stale(keys: Collection<String>, now: Long): List<String> =
        keys.filter { k -> k.takeIf { it.startsWith("going:") || it.startsWith("iqamah:") }?.substringAfter(':')?.toLongOrNull()?.let { now - it > KEEP_MS } ?: false }

    // Tahajjud: off by default; minutes before Fajr, or 0 for the start of the last third of the night.
    fun tahajjudOn(c: Context) = prefs(c).getBoolean("tahajjud", false)
    fun setTahajjudOn(c: Context, v: Boolean) = prefs(c).edit().putBoolean("tahajjud", v).apply()
    fun tahajjudBeforeFajr(c: Context) = prefs(c).getInt("tahajjud_before", 60)
    fun setTahajjudBeforeFajr(c: Context, v: Int) = prefs(c).edit().putInt("tahajjud_before", v).apply()
    val TAHAJJUD_CHOICES = listOf(30, 45, 60, 90, 0)

    /** Pure: when Tahajjud should ring: N minutes before Fajr, or (N = 0) the last third of the night after Maghrib. */
    fun tahajjudAt(previousMaghrib: Long, fajr: Long, beforeFajrMinutes: Int): Long =
        if (beforeFajrMinutes > 0) fajr - beforeFajrMinutes * 60_000L else fajr - (fajr - previousMaghrib) / 3

    // Fajr: the alarm keeps ringing until the phone feels you walk FAJR_STEPS steps. On by default.
    const val FAJR_STEPS = 20
    const val FAJR_RING_MS = 10 * 60_000L
    fun fajrWalk(c: Context) = prefs(c).getBoolean("fajr_walk", true)
    fun setFajrWalk(c: Context, v: Boolean) = prefs(c).edit().putBoolean("fajr_walk", v).apply()

    // Fajr and Tahajjud ring by default (vibration alone rarely wakes anyone); other prayers only if switched on, see PrayerSound.
    fun fajrSound(c: Context) = prefs(c).getBoolean("fajr_sound", true)
    fun setFajrSound(c: Context, v: Boolean) = prefs(c).edit().putBoolean("fajr_sound", v).apply()

    /** Iqamah for the prayer whose adhan was at [adhanAt], if a scheduled alarm recorded it. */
    private fun iqamahFor(c: Context, adhanAt: Long): Long? =
        prefs(c).getLong("iqamah:$adhanAt", 0L).takeIf { it > 0 }

    fun rememberIqamah(c: Context, adhanAt: Long, iqamahAt: Long) {
        if (adhanAt > 0 && iqamahAt > adhanAt) prefs(c).edit().putLong("iqamah:$adhanAt", iqamahAt).apply()
    }
}
