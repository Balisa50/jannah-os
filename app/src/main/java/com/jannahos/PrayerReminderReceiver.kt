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

        // Keep the next day's alarms armed as today's alarms are delivered.
        runCatching { PrayerReminderScheduler.scheduleNextDay(context) }

        val adhanAt = intent.getLongExtra(EXTRA_ADHAN_AT, 0L)
        val iqamahAt = intent.getLongExtra(EXTRA_IQAMAH_AT, 0L)
        val openApp = openIntent(context, MainActivity::class.java, prayer, notificationId)

        when (type) {
            "test" -> {
                PrayerVibration.play(context, PrayerVibration.Strength.FULL)
                PrayerNotifications.post(
                    context, prayer, PrayerNotifications.Stage.TEST, 0L, 0L,
                    openApp, id = notificationId + 9,
                    fullScreen = openIntent(context, PrayerAlarmActivity::class.java, "Fajr", notificationId + 9)
                )
            }

            "soon" -> {
                // The approach is what matters: a strong buzz makes you look while there is time.
                PrayerVibration.play(context, PrayerVibration.Strength.FULL)
                PrayerNotifications.post(
                    context, prayer, PrayerNotifications.Stage.SOON, adhanAt, iqamahAt, openApp
                )
            }

            "adhan" -> {
                run {
                    PrayerVibration.play(context, PrayerVibration.Strength.FULL)
                    PrayerNotifications.post(
                        context, prayer, PrayerNotifications.Stage.ADHAN, adhanAt, iqamahAt, openApp,
                        fullScreen = openIntent(context, PrayerAlarmActivity::class.java, prayer, notificationId)
                    )
                    // Salah lock (if switched on): cover every app until the prayer window ends.
                    SalahLock.startIfEnabled(context, prayer, adhanAt)
                }
            }

            "reminder" -> {
                PrayerVibration.play(context, PrayerVibration.Strength.SHORT)
                PrayerNotifications.post(
                    context, prayer, PrayerNotifications.Stage.REMINDER, adhanAt, iqamahAt, openApp
                )
            }

            "iqamah" -> {
                PrayerVibration.play(context, PrayerVibration.Strength.SHORT)
                // Background receivers cannot reliably launch activities. Deliver a
                // high-priority notification; the user opens the alarm screen explicitly.
                PrayerNotifications.post(
                    context, prayer, PrayerNotifications.Stage.IQAMAH, adhanAt, iqamahAt,
                    openIntent(context, PrayerAlarmActivity::class.java, prayer, notificationId),
                    fullScreen = openIntent(context, PrayerAlarmActivity::class.java, prayer, notificationId)
                )
            }
        }
    }

    private fun openIntent(
        context: Context,
        destination: Class<*>,
        prayer: String,
        notificationId: Int
    ): PendingIntent {
        val intent = Intent(context, destination).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (destination == PrayerAlarmActivity::class.java) {
                putExtra("prayer", prayer)
                putExtra("notification_id", notificationId)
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
    }
}
