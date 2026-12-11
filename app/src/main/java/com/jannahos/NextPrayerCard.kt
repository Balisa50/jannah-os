package com.jannahos

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import androidx.core.app.NotificationCompat
import com.jannahos.siraj.prayer.PrayerProfile
import java.util.Calendar

/**
 * An always-there, silent card on the lock screen: the next prayer and a live countdown
 * to it. Re-posted whenever a prayer alarm fires, the app opens or the phone restarts,
 * so it always points at the coming prayer. It never buzzes; the prayer alerts do that.
 */
object NextPrayerCard {
    private const val CHANNEL = "siraj_next_prayer_v1"
    private const val ID = 9_900
    private const val PREFS = "siraj_next_card"
    private val ORDER = listOf("fajr", "dhuhr", "asr", "maghrib", "isha")

    fun enabled(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("enabled", true)
    fun setEnabled(c: Context, v: Boolean) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("enabled", v).apply()
        if (v) refresh(c) else cancel(c)
    }

    /** Pure: the first prayer after [now] today, else tomorrow's Fajr. */
    fun next(today: Map<String, Long>, tomorrowFajr: Long?, now: Long): Pair<String, Long>? =
        ORDER.firstOrNull { (today[it] ?: 0L) > now }?.let { it to today.getValue(it) }
            ?: tomorrowFajr?.let { "fajr" to it }

    fun refresh(c: Context) {
        if (!enabled(c) || !NotificationAccess.canPost(c)) return
        val lat = Settings.lat(c); val lon = Settings.lon(c)
        if (lat == 0.0 && lon == 0.0) return
        val now = System.currentTimeMillis()
        val today = runCatching { SalahScheduler.todayTimes(c, lat, lon) }.getOrDefault(emptyMap())
        val tomorrowFajr = runCatching {
            SalahScheduler.timesForDate(c, lat, lon, Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) })["fajr"]
        }.getOrNull()
        val (key, adhan) = next(today, tomorrowFajr, now) ?: return
        val clock = android.text.format.DateFormat.getTimeFormat(c)
        val iqamah = if (PrayerProfile.hasIqamahRule(c, key)) PrayerProfile.iqamahAt(c, key, adhan, PrayerProfile.dayOf(adhan)) else null
        val name = SalahTracker.label(key)
        val detail = "Adhan ${clock.format(java.util.Date(adhan))}" + (iqamah?.let { " · Iqamah ${clock.format(java.util.Date(it))}" } ?: "")

        val nm = c.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Next prayer", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "A silent countdown to the next prayer, always on the lock screen."
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                enableVibration(false)
                setSound(null, null)
                setShowBadge(false)
            })
        }
        val open = PendingIntent.getActivity(
            c, ID, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        fun build() = NotificationCompat.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_prayer)
            .setColor(Color.parseColor("#1F9E73"))
            .setContentTitle("$name in")
            .setContentText(detail)
            .setSubText("Next prayer")
            .setWhen(adhan)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(open)
        val n = build().setPublicVersion(build().build()).build()
        runCatching { nm.notify(ID, n) }
    }

    fun cancel(c: Context) {
        runCatching { c.getSystemService(NotificationManager::class.java)?.cancel(ID) }
    }
}
