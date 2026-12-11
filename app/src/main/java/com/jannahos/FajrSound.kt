package com.jannahos

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat

/**
 * Optional: Fajr rings with the phone's own alarm sound (vibration alone often doesn't wake
 * people), at full alarm volume. Every other alert stays silent. Stops on "I'm going to pray",
 * dismiss, or after five minutes; your alarm volume is put back. On by default; switch in Settings.
 */
object FajrSound {
    const val MAX_MS = 5 * 60_000L

    fun startIfEnabled(c: Context) {
        if (!SalahFlow.fajrSound(c)) return
        runCatching {
            val i = Intent(c, FajrSoundService::class.java)
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i)
        }
    }

    fun stop(c: Context) {
        runCatching { c.stopService(Intent(c, FajrSoundService::class.java)) }
    }
}

class FajrSoundService : Service() {
    private var ringtone: Ringtone? = null
    private var savedAlarmVolume: Int? = null
    private val handler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Fajr alarm sound", NotificationManager.IMPORTANCE_LOW))
        }
        val n: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_prayer)
            .setContentTitle("Fajr · time to wake up")
            .setOngoing(true)
            .setSilent(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(ID, n)

        if (ringtone == null) {
            // Loud enough to wake: alarm volume to the maximum while ringing, restored after.
            runCatching {
                val am = getSystemService(android.media.AudioManager::class.java)
                savedAlarmVolume = am.getStreamVolume(android.media.AudioManager.STREAM_ALARM)
                am.setStreamVolume(android.media.AudioManager.STREAM_ALARM, am.getStreamMaxVolume(android.media.AudioManager.STREAM_ALARM), 0)
            }
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ringtone = RingtoneManager.getRingtone(this, uri)?.apply {
                audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                if (Build.VERSION.SDK_INT >= 28) isLooping = true
                runCatching { play() }
            }
        }
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ stopSelf() }, FajrSound.MAX_MS)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        runCatching { ringtone?.stop() }
        ringtone = null
        savedAlarmVolume?.let { v ->
            runCatching { getSystemService(android.media.AudioManager::class.java).setStreamVolume(android.media.AudioManager.STREAM_ALARM, v, 0) }
        }
        savedAlarmVolume = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "siraj_fajr_sound"
        private const val ID = 7303
    }
}
