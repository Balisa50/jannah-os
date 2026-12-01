package com.jannahos

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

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
                vibrate(context, 1_000)
                PrayerNotifications.post(
                    context, prayer, PrayerNotifications.Stage.TEST, 0L, 0L,
                    openApp, id = notificationId + 9
                )
            }

            "soon" -> {
                // Silent: the countdown simply appears on the lock screen.
                PrayerNotifications.post(
                    context, prayer, PrayerNotifications.Stage.SOON, adhanAt, iqamahAt, openApp
                )
            }

            "adhan" -> {
                if (PrayerLock.enabled(context)) {
                    // The commitment lock is explicitly opt-in. Route through the
                    // dedicated receiver so the persisted timer and service start
                    // remain in one place.
                    context.sendBroadcast(
                        Intent(context, SalahReceiver::class.java).putExtra("prayer", prayer)
                    )
                } else {
                    vibrate(context, 10_000)
                    PrayerNotifications.post(
                        context, prayer, PrayerNotifications.Stage.ADHAN, adhanAt, iqamahAt, openApp
                    )
                }
            }

            "reminder" -> {
                vibrate(context, 3_000)
                PrayerNotifications.post(
                    context, prayer, PrayerNotifications.Stage.REMINDER, adhanAt, iqamahAt, openApp
                )
            }

            "iqamah" -> {
                vibrate(context, 1_500)
                // Background receivers cannot reliably launch activities. Deliver a
                // high-priority notification; the user opens the alarm screen explicitly.
                PrayerNotifications.post(
                    context, prayer, PrayerNotifications.Stage.IQAMAH, adhanAt, iqamahAt,
                    openIntent(context, PrayerAlarmActivity::class.java, prayer, notificationId)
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

    private fun vibrate(context: Context, durationMs: Long) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(
                VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(durationMs)
        }
    }

    companion object {
        const val EXTRA_ADHAN_AT = "adhan_at"
        const val EXTRA_IQAMAH_AT = "iqamah_at"
    }
}
