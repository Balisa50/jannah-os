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
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/**
 * Every prayer alert runs here, as a foreground service: without one, Android may shut the app down
 * moments after the alarm and the vibration dies with it. Three parts, each optional:
 * - vibration, repeated until its time is up;
 * - ring: the phone's ringtone, for the prayers the person switched it on for;
 * - chime: a soft xylophone phrase through the last minutes before iqamah.
 */
object PrayerSound {
    const val CHIME_MINUTES = 5
    const val CHIME_EVERY_MS = 8_000L
    const val SAMPLE_RATE = 44_100

    /** Vibrates, and rings for as long if [ring]. [forMs] replaces the chosen length (the Fajr walk). */
    fun alert(c: Context, strength: PrayerVibration.Strength, ring: Boolean = false, loud: Boolean = false, forMs: Long = 0L) {
        val style = PrayerVibration.style(c)
        val ms = if (forMs > 0) forMs else PrayerVibration.lengthMs(c, strength)
        if (style == PrayerVibration.Style.OFF && !ring) return
        // Straight away, and still there if the phone refuses the service.
        PrayerVibration.play(c, minOf(ms, 60_000L), style)
        val now = System.currentTimeMillis()
        start(c, Intent(c, PrayerSoundService::class.java).putExtra("vibrate", if (style == PrayerVibration.Style.OFF) 0L else now + ms)
            .putExtra("ring", if (ring) now + ms else 0L).putExtra("loud", loud).putExtra("walk", forMs > 0))
    }

    fun chime(c: Context, until: Long) = start(c, Intent(c, PrayerSoundService::class.java).putExtra("chime", until))

    private fun start(c: Context, i: Intent) {
        runCatching { if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i) }
    }

    /** The person has the phone in hand: the buzzing has done its job. The chime and a Fajr walk go on. */
    fun calm(c: Context) {
        val s = PrayerSoundService.running
        if (s == null) PrayerVibration.stop(c) else s.calm()
    }

    /** Ends everything. */
    fun stop(c: Context) {
        runCatching { c.stopService(Intent(c, PrayerSoundService::class.java)) }
    }

    // Settings
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("siraj_sound", Context.MODE_PRIVATE)

    /** Vibration only by default; Fajr's wake-up ring is the exception (stored with the Fajr settings). */
    fun rings(c: Context, prayer: String): Boolean =
        if (prayer.equals("Fajr", true)) SalahFlow.fajrSound(c) else prefs(c).getBoolean("ring_" + prayer.lowercase(), false)
    fun setRings(c: Context, prayer: String, v: Boolean) =
        if (prayer.equals("Fajr", true)) SalahFlow.setFajrSound(c, v) else prefs(c).edit().putBoolean("ring_" + prayer.lowercase(), v).apply()

    fun chimeOn(c: Context) = prefs(c).getBoolean("chime", true)
    fun setChimeOn(c: Context, v: Boolean) = prefs(c).edit().putBoolean("chime", v).apply()

    fun ringtone(c: Context): Uri =
        prefs(c).getString("ringtone", null)?.let(Uri::parse)
            ?: RingtoneManager.getActualDefaultRingtoneUri(c, RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
    fun setRingtone(c: Context, uri: Uri) = prefs(c).edit().putString("ringtone", uri.toString()).apply()
    fun ringtoneName(c: Context): String = runCatching { RingtoneManager.getRingtone(c, ringtone(c))?.getTitle(c) }.getOrNull().orEmpty()

    /** Pure: when the chime begins, or null if there's no room for it after the adhan alert. */
    fun chimeAt(adhanAt: Long, iqamahAt: Long): Long? =
        maxOf(iqamahAt - CHIME_MINUTES * 60_000L, adhanAt + 65_000L).takeIf { it < iqamahAt - 10_000L }

    /** The phrase, as start time in seconds to note in Hz: up the G major pentatonic and settling. */
    private val PHRASE = listOf(
        0.00 to 783.99, 0.17 to 987.77, 0.34 to 1174.66, 0.51 to 1567.98, // G5 B5 D6 G6
        0.85 to 1318.51, 1.02 to 1174.66, 1.36 to 1567.98                 // E6 D6 G6
    )

    /** Pure: the phrase as 16-bit samples. Struck wooden bars: a warm tone, a brief bright tap, a light echo. */
    fun phrase(): ShortArray {
        val rate = SAMPLE_RATE
        val out = DoubleArray((rate * 3.2).toInt())
        for ((start, hz) in PHRASE) {
            val from = (start * rate).toInt()
            for (i in 0 until minOf((rate * 1.4).toInt(), out.size - from)) {
                val t = i.toDouble() / rate
                val attack = minOf(1.0, i / 90.0)
                out[from + i] += attack * (sin(2 * PI * hz * t) * exp(-4.2 * t) +
                    0.28 * sin(2 * PI * hz * 3.0 * t) * exp(-13.0 * t) +
                    0.10 * sin(2 * PI * hz * 6.1 * t) * exp(-38.0 * t))
            }
        }
        val echo = (rate * 0.13).toInt()
        for (i in echo until out.size) out[i] += 0.22 * out[i - echo]
        // Fade the very end so it never clicks.
        val fade = rate / 10
        for (i in 0 until fade) out[out.size - 1 - i] *= i.toDouble() / fade
        val peak = out.maxOf { abs(it) }
        return ShortArray(out.size) { (out[it] / peak * 0.9 * Short.MAX_VALUE).toInt().toShort() }
    }
}

class PrayerSoundService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var ringtone: Ringtone? = null
    private var savedVolume: Int? = null
    private var track: AudioTrack? = null
    private var wake: PowerManager.WakeLock? = null

    private var vibrateUntil = 0L
    private var ringUntil = 0L
    private var chimeUntil = 0L
    private var walk = false

    /** Times the vibration has been sent to the motor, for tests. */
    internal var pulses = 0
        private set

    private val vibrate = object : Runnable {
        override fun run() {
            val left = vibrateUntil - System.currentTimeMillis()
            if (left <= 0) return
            // Sent again every few seconds, so anything that cuts it off can't end the alert.
            val ms = PrayerVibration.play(this@PrayerSoundService, minOf(left, 5_000L))
            pulses++
            if (ms > 0) handler.postDelayed(this, ms)
        }
    }
    private val chime = object : Runnable {
        override fun run() {
            if (System.currentTimeMillis() >= chimeUntil) return
            runCatching { track?.run { stop(); reloadStaticData(); play() } }
            handler.postDelayed(this, PrayerSound.CHIME_EVERY_MS)
        }
    }
    private val endRing = Runnable { stopRing() }
    private val end = Runnable { stopSelf() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        foreground()
        running = this
        val now = System.currentTimeMillis()
        val v = intent?.getLongExtra("vibrate", 0L) ?: 0L
        val r = intent?.getLongExtra("ring", 0L) ?: 0L
        val ch = intent?.getLongExtra("chime", 0L) ?: 0L
        if (v > now) {
            vibrateUntil = v
            handler.removeCallbacks(vibrate)
            handler.post(vibrate)
        }
        if (v > now || r > now) walk = intent?.getBooleanExtra("walk", false) == true
        if (r > now) {
            ringUntil = r
            ring(intent?.getBooleanExtra("loud", false) == true)
            handler.removeCallbacks(endRing)
            handler.postDelayed(endRing, r - now)
        }
        if (ch > now) { chimeUntil = ch; startChime() }
        settle()
        return START_NOT_STICKY
    }

    /** Stays only as long as the longest part still running. */
    private fun settle() {
        handler.removeCallbacks(end)
        val left = maxOf(vibrateUntil, ringUntil, chimeUntil) - System.currentTimeMillis()
        if (left <= 0) { stopSelf(); return }
        if (wake == null) wake = getSystemService(PowerManager::class.java)
            ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "siraj:alert")?.apply { setReferenceCounted(false) }
        runCatching { wake?.acquire(left + 5_000L) }
        handler.postDelayed(end, left)
    }

    fun calm() {
        if (walk && maxOf(vibrateUntil, ringUntil) > System.currentTimeMillis()) return
        vibrateUntil = 0L
        handler.removeCallbacks(vibrate)
        PrayerVibration.stop(this)
        stopRing()
        settle()
    }

    private fun alarm() = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()

    /** Makes sure it can be heard; the person's own alarm volume comes back afterwards. */
    private fun raiseVolume(share: Double) = runCatching {
        val am = getSystemService(AudioManager::class.java)
        val now = am.getStreamVolume(AudioManager.STREAM_ALARM)
        val target = maxOf(now, (am.getStreamMaxVolume(AudioManager.STREAM_ALARM) * share).toInt())
        if (target != now) {
            if (savedVolume == null) savedVolume = now
            am.setStreamVolume(AudioManager.STREAM_ALARM, target, 0)
        }
    }

    private fun ring(loud: Boolean) {
        runCatching { ringtone?.stop() }
        raiseVolume(if (loud) 1.0 else 0.75)
        ringtone = RingtoneManager.getRingtone(this, PrayerSound.ringtone(this))?.apply {
            audioAttributes = alarm()
            if (Build.VERSION.SDK_INT >= 28) isLooping = true
            runCatching { play() }
        }
    }

    private fun stopRing() {
        ringUntil = 0L
        handler.removeCallbacks(endRing)
        runCatching { ringtone?.stop() }
        ringtone = null
    }

    private fun startChime() {
        raiseVolume(0.75)
        if (track == null) track = runCatching {
            val pcm = PrayerSound.phrase()
            AudioTrack.Builder().setAudioAttributes(alarm())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(PrayerSound.SAMPLE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(pcm.size * 2)
                .build().apply { write(pcm, 0, pcm.size) }
        }.getOrNull()
        handler.removeCallbacks(chime)
        handler.post(chime)
    }

    private fun foreground() {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, tr("Prayer time"), NotificationManager.IMPORTANCE_LOW))
        }
        val n: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_prayer)
            .setContentTitle(tr("Prayer time"))
            .setOngoing(true).setSilent(true).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(ID, n)
    }

    override fun onDestroy() {
        running = null
        handler.removeCallbacksAndMessages(null)
        stopRing()
        runCatching { track?.stop(); track?.release() }
        track = null
        savedVolume?.let { v -> runCatching { getSystemService(AudioManager::class.java).setStreamVolume(AudioManager.STREAM_ALARM, v, 0) } }
        PrayerVibration.stop(this)
        runCatching { wake?.release() }
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "siraj_prayer_sound"
        private const val ID = 7304
        internal var running: PrayerSoundService? = null
            private set
    }
}
