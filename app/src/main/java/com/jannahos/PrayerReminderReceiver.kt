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

        // "I'm going to pray" from the card: stop nudging for this prayer.
        if (type == "going") {
            SalahFlow.respond(context, adhanAt)
            PrayerVibration.stop(context)
            FajrSound.stop(context)
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(notificationId)
            return
        }

        // Keep the next day's alarms armed as today's alarms are delivered.
        runCatching { PrayerReminderScheduler.scheduleNextDay(context) }

        val openApp = openIntent(context, MainActivity::class.java, prayer, notificationId, adhanAt, iqamahAt)
        val alarmScreen = openIntent(context, PrayerAlarmActivity::class.java, prayer, notificationId, adhanAt, iqamahAt)
        val going = SalahFlow.responded(context, adhanAt)

        when (type) {
            "test" -> {
                PrayerVibration.play(context, PrayerVibration.Strength.FULL)
                PrayerNotifications.post(
                    context, prayer, PrayerNotifications.Stage.TEST, 0L, 0L,
                    openApp, id = notificationId + 9,
                    fullScreen = openIntent(context, PrayerAlarmActivity::class.java, "Fajr", notificationId + 9, 0L, 0L)
                )
            }

            "jumuah" -> {
                PrayerVibration.play(context, PrayerVibration.Strength.SHORT)
                PrayerNotifications.post(context, "Jumu'ah", PrayerNotifications.Stage.JUMUAH, adhanAt, iqamahAt, openApp)
            }

            "soon" -> {
                // The approach is what matters: a strong buzz makes you look while there is time.
                PrayerVibration.play(context, PrayerVibration.Strength.FULL)
                PrayerNotifications.post(context, prayer, PrayerNotifications.Stage.SOON, adhanAt, iqamahAt, openApp)
            }

            "adhan" -> {
                PrayerVibration.play(context, PrayerVibration.Strength.FULL)
                if (prayer == "Fajr") FajrSound.startIfEnabled(context)
                PrayerNotifications.post(
                    context, prayer, PrayerNotifications.Stage.ADHAN, adhanAt, iqamahAt, openApp,
                    fullScreen = alarmScreen
                )
            }

            "reminder" -> {
                if (going) return
                PrayerVibration.play(context, PrayerVibration.Strength.SHORT)
                if (prayer == "Fajr") FajrSound.startIfEnabled(context)
                PrayerNotifications.post(context, prayer, PrayerNotifications.Stage.REMINDER, adhanAt, iqamahAt, openApp)
            }

            // Lock (if on) from just before iqamah, for the chosen minutes.
            "lock" -> SalahLock.startIfEnabled(context, prayer, System.currentTimeMillis())

            "iqamah" -> {
                PrayerVibration.play(context, PrayerVibration.Strength.SHORT)
                PrayerNotifications.post(
                    context, prayer, PrayerNotifications.Stage.IQAMAH, adhanAt, iqamahAt, alarmScreen,
                    fullScreen = alarmScreen
                )
            }

            "lastchance" -> {
                if (going || endsAt <= System.currentTimeMillis()) return
                PrayerVibration.play(context, PrayerVibration.Strength.FULL)
                PrayerNotifications.post(
                    context, prayer, PrayerNotifications.Stage.LAST_CHANCE, adhanAt, endsAt, openApp,
                    fullScreen = alarmScreen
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
