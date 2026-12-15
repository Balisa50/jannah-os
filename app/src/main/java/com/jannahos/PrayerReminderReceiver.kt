package com.jannahos

import android.app.NotificationManager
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
            // "I prayed" / "I'm going to pray": stop everything for this prayer.
            "going" -> {
                SalahFlow.respond(context, adhanAt)
                if (PrayerWindow.current(context)?.adhanAt == adhanAt) PrayerWindow.close(context)
                PrayerVibration.stop(context)
                PrayerSound.stop(context)
                (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(notificationId)
                return
            }
            "window_close" -> { PrayerWindow.close(context); return }
        }

        // Keep the next day's alarms armed as today's alarms are delivered.
        runCatching { PrayerReminderScheduler.scheduleNextDay(context) }
        runCatching { Weather.refreshIfStale(context) }

        val openApp = openIntent(context, MainActivity::class.java, prayer, notificationId, adhanAt, iqamahAt)
        val alarmScreen = openIntent(context, PrayerAlarmActivity::class.java, prayer, notificationId, adhanAt, iqamahAt)
        val going = SalahFlow.responded(context, adhanAt)
        SalahFlow.rememberIqamah(context, adhanAt, iqamahAt)

        when (type) {
            "test" -> {
                PrayerVibration.play(context, PrayerVibration.Strength.ALERT)
                PrayerSound.ring(context, PrayerSound.ADHAN_RING_MS, loud = false)
                PrayerNotifications.post(
                    context, prayer, PrayerNotifications.Stage.TEST, 0L, 0L,
                    openApp, id = notificationId + 9,
                    fullScreen = openIntent(context, PrayerAlarmActivity::class.java, "Fajr", notificationId + 9, 0L, 0L)
                )
            }

            // 30, 10 and 5 minutes before: a nudge that says how long is left. Never locks.
            "pre" -> {
                if (going) return
                PrayerVibration.play(context, PrayerVibration.Strength.FULL)
                if (SalahFlow.reminderSound(context)) PrayerSound.ring(context, PrayerSound.REMINDER_RING_MS, loud = false)
                PrayerNotifications.post(context, prayer, PrayerNotifications.Stage.SOON, adhanAt, iqamahAt, openApp)
            }

            "jumuah" -> {
                PrayerVibration.play(context, PrayerVibration.Strength.FULL)
                PrayerNotifications.post(context, "Jumu'ah", PrayerNotifications.Stage.JUMUAH, adhanAt, iqamahAt, openApp)
            }

            // The main alert: forceful, over the lock screen, until you respond.
            "adhan" -> {
                PrayerVibration.play(context, PrayerVibration.Strength.ALERT)
                val fajr = prayer == "Fajr"
                val loud = fajr || PrayerLog.adapt(context, prayer).loud
                val walk = fajr && SalahFlow.fajrWalk(context)
                if ((fajr && SalahFlow.fajrSound(context)) || (!fajr && SalahFlow.alertSound(context))) {
                    PrayerSound.ring(context, if (walk) SalahFlow.FAJR_RING_MS else PrayerSound.ADHAN_RING_MS, loud = loud)
                }
                PrayerNotifications.post(
                    context, prayer, PrayerNotifications.Stage.ADHAN, adhanAt, iqamahAt, if (walk) alarmScreen else openApp,
                    fullScreen = alarmScreen
                )
                if (PrayerWindow.effectiveStart(context) == PrayerWindow.Start.ADHAN) PrayerWindow.open(context, prayer, adhanAt, iqamahAt)
            }

            // The window can instead open shortly before iqamah (a setting).
            "lock" -> if (PrayerWindow.effectiveStart(context) == PrayerWindow.Start.BEFORE_IQAMAH) PrayerWindow.open(context, prayer, adhanAt, iqamahAt)

            // Last minutes before iqamah: a soft chime, unless you've already gone.
            "ding" -> if (!going && iqamahAt > System.currentTimeMillis()) {
                PrayerSound.ding(context, iqamahAt, SalahFlow.dingTone(context))
            }

            "reminder" -> {
                if (going) return
                PrayerVibration.play(context, PrayerVibration.Strength.SHORT)
                PrayerNotifications.post(context, prayer, PrayerNotifications.Stage.REMINDER, adhanAt, iqamahAt, openApp)
            }

            "iqamah" -> {
                PrayerVibration.play(context, PrayerVibration.Strength.SHORT)
                PrayerNotifications.post(
                    context, prayer, PrayerNotifications.Stage.IQAMAH, adhanAt, iqamahAt, alarmScreen,
                    fullScreen = if (going) null else alarmScreen
                )
            }

            "lastchance" -> {
                if (going || endsAt <= System.currentTimeMillis()) return
                PrayerVibration.play(context, PrayerVibration.Strength.ALERT)
                PrayerSound.ring(context, PrayerSound.REMINDER_RING_MS * 2, loud = false)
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
                PrayerNotifications.post(context, prayer, PrayerNotifications.Stage.MISSED, adhanAt, 0L, lost, fullScreen = lost)
            }

            // Tahajjud: wakes like Fajr, at the time the person chose.
            "tahajjud" -> {
                PrayerVibration.play(context, PrayerVibration.Strength.ALERT)
                PrayerSound.ring(context, PrayerSound.ADHAN_RING_MS, loud = true)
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
        iqamahAt: Long
    ): PendingIntent {
        val intent = Intent(context, destination).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (destination == PrayerAlarmActivity::class.java) {
                putExtra("prayer", prayer)
                putExtra("notification_id", notificationId)
                putExtra(EXTRA_ADHAN_AT, adhanAt)
                putExtra(EXTRA_IQAMAH_AT, iqamahAt)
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

        /** The "I'm going to pray" button on prayer cards. */
        fun goingIntent(context: Context, prayer: String, adhanAt: Long): PendingIntent =
            PendingIntent.getBroadcast(
                context, PrayerNotifications.notificationId(prayer) + 5,
                Intent(context, PrayerReminderReceiver::class.java)
                    .putExtra("prayer", prayer).putExtra("type", "going").putExtra(EXTRA_ADHAN_AT, adhanAt),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
    }
}
