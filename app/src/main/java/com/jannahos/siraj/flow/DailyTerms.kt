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
import com.jannahos.NotificationAccess
import com.jannahos.R
import com.jannahos.siraj.layer.ShieldReleaseReceiver
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Morning terms and evening account, after al-Ghazali's musharata and muhasaba
 * (Ihya, Book 38). After Fajr: the one thing you will start today. After Isha: your
 * morning line comes back and you keep one line of account. No scores, no totals;
 * entries stay on the phone and erase themselves after [KEEP_DAYS] days.
 */
object DailyTerms {
    const val KEEP_DAYS = 7
    private const val PREFS = "siraj_terms"
    const val KEY_REPLY = "terms_reply"
    const val ACTION_PROMPT = "com.jannahos.siraj.TERMS_PROMPT"
    const val ACTION_REPLY = "com.jannahos.siraj.TERMS_REPLY"
    const val MORNING_ID = 41_010
    const val EVENING_ID = 41_011

    enum class Kind { MORNING, EVENING }

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    fun enabled(c: Context) = prefs(c).getBoolean("enabled", true)
    fun setEnabled(c: Context, v: Boolean) = prefs(c).edit().putBoolean("enabled", v).apply()

    fun dayKey(t: Long): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(t))

    /** Pure: keys older than the retention window, to erase. */
    fun expiredKeys(keys: Collection<String>, today: String, keepDays: Int = KEEP_DAYS): List<String> {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val todayMs = fmt.parse(today)?.time ?: return emptyList()
        return keys.filter { k ->
            val day = k.substringAfter(':', "")
            val ms = runCatching { fmt.parse(day)?.time }.getOrNull() ?: return@filter false
            (todayMs - ms) / 86_400_000L >= keepDays
        }
    }

    fun morning(c: Context, day: String): String? = prefs(c).getString("morning:$day", null)

    fun save(c: Context, kind: Kind, text: String, now: Long = System.currentTimeMillis()) {
        val day = dayKey(now)
        val p = prefs(c)
        val key = (if (kind == Kind.MORNING) "morning:" else "evening:") + day
        val e = p.edit().putString(key, text.trim().take(280))
        expiredKeys(p.all.keys.filter { it.startsWith("morning:") || it.startsWith("evening:") }, day).forEach { e.remove(it) }
        e.apply()
    }

    /** Called when Fajr's or Isha's iqamah fires: the prompt arrives once the prayer is over. */
    fun scheduleAfter(c: Context, prayerLabel: String, at: Long) {
        if (!enabled(c)) return
        val kind = when (prayerLabel.lowercase()) {
            "fajr" -> Kind.MORNING
            "isha" -> Kind.EVENING
            else -> return
        }
        val am = c.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(
            c, if (kind == Kind.MORNING) MORNING_ID else EVENING_ID,
            Intent(c, TermsReceiver::class.java).setAction(ACTION_PROMPT).putExtra("kind", kind.name),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    fun post(c: Context, kind: Kind, confirmation: String? = null) {
        if (!NotificationAccess.canPost(c)) return
        ShieldReleaseReceiver.ensureChannel(c)
        val today = dayKey(System.currentTimeMillis())
        val (title, text, hint) = when (kind) {
            Kind.MORNING -> Triple(
                "Your terms for today",
                confirmation ?: "The Prophet ﷺ prayed for blessing in his ummah's early mornings (Tirmidhi 1212). What is the one thing you will start today?",
                "One thing I'll start today"
            )
            Kind.EVENING -> Triple(
                "Tonight's account",
                confirmation ?: (morning(c, today)?.let { "This morning: $it\n" } ?: "") +
                    "One line: what's next, a gratitude, or where you fell short.",
                "One line for tonight"
            )
        }
        val id = if (kind == Kind.MORNING) MORNING_ID else EVENING_ID
        val b = NotificationCompat.Builder(c, ShieldReleaseReceiver.CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_prayer)
            .setColor(Color.parseColor("#C2410C"))
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setTimeoutAfter(if (confirmation != null) 60_000L else 3 * 60 * 60_000L)
        if (confirmation == null) {
            val input = RemoteInput.Builder(KEY_REPLY).setLabel(hint).build()
            val reply = PendingIntent.getBroadcast(
                c, id + 100,
                Intent(c, TermsReceiver::class.java).setAction(ACTION_REPLY).putExtra("kind", kind.name),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            b.addAction(NotificationCompat.Action.Builder(R.drawable.ic_stat_prayer, "Write", reply).addRemoteInput(input).build())
        }
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching { nm.notify(id, b.build()) }
    }
}

class TermsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val kind = runCatching { DailyTerms.Kind.valueOf(intent.getStringExtra("kind").orEmpty()) }.getOrNull() ?: return
        when (intent.action) {
            DailyTerms.ACTION_PROMPT -> DailyTerms.post(context, kind)
            DailyTerms.ACTION_REPLY -> {
                val text = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(DailyTerms.KEY_REPLY)?.toString().orEmpty()
                if (text.isBlank()) return
                DailyTerms.save(context, kind, text)
                DailyTerms.post(
                    context, kind,
                    confirmation = if (kind == DailyTerms.Kind.MORNING) "Today: $text"
                    else "Kept. It stays on this phone for ${DailyTerms.KEEP_DAYS} days, then erases itself."
                )
            }
        }
    }
}
