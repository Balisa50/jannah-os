package com.jannahos.siraj.flow

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Color
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import com.jannahos.MainActivity
import com.jannahos.NotificationAccess
import com.jannahos.R
import com.jannahos.siraj.layer.ShieldReleaseReceiver

/**
 * Park it: before salah, write where you stopped and what's next (inline reply on the
 * prayer card). After salah the line comes back first, before anyone else's messages.
 * "Tie it, then rely" (Tirmidhi 2517: hasan per al-Albani and Za'i; some early critics
 * called it gharib). Plans for unfinished work stop them intruding (Masicampo & Baumeister 2011).
 */
object ParkIt {
    const val KEY_TEXT = "park_text"
    const val ACTION_PARK = "com.jannahos.siraj.PARK"
    const val EXTRA_PRAYER = "prayer"
    const val EXTRA_RETURN_AT = "return_at"
    const val RETURN_ID = 41_003
    private const val PREFS = "siraj_park"
    private const val MAX_AGE_MS = 8 * 60 * 60_000L

    data class Parked(val text: String, val prayer: String, val returnAt: Long, val savedAt: Long)

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun enabled(c: Context) = prefs(c).getBoolean("enabled", true)
    fun setEnabled(c: Context, v: Boolean) = prefs(c).edit().putBoolean("enabled", v).apply()

    fun save(c: Context, text: String, prayer: String, returnAt: Long) {
        prefs(c).edit().putString("text", text.trim().take(280)).putString("prayer", prayer)
            .putLong("return_at", returnAt).putLong("saved_at", System.currentTimeMillis()).apply()
    }

    /** Pure rule: a parked line is handed back once, within [MAX_AGE_MS]. */
    fun isFresh(savedAt: Long, now: Long) = now - savedAt in 0..MAX_AGE_MS

    fun peek(c: Context, now: Long = System.currentTimeMillis()): Parked? {
        val p = prefs(c)
        val text = p.getString("text", null)?.takeIf { it.isNotBlank() } ?: return null
        val parked = Parked(text, p.getString("prayer", "").orEmpty(), p.getLong("return_at", 0L), p.getLong("saved_at", 0L))
        if (!isFresh(parked.savedAt, now)) { clear(c); return null }
        return parked
    }

    /** Returns the parked line and forgets it, so it is shown exactly once. */
    fun take(c: Context): Parked? = peek(c)?.also { clear(c) }

    fun clear(c: Context) = prefs(c).edit().clear().putBoolean("enabled", enabled(c)).apply()

    /** The inline-reply action placed on prayer cards before the adhan. */
    fun action(c: Context, prayer: String, stage: String, adhanAt: Long, iqamahAt: Long, returnAt: Long, requestCode: Int): NotificationCompat.Action {
        val input = RemoteInput.Builder(KEY_TEXT).setLabel("Where did you stop? What's next?").build()
        val pi = PendingIntent.getBroadcast(
            c, requestCode,
            Intent(c, ParkReceiver::class.java).setAction(ACTION_PARK)
                .putExtra(EXTRA_PRAYER, prayer).putExtra(EXTRA_RETURN_AT, returnAt)
                .putExtra("stage", stage).putExtra("adhan_at", adhanAt).putExtra("iqamah_at", iqamahAt),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
        return NotificationCompat.Action.Builder(R.drawable.ic_stat_prayer, "Park it", pi)
            .addRemoteInput(input).setAllowGeneratedReplies(false).build()
    }

    fun scheduleReturn(c: Context, at: Long) {
        val am = c.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(
            c, RETURN_ID, Intent(c, ParkReturnReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        // A minute after the Shield's release, so the summary can carry it first.
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at + 60_000L, pi)
    }
}

/** Receives the inline reply, stores it, and confirms on the same card. */
class ParkReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val text = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(ParkIt.KEY_TEXT)?.toString().orEmpty()
        val prayer = intent.getStringExtra(ParkIt.EXTRA_PRAYER).orEmpty()
        val returnAt = intent.getLongExtra(ParkIt.EXTRA_RETURN_AT, System.currentTimeMillis() + 30 * 60_000L)
        if (text.isBlank()) return
        ParkIt.save(context, text, prayer, returnAt)
        ParkIt.scheduleReturn(context, returnAt)
        // Re-post the same prayer card (countdown intact) so Android clears the reply spinner.
        val stage = runCatching {
            com.jannahos.PrayerNotifications.Stage.valueOf(intent.getStringExtra("stage").orEmpty())
        }.getOrDefault(com.jannahos.PrayerNotifications.Stage.SOON)
        com.jannahos.PrayerNotifications.post(
            context, prayer, stage,
            intent.getLongExtra("adhan_at", 0L), intent.getLongExtra("iqamah_at", 0L),
            contentIntent = null,
            note = "Parked: $text"
        )
    }
}

/** After salah: hands the parked line back if the Shield summary didn't already. */
class ParkReturnReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val parked = ParkIt.take(context) ?: return
        if (!NotificationAccess.canPost(context)) return
        ShieldReleaseReceiver.ensureChannel(context)
        val open = PendingIntent.getActivity(
            context, ParkIt.RETURN_ID,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(context, ShieldReleaseReceiver.CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_prayer)
            .setColor(Color.parseColor("#1F9E73"))
            .setContentTitle("Back to it")
            .setContentText(parked.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(parked.text))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setTimeoutAfter(2 * 60 * 60_000L)
            .setContentIntent(open)
            .build()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching { nm.notify(ParkIt.RETURN_ID, n) }
    }
}
