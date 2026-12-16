package com.jannahos

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class PrayerReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prayer = intent.getStringExtra("prayer") ?: "Fajr"
        val type = intent.getStringExtra("type") ?: "adhan"
        val notificationId = PrayerNotifications.notificationId(prayer)

        val adhanAt = intent.getLongExtra(EXTRA_ADHAN_AT, 0L)
        val iqamahAt = intent.getLongExtra(EXTRA_IQAMAH_AT, 0L)
        val endsAt = intent.getLongExtra(EXTRA_ENDS_AT, 0L)

        when (type) {
            // "I'm going to pray": stop the alerts. Silence and paused apps stay until "I prayed" or the end.
            "going" -> {
                SalahFlow.going(context, prayer, adhanAt)
                return
            }
            "window_close" -> { PrayerWindow.close(context); return }
        }

        // Keep the next day's alarms armed as today's alarms are delivered.
        runCatching { PrayerReminderScheduler.scheduleNextDay(context) }
        runCatching { Weather.refreshIfStale(context) }

        val openApp = openIntent(context, MainActivity::class.java, prayer, notificationId, adhanAt, iqamahAt)
        val alarmScreen = openIntent(context, PrayerAlarmActivity::class.java, prayer, notificationId, adhanAt, iqamahAt, endsAt, ending = type == "lastchance")
        val going = SalahFlow.responded(context, adhanAt)
        // Battery savers can hold an alarm back for hours: never announce Maghrib at Isha.
        if (isStale(type, adhanAt, endsAt, System.currentTimeMillis())) return
        SalahFlow.rememberIqamah(context, adhanAt, iqamahAt)

        when (type) {
            "test" -> {
                PrayerSound.alert(context, PrayerVibration.Strength.ALERT)
                PrayerNotifications.post(
                    context, prayer, PrayerNotifications.Stage.TEST, 0L, 0L,
                    openApp,
                    fullScreen = openIntent(context, PrayerAlarmActivity::class.java, "Test", notificationId + 9, 0L, 0L)
                )
            }

            // 30, 10 and 5 minutes before: a nudge that says how long is left. Never locks.
            "pre" -> {
                if (going) return
                PrayerSound.alert(context, PrayerVibration.Strength.FULL)
                PrayerNotifications.post(context, prayer, PrayerNotifications.Stage.SOON, adhanAt, iqamahAt, openApp)
            }

            "jumuah" -> {
                PrayerSound.alert(context, PrayerVibration.Strength.FULL)
                PrayerNotifications.post(context, "Jumu'ah", PrayerNotifications.Stage.JUMUAH, adhanAt, iqamahAt, openApp)
            }

            // The main alert: forceful, over the lock screen, until you respond.
            "adhan" -> {
                // The last prayer's cards go the moment the next one comes in.
                SalahTracker.ALL.filter { it != prayer }.forEach { PrayerNotifications.clear(context, it, keepMissed = true) }
                if (going) {
                    // Already on their way: a tap on the shoulder, not an alarm.
                    PrayerSound.alert(context, PrayerVibration.Strength.SHORT)
                    PrayerNotifications.post(context, prayer, PrayerNotifications.Stage.ADHAN, adhanAt, iqamahAt, openApp)
                    if (PrayerWindow.effectiveStart(context) == PrayerWindow.Start.ADHAN) PrayerWindow.open(context, prayer, adhanAt, iqamahAt)
                    if (!Masjid.ready(context, prayer) && PocketWatch.enabled(context)) runCatching {
                        androidx.core.content.ContextCompat.startForegroundService(context, PocketWatch.intent(context, prayer, adhanAt, going = false))
                    }
                    return
                }
                val fajr = prayer == "Fajr"
                val walk = fajr && SalahFlow.fajrWalk(context)
                PrayerSound.alert(context, PrayerVibration.Strength.ALERT, ring = PrayerSound.rings(context, prayer),
                    loud = fajr, forMs = if (walk) SalahFlow.FAJR_RING_MS else 0L)
                PrayerNotifications.post(
                    context, prayer, PrayerNotifications.Stage.ADHAN, adhanAt, iqamahAt, if (walk) alarmScreen else openApp,
                    fullScreen = alarmScreen
                )
                if (PrayerWindow.effectiveStart(context) == PrayerWindow.Start.ADHAN) PrayerWindow.open(context, prayer, adhanAt, iqamahAt)
            }

            // The window can instead open shortly before iqamah (a setting).
            "lock" -> if (PrayerWindow.effectiveStart(context) == PrayerWindow.Start.BEFORE_IQAMAH) PrayerWindow.open(context, prayer, adhanAt, iqamahAt)

            // The last minutes before iqamah: a soft chime until it's time, unless they've already gone.
            "chime" -> if (!going && PrayerSound.chimeOn(context) && iqamahAt > System.currentTimeMillis()) PrayerSound.chime(context, iqamahAt)

            "reminder" -> {
                if (going) return
                PrayerSound.alert(context, PrayerVibration.Strength.SHORT)
                PrayerNotifications.post(context, prayer, PrayerNotifications.Stage.REMINDER, adhanAt, iqamahAt, openApp)
            }

            "iqamah" -> {
                if (PrayerWindow.hasPrayed(context, adhanAt)) return
                PrayerSound.alert(context, if (going) PrayerVibration.Strength.SHORT else PrayerVibration.Strength.ALERT)
                PrayerNotifications.post(
                    context, prayer, PrayerNotifications.Stage.IQAMAH, adhanAt, iqamahAt, alarmScreen,
                    fullScreen = if (going) null else alarmScreen
                )
            }

            "lastchance" -> {
                if (going || endsAt <= System.currentTimeMillis()) return
                PrayerSound.alert(context, PrayerVibration.Strength.ALERT)
                PrayerNotifications.post(
                    context, prayer, PrayerNotifications.Stage.LAST_CHANCE, adhanAt, endsAt, openApp,
                    fullScreen = alarmScreen
                )
            }

            // The time ended with no answer: the lost-time screen waits over the lock screen
            // (it doesn't light up the phone) until the person wakes or picks it up.
            "missed" -> {
                if (going || PrayerLog.pending(context) != null) return
                PrayerLog.setPending(context, prayer, adhanAt)
                val lost = PendingIntent.getActivity(
                    context, notificationId + 7,
                    Intent(context, LostTimeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                // Dhuhr, Asr and Maghrib end exactly as the next adhan comes in: that prayer gets the
                // screen, and the question waits as a card. Fajr and Isha end with nothing following.
                PrayerNotifications.post(context, prayer, PrayerNotifications.Stage.MISSED, adhanAt, 0L, lost,
                    fullScreen = if (prayer == "Fajr" || prayer == "Isha") lost else null)
            }

            // Tahajjud: wakes like Fajr, at the time the person chose.
            "tahajjud" -> {
                PrayerSound.alert(context, PrayerVibration.Strength.ALERT, ring = SalahFlow.fajrSound(context), loud = true)
                PrayerNotifications.post(
                    context, "Tahajjud", PrayerNotifications.Stage.TAHAJJUD, adhanAt, 0L, openApp,
                    fullScreen = openIntent(context, PrayerAlarmActivity::class.java, "Tahajjud", notificationId, adhanAt, 0L)
                )
            }
        }
    }

    private fun openIntent(
        context: Context,
        destination: Class<*>,
        prayer: String,
        notificationId: Int,
        adhanAt: Long,
        iqamahAt: Long,
        endsAt: Long = 0L,
        ending: Boolean = false
    ): PendingIntent {
        val intent = Intent(context, destination).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (destination == PrayerAlarmActivity::class.java) {
                putExtra("prayer", prayer)
                putExtra("notification_id", notificationId)
                putExtra(EXTRA_ADHAN_AT, adhanAt)
                putExtra(EXTRA_IQAMAH_AT, iqamahAt)
                putExtra(EXTRA_ENDS_AT, endsAt)
                putExtra(PrayerAlarmActivity.EXTRA_ENDING, ending)
            }
        }
        return PendingIntent.getActivity(
            context,
            notificationId + if (destination == PrayerAlarmActivity::class.java) 2 else 0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    companion object {
        const val EXTRA_ADHAN_AT = "adhan_at"
        const val EXTRA_IQAMAH_AT = "iqamah_at"
        const val EXTRA_ENDS_AT = "ends_at"

        /** Pure: an alert delivered after its moment has passed. Early reminders expire at the adhan, the rest when the prayer ends. */
        internal fun isStale(type: String, adhanAt: Long, endsAt: Long, now: Long): Boolean = when (type) {
            "pre", "jumuah", "tahajjud" -> adhanAt > 0 && now >= adhanAt
            "adhan", "reminder", "chime", "lock", "iqamah", "lastchance" -> endsAt > 0 && now >= endsAt
            else -> false
        }

        /** The "I'm going to pray" button on prayer cards. */
        fun goingIntent(context: Context, prayer: String, adhanAt: Long, iqamahAt: Long): PendingIntent =
            // The tap starts the watcher directly, which is what lets masjid mode see the location.
            SalahFlow.follower(context, prayer, adhanAt, iqamahAt)?.let {
                PendingIntent.getForegroundService(context, PrayerNotifications.notificationId(prayer) + 6, it,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            } ?: PendingIntent.getBroadcast(
                context, PrayerNotifications.notificationId(prayer) + 5,
                Intent(context, PrayerReminderReceiver::class.java)
                    .putExtra("prayer", prayer).putExtra("type", "going").putExtra(EXTRA_ADHAN_AT, adhanAt),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
    }
}
