package com.jannahos.siraj.flow

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.jannahos.NotificationAccess
import com.jannahos.PrayerNotifications
import com.jannahos.R
import com.jannahos.siraj.layer.PrayNow
import com.jannahos.siraj.layer.PrayerWindows
import com.jannahos.siraj.layer.ProtectedWindow
import com.jannahos.siraj.prayer.PrayerProfile

/**
 * Focus until salah: one tap holds notifications from now through the next prayer.
 * Focus ends at your masjid's iqamah minus walking time, with a "time to go" alert
 * that offers Park it; Salah Shield releases everything in one batch after salah.
 * (Focus-until-the-next-prayer timers exist elsewhere; ending at the iqamah and
 * handing over to the Shield is SIRAJ's part.)
 */
object FocusUntilSalah {
    private const val PREFS = "siraj_focus"
    const val END_ID = 41_004

    data class Plan(val prayer: String, val adhan: Long, val iqamah: Long, val focusEnd: Long, val releaseAt: Long)

    /** Pure: the focus plan for the next salah window, or null if none is ahead. */
    fun plan(window: ProtectedWindow?, iqamah: Long, walkMinutes: Int, afterPrayerMinutes: Int, now: Long): Plan? {
        val w = window ?: return null
        if (iqamah <= now) return null
        val focusEnd = maxOf(now + 60_000L, iqamah - walkMinutes * 60_000L)
        return Plan(w.prayer, w.start, iqamah, focusEnd, iqamah + afterPrayerMinutes * 60_000L)
    }

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    fun walkMinutes(c: Context) = prefs(c).getInt("walk_min", 5)
    fun setWalkMinutes(c: Context, v: Int) = prefs(c).edit().putInt("walk_min", v.coerceIn(0, 60)).apply()

    fun start(context: Context): Plan? {
        val now = System.currentTimeMillis()
        val windows = PrayerWindows.windowsAround(context, now)
        // If a prayer window is already open, focus is pointless: that is Pray now.
        val next = PrayerWindows.nextSalah(windows, now) ?: return null
        val key = next.prayer.lowercase().let { if (it == "jumu'ah") "dhuhr" else it }
        val iqamah = PrayerProfile.iqamahAt(context, key, next.start, PrayerProfile.dayOf(next.start))
        val p = plan(next, iqamah, walkMinutes(context), com.jannahos.siraj.layer.LayerSettings.config(context).afterPrayerMinutes, now)
            ?: return null
        com.jannahos.siraj.layer.LayerSettings.setShieldEnabled(context, true)
        PrayNow.startUntil(
            context, until = p.releaseAt,
            title = "Focus · until ${p.prayer}",
            body = "Notifications are held through ${p.prayer}. Time to go at ${clock(context, p.focusEnd)}.",
            useDnd = false, countdownTo = p.focusEnd
        )
        scheduleEnd(context, p)
        return p
    }

    private fun clock(c: Context, t: Long) = android.text.format.DateFormat.getTimeFormat(c).format(java.util.Date(t))

    private fun scheduleEnd(c: Context, p: Plan) {
        val am = c.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(
            c, END_ID,
            Intent(c, FocusEndReceiver::class.java)
                .putExtra("prayer", p.prayer).putExtra("adhan", p.adhan)
                .putExtra("iqamah", p.iqamah).putExtra("release", p.releaseAt),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        runCatching {
            if (am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, p.focusEnd, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, p.focusEnd, pi)
        }
    }
}

/** Focus is over: time to go, with Park it on the card. Notifications stay held until after salah. */
class FocusEndReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!NotificationAccess.canPost(context)) return
        PrayerNotifications.ensureChannels(context)
        val prayer = intent.getStringExtra("prayer").orEmpty()
        val iqamah = intent.getLongExtra("iqamah", 0L)
        val release = intent.getLongExtra("release", iqamah)
        val n = NotificationCompat.Builder(context, PrayerNotifications.ALERT_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_prayer)
            .setColor(Color.parseColor("#1F9E73"))
            .setContentTitle("Time to go · $prayer")
            .setContentText("Iqamah at ${android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(iqamah))}. Park your work and go.")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setWhen(iqamah).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true)
            .setAutoCancel(true)
            .setTimeoutAfter((iqamah - System.currentTimeMillis()).coerceAtLeast(60_000L) + 5 * 60_000L)
            .addAction(ParkIt.action(context, prayer, PrayerNotifications.Stage.REMINDER.name, intent.getLongExtra("adhan", 0L), iqamah, release, FocusUntilSalah.END_ID + 1))
            .build()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching { nm.notify(FocusUntilSalah.END_ID, n) }
    }
}

/** Quick Settings tile: "Focus till salah". */
class FocusTile : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        refresh()
    }

    override fun onClick() {
        super.onClick()
        if (PrayNow.isActive(applicationContext)) {
            PrayNow.stop(applicationContext)
        } else {
            val p = FocusUntilSalah.start(applicationContext)
            Toast.makeText(
                applicationContext,
                if (p != null) "Focus until ${p.prayer}. Notifications are held through salah."
                else "Set your city first, or a prayer is already in progress (use Pray now).",
                Toast.LENGTH_LONG
            ).show()
        }
        refresh()
    }

    private fun refresh() {
        val tile = qsTile ?: return
        val active = PrayNow.isActive(applicationContext)
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = if (active) "Focusing" else "Focus till salah"
        tile.updateTile()
    }
}
