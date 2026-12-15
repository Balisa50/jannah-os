package com.jannahos

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** The person's masjids: saved by standing in them, kept only on this phone. */
object Masjid {
    data class Place(val lat: Double, val lon: Double)

    private const val PREFS = "siraj_masjid"
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun places(c: Context): List<Place> = decode(prefs(c).getString("places", "").orEmpty())
    fun add(c: Context, p: Place) = save(c, places(c).filter { metres(it, p) > MasjidTracker.RADIUS_M } + p)
    fun remove(c: Context, p: Place) = save(c, places(c) - p)
    private fun save(c: Context, l: List<Place>) = prefs(c).edit().putString("places", encode(l)).apply()

    /** Pure. */
    fun encode(l: List<Place>): String = l.joinToString(";") { "${it.lat},${it.lon}" }
    fun decode(s: String): List<Place> = s.split(';').mapNotNull { e ->
        val p = e.split(',').mapNotNull { it.toDoubleOrNull() }
        if (p.size == 2) Place(p[0], p[1]) else null
    }

    /** Pure: distance between two points on the ground. */
    fun metres(a: Place, b: Place): Double {
        val dLat = Math.toRadians(b.lat - a.lat); val dLon = Math.toRadians(b.lon - a.lon)
        val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLon / 2).pow(2)
        return 2 * 6_371_000.0 * asin(min(1.0, sqrt(h)))
    }

    fun allowed(c: Context): Boolean =
        c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Whether "I'm going to pray" should follow the walk for this prayer. */
    fun ready(c: Context, prayer: String): Boolean =
        allowed(c) && places(c).isNotEmpty() &&
            PrayerPlan.place(c, prayer).let { it != PrayerPlan.Place.HOME && it != PrayerPlan.Place.WORK }

    internal fun providers(m: LocationManager): List<String> = listOfNotNull(
        LocationManager.GPS_PROVIDER,
        if (Build.VERSION.SDK_INT >= 31) LocationManager.FUSED_PROVIDER else LocationManager.NETWORK_PROVIDER
    ).filter { runCatching { m.isProviderEnabled(it) }.getOrDefault(false) }

    /** Where the person is standing now, to [GOOD_M] metres, or null after 20 seconds. Returns a way to cancel. */
    fun locate(c: Context, onResult: (Place?) -> Unit): () -> Unit {
        val m = c.getSystemService(LocationManager::class.java)
        val providers = m?.let { providers(it) }.orEmpty()
        if (m == null || !allowed(c) || providers.isEmpty()) { onResult(null); return {} }
        val handler = Handler(Looper.getMainLooper())
        var done = false
        lateinit var listener: LocationListener
        fun finish(p: Place?, report: Boolean = true) {
            if (done) return
            done = true
            handler.removeCallbacksAndMessages(null)
            runCatching { m.removeUpdates(listener) }
            if (report) onResult(p)
        }
        listener = object : Fixes() {
            override fun onLocationChanged(l: Location) {
                if (l.hasAccuracy() && l.accuracy <= GOOD_M) finish(Place(l.latitude, l.longitude))
            }
        }
        try {
            providers.forEach { m.requestLocationUpdates(it, 1_000L, 0f, listener, Looper.getMainLooper()) }
            handler.postDelayed({ finish(null) }, 20_000L)
        } catch (_: SecurityException) { finish(null) }
        return { finish(null, report = false) }
    }

    private const val GOOD_M = 40f

    /** Older Android calls these; without them it crashes. */
    abstract class Fixes : LocationListener {
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    }
}

/**
 * Pure: turns position fixes into "on the way", "at the masjid", "prayed and left". Praying
 * means being inside until [prayedAfter] and staying at least five minutes, so walking past or
 * standing at the door doesn't count. Losing GPS indoors keeps the person inside.
 */
class MasjidTracker(private val prayedAfter: Long) {
    enum class State { GOING, THERE, PRAYED }

    var state = State.GOING
        private set
    private var arrivedAt = 0L
    private var firstOutside = 0L
    private var outside = 0

    fun fix(now: Long, metres: Double, accuracy: Double): State {
        if (accuracy > 120) return state
        when (state) {
            State.GOING -> if (metres - min(accuracy, 50.0) <= RADIUS_M) { state = State.THERE; arrivedAt = now; outside = 0 }
            State.THERE ->
                // Clearly outside, twice in a row: one stray fix through a wall isn't leaving.
                if (metres - accuracy > RADIUS_M + 60) {
                    if (outside++ == 0) firstOutside = now
                    if (outside >= 2) {
                        state = if (firstOutside >= prayedAfter && firstOutside - arrivedAt >= STAY_MS) State.PRAYED else State.GOING
                    }
                } else outside = 0
            State.PRAYED -> {}
        }
        return state
    }

    companion object {
        const val RADIUS_M = 80.0
        const val STAY_MS = 5 * 60_000L

        /** Three minutes into the congregation if the masjid's iqamah is known, else eight after the adhan. */
        fun prayedAfter(adhanAt: Long, iqamahAt: Long, iqamahKnown: Boolean): Long =
            if (iqamahKnown && iqamahAt > adhanAt) iqamahAt + 3 * 60_000L else adhanAt + 8 * 60_000L
    }
}
