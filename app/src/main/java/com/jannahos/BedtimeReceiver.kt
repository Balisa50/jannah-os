package com.jannahos

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat

/** Bedtime reminder: a quiet nudge to read Surah al-Mulk. Nothing is locked. */
class BedtimeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!Settings.isBedtimeLockEnabled(context)) return
        runCatching { remind(context) }
        runCatching { BedtimeScheduler.schedule(context) }
    }

    private fun remind(context: Context) {
        if (!NotificationAccess.canPost(context)) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Bedtime reminder", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "A quiet reminder to read Surah al-Mulk before sleep"
                    setSound(null, null)
                }
            )
        }
        val open = PendingIntent.getActivity(
            context, NOTIFICATION_ID,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(MainActivity.EXTRA_ROUTE, "quran"),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_prayer)
            .setContentTitle("Bedtime \u00B7 Surah al-Mulk")
            .setContentText("Wind down and read al-Mulk before you sleep.")
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        runCatching { manager.notify(NOTIFICATION_ID, n) }
    }

    companion object {
        private const val CHANNEL_ID = "bedtime_reminder"
        private const val NOTIFICATION_ID = 7788
    }
}
