package com.jannahos

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * The prayer window: from adhan (or just before iqamah) until release (at iqamah or some
 * minutes after). While it is open the phone is silenced (Do Not Disturb, if allowed) and
 * chosen apps are blocked (if the blocker is on). It closes by itself, or early on "I prayed".
 * Emergency unlocks are limited per day and their count is shown.
 */
object PrayerWindow {
    private const val PREFS = "siraj_prayer_window"
    val RELEASE_CHOICES = listOf(0, 10, 15, 20, 30)
    val EMERGENCY_CHOICES = listOf(2, 3)

    enum class Start {
        ADHAN, BEFORE_IQAMAH;

        val label: String get() = when (this) { ADHAN -> tr("At adhan"); BEFORE_IQAMAH -> tr("5 min before iqamah") }
    }

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // Settings
    fun blockOn(c: Context) = prefs(c).getBoolean("block", false)
    fun setBlockOn(c: Context, v: Boolean) = prefs(c).edit().putBoolean("block", v).apply()
    fun silenceOn(c: Context) = prefs(c).getBoolean("silence", true)
    fun setSilenceOn(c: Context, v: Boolean) = prefs(c).edit().putBoolean("silence", v).apply()
    fun start(c: Context) = runCatching { Start.valueOf(prefs(c).getString("start", null)!!) }.getOrDefault(Start.ADHAN)
    fun setStart(c: Context, s: Start) = prefs(c).edit().putString("start", s.name).apply()
    /** Minutes after iqamah the window stays open (0 = release at iqamah). */
    fun releaseAfter(c: Context) = prefs(c).getInt("release_after", 10)
    fun setReleaseAfter(c: Context, m: Int) = prefs(c).edit().putInt("release_after", m).apply()
    fun emergencyLimit(c: Context) = prefs(c).getInt("emergency_limit", 3)
    fun setEmergencyLimit(c: Context, n: Int) = prefs(c).edit().putInt("emergency_limit", n.coerceIn(2, 3)).apply()
    /** Apps the user chose to leave open during prayer (everything else is blocked). */
    fun allowed(c: Context): Set<String> = prefs(c).getStringSet("allowed", emptySet()).orEmpty()
    fun setAllowed(c: Context, pkgs: Set<String>) = prefs(c).edit().putStringSet("allowed", pkgs).apply()

    /** Pure: when the window closes. */
    fun releaseAt(iqamahAt: Long, releaseAfterMinutes: Int): Long = iqamahAt + releaseAfterMinutes * 60_000L

    /**
     * The start actually used: the person's setting, eased by the strictness ladder once
     * they've answered 30 prayers in a row (unless they chose to keep it strict).
     */
    fun effectiveStart(c: Context): Start =
        if (PrayerLog.level(c) != PrayerLog.Level.STRONG || Learner.easing(c)) Start.BEFORE_IQAMAH else start(c)

    /** Whether apps pause for this prayer: all prayers, or only the hardest one once settled. */
    fun blocksFor(c: Context, prayer: String): Boolean =
        blockOn(c) && ((PrayerLog.level(c) != PrayerLog.Level.SETTLED && !Learner.easing(c)) || PrayerLog.weakPrayer(c) == prayer.lowercase())

    // State
    data class Open(val prayer: String, val adhanAt: Long, val until: Long, val blocks: Boolean = true)

    fun current(c: Context, now: Long = System.currentTimeMillis()): Open? {
        val p = prefs(c)
        val until = p.getLong("open_until", 0L)
        if (until <= now) return null
        return Open(p.getString("open_prayer", "").orEmpty(), p.getLong("open_adhan", 0L), until, p.getBoolean("open_blocks", true))
    }

    /** Opens the window (called by the adhan or the "before iqamah" alarm). */
    fun open(c: Context, prayer: String, adhanAt: Long, iqamahAt: Long) {
        val until = releaseAt(iqamahAt, releaseAfter(c))
        // "I'm going to pray" doesn't skip this: the phone stays quiet while they pray. "I prayed" does.
        if (until <= System.currentTimeMillis() || hasPrayed(c, adhanAt)) return
        prefs(c).edit().putString("open_prayer", prayer).putLong("open_adhan", adhanAt).putLong("open_until", until)
            .putBoolean("open_blocks", blocksFor(c, prayer)).apply()
        if (silenceOn(c)) Silence.on(c)
        WindowWatch.start(c)
        scheduleClose(c, until)
        // Catch the app that is already open, not only the next one.
        AppBlocker.refresh()
    }

    /** After a restart: re-arm a running window's end, or undo a silence left behind. */
    fun heal(c: Context) {
        val open = current(c)
        if (open != null) scheduleClose(c, open.until) else Silence.restore(c)
    }

    /** Closes the window: on time, or early when the person says they prayed. */
    fun close(c: Context) {
        prefs(c).edit().putLong("open_until", 0L).apply()
        Silence.restore(c)
        WindowWatch.stop(c)
        AppBlocker.refresh()
    }

    fun hasPrayed(c: Context, adhanAt: Long): Boolean = adhanAt > 0 && prefs(c).getLong("prayed_adhan", -1L) == adhanAt

    /** "I prayed", for the open window. */
    fun prayed(c: Context) {
        current(c)?.let { prayed(c, it.prayer, it.adhanAt) }
    }

    /**
     * This prayer is done, whether or not its window is open yet: a window still to come won't
     * open, its iqamah stays quiet, and nothing keeps watching for it. Another prayer's window is left alone.
     */
    fun prayed(c: Context, prayer: String, adhanAt: Long) {
        if (adhanAt <= 0) return
        SalahFlow.respond(c, adhanAt)
        prefs(c).edit().putLong("prayed_adhan", adhanAt).apply()
        PrayerNotifications.clear(c, prayer)
        Reward.give(c, adhanAt)
        if (current(c).let { it == null || it.adhanAt == adhanAt }) {
            close(c)
            PrayerSound.stop(c)
            PrayerVibration.stop(c)
        }
        c.stopService(Intent(c, MasjidWatch::class.java))
        c.stopService(Intent(c, PocketWatch::class.java))
    }

    // Emergency: a few a day, count shown.
    private fun today() = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date())
    fun emergenciesLeft(c: Context): Int {
        val p = prefs(c)
        val used = if (p.getString("em_day", "") == today()) p.getInt("em_used", 0) else 0
        return (emergencyLimit(c) - used).coerceAtLeast(0)
    }

    /** Uses one emergency unlock for the rest of this window. Returns how many are left, or -1 if none were. */
    fun useEmergency(c: Context): Int {
        val left = emergenciesLeft(c)
        if (left <= 0) return -1
        val p = prefs(c)
        val used = if (p.getString("em_day", "") == today()) p.getInt("em_used", 0) else 0
        p.edit().putString("em_day", today()).putInt("em_used", used + 1).apply()
        Learner.noteEmergency(c, used + 1, today())
        close(c)
        return left - 1
    }

    private fun scheduleClose(c: Context, at: Long) {
        val am = c.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(
            c, 7310, Intent(c, PrayerReminderReceiver::class.java).putExtra("type", "window_close"),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        runCatching {
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    /** Do Not Disturb for the window, restoring whatever the person had before. */
    object Silence {
        fun allowed(c: Context) = c.getSystemService(NotificationManager::class.java)?.isNotificationPolicyAccessGranted == true

        fun on(c: Context) {
            val nm = c.getSystemService(NotificationManager::class.java) ?: return
            if (!nm.isNotificationPolicyAccessGranted) return
            val p = prefs(c)
            if (!p.contains("dnd_before")) p.edit().putInt("dnd_before", nm.currentInterruptionFilter).apply()
            allowAlarms(nm, p)
            // Priority only: calls from starred contacts and alarms (SIRAJ's alerts) still come through.
            runCatching { nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY) }
        }

        /** If the person's Do Not Disturb also mutes alarms, SIRAJ's own alerts would go quiet with it. */
        private fun allowAlarms(nm: NotificationManager, p: android.content.SharedPreferences) {
            if (Build.VERSION.SDK_INT < 28) return
            runCatching {
                val alarms = NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS
                val before = nm.notificationPolicy.priorityCategories
                if (before and alarms != 0) return
                if (!p.contains("dnd_categories")) p.edit().putInt("dnd_categories", before).apply()
                nm.notificationPolicy = withCategories(nm.notificationPolicy, before or alarms)
            }
        }

        private fun withCategories(o: NotificationManager.Policy, categories: Int): NotificationManager.Policy =
            if (Build.VERSION.SDK_INT >= 30) NotificationManager.Policy(categories, o.priorityCallSenders, o.priorityMessageSenders, o.suppressedVisualEffects, o.priorityConversationSenders)
            else NotificationManager.Policy(categories, o.priorityCallSenders, o.priorityMessageSenders, o.suppressedVisualEffects)

        fun restore(c: Context) {
            val nm = c.getSystemService(NotificationManager::class.java) ?: return
            val p = prefs(c)
            if (!p.contains("dnd_before")) return
            val before = p.getInt("dnd_before", NotificationManager.INTERRUPTION_FILTER_ALL)
            // Android 15+ keeps our silence as a rule of our own: "all" removes it and leaves the person's mode alone.
            val target = if (Build.VERSION.SDK_INT >= 35) NotificationManager.INTERRUPTION_FILTER_ALL else before
            if (nm.isNotificationPolicyAccessGranted) runCatching { nm.setInterruptionFilter(target) }
            if (p.contains("dnd_categories") && nm.isNotificationPolicyAccessGranted) runCatching {
                nm.notificationPolicy = withCategories(nm.notificationPolicy, p.getInt("dnd_categories", 0))
            }
            p.edit().remove("dnd_before").remove("dnd_categories").apply()
        }
    }
}
