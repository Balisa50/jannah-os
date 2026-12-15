package com.jannahos

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import java.util.Calendar

/**
 * Home mode: after "I'm going to pray", notices the prayer from a phone in the pocket. When the
 * rak'ahs are done it still waits: the phone opens back up only once the person walks away or
 * unlocks it, so a sunnah before the fard never ends the silence early. If it misses the
 * prayer nothing is lost; "I prayed" is always there. Movement is read and forgotten.
 */
class PocketWatch : Service(), SensorEventListener {
    private val handler = Handler(Looper.getMainLooper())
    private var counter = RakahCounter(4)
    private var walking = StepDetector()
    private var prayer = ""
    private var adhanAt = 0L
    private var wake: PowerManager.WakeLock? = null
    private var unlock: BroadcastReceiver? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val name = intent?.getStringExtra("prayer").orEmpty()
        if (intent?.action != STOP && name.isNotEmpty()) {
            prayer = name
            adhanAt = intent?.getLongExtra(PrayerReminderReceiver.EXTRA_ADHAN_AT, 0L) ?: 0L
        }
        foreground()
        if (intent?.action == STOP || name.isEmpty()) { stopSelf(); return START_NOT_STICKY }
        if (intent?.getBooleanExtra(EXTRA_GOING, false) == true) SalahFlow.going(this, prayer, adhanAt)
        val sensors = getSystemService(SensorManager::class.java)
        val accel = sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        // Answered before the adhan: the adhan itself starts this again.
        if (accel == null || System.currentTimeMillis() < adhanAt) { stopSelf(); return START_NOT_STICKY }

        val friday = Calendar.getInstance().get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY
        counter = RakahCounter(RakahCounter.expected(prayer, friday))
        walking = StepDetector()
        sensors.unregisterListener(this)
        sensors.registerListener(this, accel, 40_000) // 25 readings a second
        // The sensor sleeps with the screen off unless the processor is kept awake, for this prayer only.
        if (wake == null) wake = getSystemService(PowerManager::class.java)?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "siraj:prayer")
            ?.apply { setReferenceCounted(false) }
        wake?.acquire(MAX_MS)
        if (unlock == null) {
            unlock = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) { if (counter.finished) finished() } }
            registerReceiver(unlock, IntentFilter(Intent.ACTION_USER_PRESENT))
        }
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ if (counter.finished) finished() else stopSelf() }, MAX_MS)
        return START_NOT_STICKY
    }

    override fun onSensorChanged(e: SensorEvent) {
        val t = e.timestamp / 1_000_000
        if (!counter.add(t, e.values[0], e.values[1], e.values[2])) return
        if (walking.add(t, e.values[0], e.values[1], e.values[2]) >= WALK_AWAY) finished()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun finished() {
        val calm = Reward.calmer(this, prayer, counter.endedAt - counter.startedAt)
        if (PrayerWindow.current(this)?.adhanAt == adhanAt) PrayerWindow.prayed(this) else Reward.give(this, adhanAt)
        Reward.card(this, tr("{0} prayed", prayer), if (calm) tr("Unhurried today") else null)
        stopSelf()
    }

    private fun foreground() {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(CHANNEL, tr("Prayer time"), NotificationManager.IMPORTANCE_MIN))
        val stop = PendingIntent.getService(this, ID, Intent(this, PocketWatch::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE)
        val n: Notification = NotificationCompat.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_stat_prayer)
            .setContentTitle(tr("Phone in your pocket")).setOngoing(true).setSilent(true).addAction(0, tr("Stop"), stop).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(ID, n)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        getSystemService(SensorManager::class.java)?.unregisterListener(this)
        unlock?.let { runCatching { unregisterReceiver(it) } }
        unlock = null
        runCatching { wake?.release() }
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "siraj_pocket"
        private const val ID = 7350
        private const val STOP = "app.siraj.POCKET_STOP"
        private const val MAX_MS = 45 * 60_000L
        private const val WALK_AWAY = 12
        private const val EXTRA_GOING = "going"

        private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("siraj_pocket", Context.MODE_PRIVATE)
        fun enabled(c: Context) = prefs(c).getBoolean("on", true)
        fun setEnabled(c: Context, v: Boolean) = prefs(c).edit().putBoolean("on", v).apply()

        /** [going]: started by the tap itself, so it also stops the alerts. */
        fun intent(c: Context, prayer: String, adhanAt: Long, going: Boolean): Intent = Intent(c, PocketWatch::class.java)
            .putExtra("prayer", prayer).putExtra(PrayerReminderReceiver.EXTRA_ADHAN_AT, adhanAt).putExtra(EXTRA_GOING, going)
    }
}
