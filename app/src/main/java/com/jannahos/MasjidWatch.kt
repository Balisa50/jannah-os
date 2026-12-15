package com.jannahos

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.jannahos.siraj.prayer.PrayerProfile

/**
 * Masjid mode. Starts only when the person taps "I'm going to pray" and ends when they leave
 * the masjid, or 75 minutes after iqamah. Arriving and staying through the prayer counts as
 * prayed: the phone opens back up as they walk out. Nothing about the walk is stored or sent.
 *
 * Started by a tap, so Android lets it use "while using the app" location; SIRAJ never asks
 * for location all the time.
 */
class MasjidWatch : Service(), SensorEventListener {
    private val handler = Handler(Looper.getMainLooper())
    private var tracker = MasjidTracker(Long.MAX_VALUE)
    private var prayer = ""
    private var adhanAt = 0L
    private var rateMs = 0L

    private var stepsAtStart = -1f
    private var stepsNow = -1f
    private var walked = 0

    private val fixes = object : Masjid.Fixes() {
        override fun onLocationChanged(l: Location) = onFix(l)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val name = intent?.getStringExtra("prayer").orEmpty()
        val adhan = intent?.getLongExtra(PrayerReminderReceiver.EXTRA_ADHAN_AT, 0L) ?: 0L
        val iqamah = intent?.getLongExtra(PrayerReminderReceiver.EXTRA_IQAMAH_AT, 0L) ?: 0L
        if (intent?.action != STOP && name.isNotEmpty()) { prayer = name; adhanAt = adhan }
        // Android requires this call even when there is nothing to do.
        foreground()
        if (intent?.action == STOP || name.isEmpty()) { stopSelf(); return START_NOT_STICKY }
        SalahFlow.going(this, prayer, adhanAt)
        if (!Masjid.ready(this, prayer) || adhanAt <= 0) { stopSelf(); return START_NOT_STICKY }

        tracker = MasjidTracker(MasjidTracker.prayedAfter(adhanAt, iqamah, PrayerProfile.hasIqamahRule(this, prayer.lowercase())))
        stepsAtStart = -1f; stepsNow = -1f; walked = 0; rateMs = 0L
        listen(15_000L)
        countSteps()
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ stopSelf() }, (maxOf(adhanAt, iqamah) + GIVE_UP_MS - System.currentTimeMillis()).coerceAtLeast(60_000L))
        return START_NOT_STICKY
    }

    private fun onFix(l: Location) {
        val here = Masjid.Place(l.latitude, l.longitude)
        val metres = Masjid.places(this).minOfOrNull { Masjid.metres(it, here) } ?: run { stopSelf(); return }
        val before = tracker.state
        val now = tracker.fix(System.currentTimeMillis(), metres, if (l.hasAccuracy()) l.accuracy.toDouble() else 100.0)
        if (now != before) {
            if (now == MasjidTracker.State.THERE && stepsAtStart >= 0) walked = (stepsNow - stepsAtStart).toInt()
            if (now == MasjidTracker.State.PRAYED) { finished(); return }
            foreground()
        }
        // Far away or settled inside, look less often: kinder to the battery.
        listen(when { now == MasjidTracker.State.THERE -> 30_000L; metres > 1_500 -> 60_000L; else -> 15_000L })
    }

    private fun finished() {
        if (PrayerWindow.current(this)?.adhanAt == adhanAt) PrayerWindow.prayed(this)
        val nm = getSystemService(NotificationManager::class.java)
        runCatching {
            nm.notify(DONE_ID, base().setContentTitle(tr("{0} at the masjid", prayer))
                .setContentText(if (walked > 20) tr("{0} steps there", walked) else null)
                .setAutoCancel(true).setTimeoutAfter(30 * 60_000L).build())
        }
        stopSelf()
    }

    private fun listen(everyMs: Long) {
        if (everyMs == rateMs) return
        rateMs = everyMs
        val m = getSystemService(LocationManager::class.java) ?: return
        runCatching { m.removeUpdates(fixes) }
        try {
            Masjid.providers(m).forEach { m.requestLocationUpdates(it, everyMs, 0f, fixes, Looper.getMainLooper()) }
        } catch (_: SecurityException) { stopSelf() }
    }

    private fun countSteps() {
        if (Build.VERSION.SDK_INT >= 29 && checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED) return
        val s = getSystemService(SensorManager::class.java) ?: return
        s.unregisterListener(this)
        s.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)?.let { s.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
    }

    override fun onSensorChanged(e: SensorEvent) {
        stepsNow = e.values[0]
        if (stepsAtStart < 0) stepsAtStart = stepsNow
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun base(): NotificationCompat.Builder {
        if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, tr("Masjid"), NotificationManager.IMPORTANCE_LOW))
        return NotificationCompat.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_stat_prayer).setSilent(true)
    }

    private fun foreground() {
        val stop = PendingIntent.getService(this, ID, Intent(this, MasjidWatch::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE)
        val n: Notification = base()
            .setContentTitle(if (tracker.state == MasjidTracker.State.THERE) tr("At the masjid") else tr("Going to {0}", prayer))
            .setOngoing(true).addAction(0, tr("Stop"), stop).build()
        // Android 14+ refuses the location type without the permission, so fall back to a plain one and stop.
        val location = ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        when {
            Build.VERSION.SDK_INT >= 34 && !Masjid.allowed(this) -> startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            Build.VERSION.SDK_INT >= 29 -> runCatching { startForeground(ID, n, location) }.onFailure {
                if (Build.VERSION.SDK_INT >= 34) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            }
            else -> startForeground(ID, n)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        runCatching { getSystemService(LocationManager::class.java)?.removeUpdates(fixes) }
        getSystemService(SensorManager::class.java)?.unregisterListener(this)
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "siraj_masjid"
        private const val ID = 7340
        private const val DONE_ID = 7341
        private const val STOP = "app.siraj.MASJID_STOP"
        private const val GIVE_UP_MS = 75 * 60_000L

        fun intent(c: Context, prayer: String, adhanAt: Long, iqamahAt: Long): Intent = Intent(c, MasjidWatch::class.java)
            .putExtra("prayer", prayer)
            .putExtra(PrayerReminderReceiver.EXTRA_ADHAN_AT, adhanAt)
            .putExtra(PrayerReminderReceiver.EXTRA_IQAMAH_AT, iqamahAt)
    }
}
