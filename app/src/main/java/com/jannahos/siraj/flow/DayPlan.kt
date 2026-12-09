package com.jannahos.siraj.flow

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.jannahos.R

/**
 * One line on each prayer card about what comes after it.
 *
 * Day by role: the time between prayers is given a purpose that fits your life, after
 * al-Ghazali's ordering of the day into awrad (Ihya, Book 10), where the student, the
 * earner and the one responsible for others each keep the day differently.
 *
 * Standing deed: one small deed you attach to a prayer. Every [CHECK_EVERY] showings
 * SIRAJ asks once whether it now happens without the reminder; if yes, the prompt is
 * retired. The aim is a habit that no longer needs the app, not a streak.
 */
object DayPlan {
    const val CHECK_EVERY = 14
    const val ACTION_HABIT = "com.jannahos.siraj.DEED_HABIT"
    const val ACTION_KEEP = "com.jannahos.siraj.DEED_KEEP"
    private const val PREFS = "siraj_dayplan"
    val PRAYERS = listOf("fajr", "dhuhr", "asr", "maghrib", "isha")

    enum class Role(val label: String, val after: Map<String, String>) {
        NONE("Off", emptyMap()),
        STUDENT("Student", mapOf(
            "fajr" to "Quran and remembrance, then your hardest study while the mind is fresh.",
            "dhuhr" to "Classes and study.",
            "asr" to "Revise what you learned today.",
            "maghrib" to "Family, and a little reading.",
            "isha" to "Sleep early; tomorrow starts at Fajr."
        )),
        EARNER("Working", mapOf(
            "fajr" to "Remembrance, then plan the day's work.",
            "dhuhr" to "Deep work. Earn honestly and keep remembering Allah.",
            "asr" to "Close loose ends; leave tomorrow's first task ready.",
            "maghrib" to "Family first.",
            "isha" to "Sleep early; tomorrow starts at Fajr."
        )),
        CARER("Caring for family", mapOf(
            "fajr" to "Quran and remembrance before the house wakes.",
            "dhuhr" to "Serve your family with the intention of worship.",
            "asr" to "A walk, a call to a relative, time for yourself.",
            "maghrib" to "Eat together; teach the children one thing.",
            "isha" to "Sleep early; tomorrow starts at Fajr."
        )),
        FREE("Time of my own", mapOf(
            "fajr" to "Quran and remembrance until the sun is up, then Duha.",
            "dhuhr" to "Learning, or helping someone who needs it.",
            "asr" to "Visit, call or help someone.",
            "maghrib" to "Family and quiet worship.",
            "isha" to "Sleep early; tomorrow starts at Fajr."
        ))
    }

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun role(c: Context) = runCatching { Role.valueOf(prefs(c).getString("role", "NONE")!!) }.getOrDefault(Role.NONE)
    fun setRole(c: Context, r: Role) = prefs(c).edit().putString("role", r.name).apply()

    fun deed(c: Context, prayer: String): String = prefs(c).getString("deed:$prayer", "").orEmpty()
    fun setDeed(c: Context, prayer: String, text: String) =
        prefs(c).edit().putString("deed:$prayer", text.trim().take(80)).putInt("shown:$prayer", 0)
            .putBoolean("habit:$prayer", false).apply()
    fun isHabit(c: Context, prayer: String) = prefs(c).getBoolean("habit:$prayer", false)

    /** Pure: is it time to ask whether the deed happens on its own? */
    fun dueForCheck(shownCount: Int) = shownCount > 0 && shownCount % CHECK_EVERY == 0

    /** Pure: which line goes on the card. A live deed wins; otherwise the role's line. */
    fun lineFor(role: Role, prayer: String, deed: String, habit: Boolean): String? = when {
        deed.isNotBlank() && !habit -> "After $prayer: $deed"
        else -> role.after[prayer.lowercase()]?.let { "After salah: $it" }
    }

    data class CardLine(val text: String, val askHabit: Boolean)

    /** Called once per adhan card. Counts showings of a deed so the check can come round. */
    fun cardLine(c: Context, prayerLabel: String): CardLine? {
        val key = prayerLabel.lowercase().let { if (it == "jumu'ah") "dhuhr" else it }
        if (key !in PRAYERS) return null
        val deed = deed(c, key)
        val habit = isHabit(c, key)
        val text = lineFor(role(c), prayerLabel, deed, habit) ?: return null
        if (deed.isBlank() || habit) return CardLine(text, false)
        val shown = prefs(c).getInt("shown:$key", 0) + 1
        prefs(c).edit().putInt("shown:$key", shown).apply()
        return CardLine(text, dueForCheck(shown))
    }

    fun habitActions(c: Context, prayerLabel: String, notificationId: Int): List<NotificationCompat.Action> {
        val key = prayerLabel.lowercase().let { if (it == "jumu'ah") "dhuhr" else it }
        fun pi(action: String, code: Int) = PendingIntent.getBroadcast(
            c, notificationId + code,
            Intent(c, DeedReceiver::class.java).setAction(action).putExtra("prayer", key).putExtra("id", notificationId),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return listOf(
            NotificationCompat.Action(R.drawable.ic_stat_prayer, "I do it anyway now", pi(ACTION_HABIT, 71)),
            NotificationCompat.Action(R.drawable.ic_stat_prayer, "Keep reminding me", pi(ACTION_KEEP, 72))
        )
    }

    internal fun markHabit(c: Context, prayer: String) = prefs(c).edit().putBoolean("habit:$prayer", true).apply()
}

class DeedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prayer = intent.getStringExtra("prayer") ?: return
        if (intent.action == DayPlan.ACTION_HABIT) DayPlan.markHabit(context, prayer)
        // The answer applies from the next card; this one keeps its countdown.
        android.widget.Toast.makeText(
            context,
            if (intent.action == DayPlan.ACTION_HABIT) "Alhamdulillah. SIRAJ will stop prompting it." else "SIRAJ will keep reminding you.",
            android.widget.Toast.LENGTH_SHORT
        ).show()
    }
}
