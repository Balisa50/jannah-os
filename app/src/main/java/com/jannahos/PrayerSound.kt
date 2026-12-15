package com.jannahos

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * All prayer sounds, played as alarms so they get through silent mode and Do Not Disturb:
 * - ring: the phone's own ringtone, for adhan (45 s, loud) and the early reminders (~10 s);
 * - ding: a soft synthesised chime every 15 s through the last minutes before iqamah.
 * Everything stops on "I prayed" / "I'm going to pray", when the time is up, or on stop().
 */
object PrayerSound {
    const val ADHAN_RING_MS = 45_000L
    const val REMINDER_RING_MS = 10_000L
    const val DING_EVERY_MS = 15_000L

    fun ring(c: Context, durationMs: Long, loud: Boolean) =
        start(c, Intent(c, PrayerSoundService::class.java).putExtra("mode", "ring")
            .putExtra("until", System.currentTimeMillis() + durationMs).putExtra("loud", loud))

    fun ding(c: Context, until: Long, tone: Int) =
        start(c, Intent(c, PrayerSoundService::class.java).putExtra("mode", "ding").putExtra("until", until).putExtra("tone", tone))

    fun stop(c: Context) {
        runCatching { c.stopService(Intent(c, PrayerSoundService::class.java)) }
    }

    private fun start(c: Context, i: Intent) {
        runCatching { if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i) }
    }

    /** The soft chimes on offer (Hz of the main partial). */
    val DING_TONES = listOf(tr("Bright chime") to 1318.5, tr("Soft bell") to 880.0, tr("Low wood") to 587.3)

    /** Pure: one xylophone-like note, a decaying sine with a quiet upper partial, as 16-bit PCM. */
    fun chime(frequency: Double, sampleRate: Int = 22_050, seconds: Double = 0.9, gain: Double = 0.35): ShortArray {
        val n = (sampleRate * seconds).toInt()
        return ShortArray(n) { i ->
            val t = i.toDouble() / sampleRate
            val env = exp(-5.0 * t) * (if (i < 220) i / 220.0 else 1.0)
            val v = (sin(2 * PI * frequency * t) + 0.3 * sin(2 * PI * frequency * 3.98 * t) * exp(-9.0 * t)) * env * gain
            (v.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
    }
}

class PrayerSoundService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var ringtone: Ringtone? = null
    private var savedVolume: Int? = null
    private var track: AudioTrack? = null

    override fun onBind(intent: Intent?): IBinder? = null

    private fun alarmAttributes() = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        foreground()
        val until = intent?.getLongExtra("until", 0L) ?: 0L
        val left = until - System.currentTimeMillis()
        if (left <= 0) { stopSelf(); return START_NOT_STICKY }
        stopSounds()
        when (intent?.getStringExtra("mode")) {
            "ring" -> ring(intent.getBooleanExtra("loud", false))
            "ding" -> ding(PrayerSound.DING_TONES.getOrElse(intent.getIntExtra("tone", 0)) { PrayerSound.DING_TONES[0] }.second, until)
        }
        handler.postDelayed({ stopSelf() }, left)
        return START_NOT_STICKY
    }

    private fun ring(loud: Boolean) {
        runCatching {
            val am = getSystemService(AudioManager::class.java)
            val max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            val now = am.getStreamVolume(AudioManager.STREAM_ALARM)
            val target = if (loud) max else maxOf(now, (max * 0.7).toInt())
            if (target != now) { savedVolume = now; am.setStreamVolume(AudioManager.STREAM_ALARM, target, 0) }
        }
        // The phone's own ringtone, so it feels like a call; the alarm tone if none is set.
        val uri = RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        ringtone = RingtoneManager.getRingtone(this, uri)?.apply {
            audioAttributes = alarmAttributes()
            if (Build.VERSION.SDK_INT >= 28) isLooping = true
            runCatching { play() }
        }
    }

    private fun ding(frequency: Double, until: Long) {
        val pcm = PrayerSound.chime(frequency)
        val t = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(alarmAttributes())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(22_050).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.size * 2)
                .build().apply { write(pcm, 0, pcm.size) }
        }.getOrNull() ?: return
        track = t
        val tick = object : Runnable {
            override fun run() {
                if (System.currentTimeMillis() >= until) return
                runCatching { t.stop(); t.reloadStaticData(); t.play() }
                handler.postDelayed(this, PrayerSound.DING_EVERY_MS)
            }
        }
        handler.post(tick)
    }

    private fun stopSounds() {
        handler.removeCallbacksAndMessages(null)
        runCatching { ringtone?.stop() }
        ringtone = null
        runCatching { track?.stop(); track?.release() }
        track = null
        savedVolume?.let { v -> runCatching { getSystemService(AudioManager::class.java).setStreamVolume(AudioManager.STREAM_ALARM, v, 0) } }
        savedVolume = null
    }

    private fun foreground() {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Prayer sound", NotificationManager.IMPORTANCE_LOW))
        }
        val n: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_prayer)
            .setContentTitle(tr("Prayer time"))
            .setOngoing(true)
            .setSilent(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(ID, n)
    }

    override fun onDestroy() {
        stopSounds()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "siraj_prayer_sound"
        private const val ID = 7304
    }
}
