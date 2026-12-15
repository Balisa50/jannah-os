package com.jannahos

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import kotlin.random.Random

/**
 * A private, unpredictable gift after some prayers: one verse, seen only by the person. It comes
 * less often as the habit settles, so the prayer itself becomes the reason. No points, no
 * sharing. Also notices, kindly, a prayer calmer than the person's own usual; it never says the
 * opposite.
 */
object Reward {
    private const val PREFS = "siraj_reward"
    private const val SHOWN_MS = 12 * 60 * 60_000L
    private const val CARD_ID = 7341
    private const val CHANNEL = "siraj_masjid"

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Pure: how often a verse comes, fading with the strictness ladder. */
    fun chance(level: PrayerLog.Level): Double = when (level) {
        PrayerLog.Level.STRONG -> 0.5
        PrayerLog.Level.STEADY -> 0.3
        PrayerLog.Level.SETTLED -> 0.15
    }

    /** Pure: a verse other than the [last] one. */
    fun pick(size: Int, last: Int, rnd: Random): Int {
        if (size <= 1) return 0
        val i = rnd.nextInt(size - 1)
        return if (last in 0 until size && i >= last) i + 1 else i
    }

    /** Called once a prayer is prayed. At most one roll per prayer. */
    fun give(c: Context, adhanAt: Long, rnd: Random = Random.Default) {
        val p = prefs(c)
        if (adhanAt <= 0 || p.getLong("rolled", 0L) == adhanAt) return
        val e = p.edit().putLong("rolled", adhanAt)
        if (rnd.nextDouble() < chance(PrayerLog.level(c))) {
            e.putInt("verse", pick(Verses.ALL.size, p.getInt("verse", -1), rnd)).putLong("at", System.currentTimeMillis())
        }
        e.apply()
    }

    /** The verse waiting on Today, if there is one. */
    fun current(c: Context): Verses.Verse? {
        val p = prefs(c)
        if (System.currentTimeMillis() - p.getLong("at", 0L) > SHOWN_MS) return null
        return Verses.ALL.getOrNull(p.getInt("verse", -1))
    }

    fun dismiss(c: Context) = prefs(c).edit().remove("at").apply()

    /** Pure: clearly longer than this person's own middle value, once there are five to compare. */
    fun isCalmer(past: List<Long>, ms: Long): Boolean =
        past.size >= 5 && ms >= past.sorted()[past.size / 2] * 1.15

    /** Remembers the last ten lengths for this prayer, on this phone, and says if this one was calmer. */
    fun calmer(c: Context, prayer: String, ms: Long): Boolean {
        if (ms <= 0) return false
        val key = "len:" + prayer.lowercase()
        val past = prefs(c).getString(key, "").orEmpty().split(',').mapNotNull { it.toLongOrNull() }
        prefs(c).edit().putString(key, (past + ms).takeLast(10).joinToString(",")).apply()
        return isCalmer(past, ms)
    }

    /** A silent card that the prayer was noticed. The verse itself waits inside, on Today. */
    fun card(c: Context, title: String, text: String?) {
        if (!NotificationAccess.canPost(c)) return
        val nm = c.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(CHANNEL, tr("Masjid"), NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(c, CARD_ID, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        runCatching {
            nm.notify(CARD_ID, NotificationCompat.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_stat_prayer)
                .setContentTitle(title).setContentText(text).setContentIntent(open)
                .setAutoCancel(true).setSilent(true).setTimeoutAfter(30 * 60_000L).build())
        }
    }
}
