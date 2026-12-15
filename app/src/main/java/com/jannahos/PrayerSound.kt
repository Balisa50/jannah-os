package com.jannahos

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat

/**
 * The wake-up alarm: Fajr and Tahajjud only, when people are asleep. Every other prayer is
 * vibration only. Rings at full alarm volume and keeps vibrating until stopped or timed out,
 * then puts the alarm volume back.
 */
object PrayerSound {
    const val WAKE_MS = 45_000L

    fun wake(c: Context, durationMs: Long) {
        val i = Intent(c, PrayerSoundService::class.java).putExtra("until", System.currentTimeMillis() + durationMs)
        runCatching { if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i) }
    }

    fun stop(c: Context) {
        runCatching { c.stopService(Intent(c, PrayerSoundService::class.java)) }
    }
}

class PrayerSoundService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var ringtone: Ringtone? = null
    private var savedVolume: Int? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        foreground()
        val left = (intent?.getLongExtra("until", 0L) ?: 0L) - System.currentTimeMillis()
        if (left <= 0) { stopSelf(); return START_NOT_STICKY }
        stopSounds()
        ring()
        handler.post(object : Runnable {
            override fun run() {
                PrayerVibration.play(this@PrayerSoundService, PrayerVibration.Strength.ALERT)
                handler.postDelayed(this, 47_000L)
            }
        })
        handler.postDelayed({ stopSelf() }, left)
        return START_NOT_STICKY
    }

    private fun ring() {
        runCatching {
            val am = getSystemService(AudioManager::class.java)
            val max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            val now = am.getStreamVolume(AudioManager.STREAM_ALARM)
            if (max != now) { savedVolume = now; am.setStreamVolume(AudioManager.STREAM_ALARM, max, 0) }
        }
        val uri = RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        ringtone = RingtoneManager.getRingtone(this, uri)?.apply {
            audioAttributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
            if (Build.VERSION.SDK_INT >= 28) isLooping = true
            runCatching { play() }
        }
    }

    private fun stopSounds() {
        handler.removeCallbacksAndMessages(null)
        runCatching { ringtone?.stop() }
        ringtone = null
        savedVolume?.let { v -> runCatching { getSystemService(AudioManager::class.java).setStreamVolume(AudioManager.STREAM_ALARM, v, 0) } }
        savedVolume = null
    }

    private fun foreground() {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, tr("Wake-up alarm"), NotificationManager.IMPORTANCE_LOW))
        }
        val n: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_prayer)
            .setContentTitle(tr("Wake-up alarm"))
            .setOngoing(true).setSilent(true).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(ID, n)
    }

    override fun onDestroy() {
        stopSounds()
        PrayerVibration.stop(this)
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "siraj_prayer_sound"
        private const val ID = 7304
    }
}
