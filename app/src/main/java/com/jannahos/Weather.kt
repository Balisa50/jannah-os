package com.jannahos

import android.content.Context
import java.net.HttpURLConnection
import java.net.URL

/**
 * Optional rain warning for people who plan to pray at the masjid. Off by default: it is the
 * only SIRAJ feature that goes online, sending a rounded location (about 10 km) to the free
 * Open-Meteo forecast (no account, no key). Checked at most every six hours.
 */
object Weather {
    private const val PREFS = "siraj_weather"
    private const val EVERY_MS = 6 * 60 * 60_000L
    const val LIKELY = 60

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    fun enabled(c: Context) = prefs(c).getBoolean("on", false)
    fun setEnabled(c: Context, v: Boolean) {
        prefs(c).edit().putBoolean("on", v).putLong("fetched", 0L).apply()
        if (v) refreshIfStale(c)
    }

    /** Pure: hour start (epoch seconds) to precipitation probability, from Open-Meteo's JSON. */
    fun parse(json: String): Map<Long, Int> {
        val hourly = json.substringAfter("\"hourly\":", "")
        val times = Regex("\"time\":\\[([^\\]]*)]").find(hourly)?.groupValues?.get(1)?.split(',')?.mapNotNull { it.trim().toLongOrNull() }.orEmpty()
        val probs = Regex("\"precipitation_probability\":\\[([^\\]]*)]").find(hourly)?.groupValues?.get(1)?.split(',')?.map { it.trim().toIntOrNull() }.orEmpty()
        return times.zip(probs).mapNotNull { (t, p) -> p?.let { t to it } }.toMap()
    }

    /** Pure: whether rain is likely in the hour around [atMillis]. */
    fun likely(hours: Map<Long, Int>, atMillis: Long): Boolean {
        val hourStart = (atMillis / 1000) / 3600 * 3600
        return (hours[hourStart] ?: 0) >= LIKELY || (hours[hourStart + 3600] ?: 0) >= LIKELY && atMillis / 1000 - hourStart > 1800
    }

    private fun stored(c: Context): Map<Long, Int> =
        prefs(c).getString("hours", null)?.split(';')?.mapNotNull { e ->
            val (t, p) = e.split('=').let { if (it.size == 2) it[0] to it[1] else return@mapNotNull null }
            t.toLongOrNull()?.let { tt -> p.toIntOrNull()?.let { tt to it } }
        }?.toMap().orEmpty()

    /** True if the person turned this on and rain is likely around [atMillis]. */
    fun rainLikely(c: Context, atMillis: Long): Boolean = enabled(c) && likely(stored(c), atMillis)

    fun refreshIfStale(c: Context) {
        if (!enabled(c)) return
        val p = prefs(c)
        if (System.currentTimeMillis() - p.getLong("fetched", 0L) < EVERY_MS) return
        val lat = Settings.lat(c); val lon = Settings.lon(c)
        if (lat == 0.0 && lon == 0.0) return
        val app = c.applicationContext
        Thread {
            runCatching {
                val url = URL("https://api.open-meteo.com/v1/forecast?latitude=%.1f&longitude=%.1f&hourly=precipitation_probability&forecast_days=2&timeformat=unixtime"
                    .format(java.util.Locale.US, lat, lon))
                val conn = (url.openConnection() as HttpURLConnection).apply { connectTimeout = 10_000; readTimeout = 10_000 }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                val hours = parse(body)
                if (hours.isNotEmpty()) {
                    prefs(app).edit().putString("hours", hours.entries.joinToString(";") { "${it.key}=${it.value}" })
                        .putLong("fetched", System.currentTimeMillis()).apply()
                }
            }
        }.start()
    }
}
