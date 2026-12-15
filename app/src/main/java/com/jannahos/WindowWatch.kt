package com.jannahos

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat

/**
 * Runs only while a prayer window is open. When the person unlocks the phone and hasn't
 * answered yet, that is the moment to nudge: "You picked up your phone. It's Asr." Cues tied
 * to real moments build the habit better than clock alarms alone. At most once every
 * 3 minutes; nothing is recorded.
 */
class WindowWatch : Service() {
    private var receiver: BroadcastReceiver? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, tr("Prayer time"), NotificationManager.IMPORTANCE_MIN))
        }
        val open = PrayerWindow.current(this)
        val n: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_prayer)
            .setContentTitle(tr("It's time for {0}", open?.prayer?.ifBlank { null } ?: tr("Salah")))
            .setOngoing(true).setSilent(true).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(ID, n)
        if (open == null) { stopSelf(); return START_NOT_STICKY }

        if (receiver == null) {
            receiver = object : BroadcastReceiver() {
                override fun onReceive(c: Context, i: Intent) = onUnlock()
            }
            registerReceiver(receiver, IntentFilter(Intent.ACTION_USER_PRESENT))
        }
        return START_NOT_STICKY
    }

    private fun onUnlock() {
        val open = PrayerWindow.current(this) ?: run { stopSelf(); return }
        if (SalahFlow.responded(this, open.adhanAt)) { stopSelf(); return }
        val p = getSharedPreferences("siraj_window_watch", MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (now - p.getLong("last", 0L) < 3 * 60_000L) return
        p.edit().putLong("last", now).apply()
        PrayerVibration.play(this, PrayerVibration.Strength.SHORT)
        PrayerNotifications.post(this, open.prayer, PrayerNotifications.Stage.PICKED_UP, open.adhanAt, open.until,
            android.app.PendingIntent.getActivity(this, ID, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT))
    }

    override fun onDestroy() {
        receiver?.let { runCatching { unregisterReceiver(it) } }
        receiver = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "siraj_window_watch"
        private const val ID = 7330

        fun start(c: Context) = runCatching {
            val i = Intent(c, WindowWatch::class.java)
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i)
        }

        fun stop(c: Context) = runCatching { c.stopService(Intent(c, WindowWatch::class.java)) }
    }
}
