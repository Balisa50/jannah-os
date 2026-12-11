package com.jannahos.siraj.layer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import androidx.core.app.NotificationCompat
import com.jannahos.DndHelper
import com.jannahos.MainActivity
import com.jannahos.NotificationAccess
import com.jannahos.R

/** Fires when a protected window ends: closes "Pray now" and shows the summary. */
class ShieldReleaseReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val now = System.currentTimeMillis()
        if (intent.action == ACTION_END_PRAY_NOW) {
            PrayNow.stop(context)
            return
        }
        val manualUntil = LayerSettings.manualUntil(context)
        if (manualUntil in 1..(now + 5_000L)) PrayNow.finishQuietly(context)
        postSummary(context, ShieldLedger.drain(context, now))
    }

    companion object {
        const val ACTION_RELEASE = "com.jannahos.siraj.SHIELD_RELEASE"
        const val ACTION_END_PRAY_NOW = "com.jannahos.siraj.END_PRAY_NOW"
        const val CHANNEL = "siraj_shield"
        const val SUMMARY_ID = 41_001
        const val PRAY_NOW_ID = 41_002

        fun scheduleAt(context: Context, at: Long) {
            // One pending release per window end (minute granularity).
            val code = 41_000_000 + ((at / 60_000L) % 900_000L).toInt()
            scheduleInexact(
                context, at + 2_000L,
                broadcast(context, ShieldReleaseReceiver::class.java, code) { action = ACTION_RELEASE }
            )
        }

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Salah Shield", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "What arrived while you prayed, and the Pray now card."
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                    setSound(null, null)
                    enableVibration(false)
                }
            )
        }

        fun postSummary(context: Context, counts: Map<String, Int>) {
            if (counts.isEmpty() || !NotificationAccess.canPost(context)) return
            ensureChannel(context)
            val pm = context.packageManager
            val labelled = counts.map { (pkg, n) -> appLabel(pm, pkg) to n }
            val parked = com.jannahos.siraj.flow.ParkIt.take(context)
            val text = ShieldSummary.line(labelled)
            val open = PendingIntent.getActivity(
                context, SUMMARY_ID,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val n = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_prayer)
                .setColor(Color.parseColor("#1F9E73"))
                .setContentTitle(if (parked != null) "Back to: ${parked.text}" else "While you prayed")
                .setContentText(text)
                // Your own next step first, then everyone else's messages.
                .setStyle(NotificationCompat.BigTextStyle().bigText(
                    (if (parked != null) "Back to: ${parked.text}\n\n" else "") +
                        "While you prayed: $text\nThey are back in your notifications."
                ))
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .setTimeoutAfter(60 * 60_000L)
                .setContentIntent(open)
                .build()
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            runCatching { nm.notify(SUMMARY_ID, n) }
        }

        private fun appLabel(pm: PackageManager, pkg: String): String = runCatching {
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        }.getOrDefault(pkg.substringAfterLast('.'))
    }
}

object ShieldSummary {
    /** "4 from WhatsApp · 2 from Gmail · 3 more" — pure, unit-tested. */
    fun line(counts: List<Pair<String, Int>>): String {
        val sorted = counts.filter { it.second > 0 }.sortedByDescending { it.second }
        if (sorted.isEmpty()) return ""
        val shown = sorted.take(3).joinToString(" · ") { (app, n) -> "$n from $app" }
        val rest = sorted.drop(3).sumOf { it.second }
        return if (rest > 0) "$shown · $rest more" else shown
    }
}

/**
 * "I'm about to pray": opens a manual protected window for [LayerSettings.PRAY_NOW_MINUTES],
 * optionally silences calls with Do Not Disturb, and restores everything afterwards.
 */
object PrayNow {
    fun isActive(context: Context, now: Long = System.currentTimeMillis()) =
        LayerSettings.manualUntil(context) > now

    fun start(context: Context, minutes: Int = LayerSettings.PRAY_NOW_MINUTES) {
        val until = System.currentTimeMillis() + minutes.coerceIn(5, 120) * 60_000L
        startUntil(context, until, "In prayer", "Notifications are held until you return.",
            useDnd = LayerSettings.prayNowUsesDnd(context), countdownTo = until)
    }

    /** Holds notifications until [until]; used by Pray now and by Focus until salah. */
    fun startUntil(context: Context, until: Long, title: String, body: String, useDnd: Boolean, countdownTo: Long) {
        LayerSettings.setManualUntil(context, until)
        if (useDnd) DndHelper.enableDnd(context)
        ShieldReleaseReceiver.scheduleAt(context, until)
        postCard(context, until, title, body, countdownTo)
        com.jannahos.SirajWidget.refreshAll(context)
    }

    /** Ended by the user. */
    fun stop(context: Context) {
        val until = LayerSettings.manualUntil(context)
        finishQuietly(context)
        // Notifications already snoozed stay snoozed until the planned end (Android
        // has no "unsnooze"); the summary still tells the user what is on its way.
        if (until > 0L) ShieldReleaseReceiver.postSummary(context, ShieldLedger.drain(context, until))
    }

    /** Ended by time: restore state without a second summary. */
    fun finishQuietly(context: Context) {
        LayerSettings.setManualUntil(context, 0L)
        DndHelper.disableDnd(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(ShieldReleaseReceiver.PRAY_NOW_ID)
        com.jannahos.SirajWidget.refreshAll(context)
    }

    private fun postCard(context: Context, until: Long, title: String, body: String, countdownTo: Long) {
        if (!NotificationAccess.canPost(context)) return
        ShieldReleaseReceiver.ensureChannel(context)
        val end = broadcast(context, ShieldReleaseReceiver::class.java, ShieldReleaseReceiver.PRAY_NOW_ID) {
            action = ShieldReleaseReceiver.ACTION_END_PRAY_NOW
        }
        val n = NotificationCompat.Builder(context, ShieldReleaseReceiver.CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_prayer)
            .setColor(Color.parseColor("#1F9E73"))
            .setContentTitle(title)
            .setContentText(body)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setWhen(countdownTo)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setTimeoutAfter(until - System.currentTimeMillis() + 60_000L)
            .addAction(0, "I'm back", end)
            .build()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching { nm.notify(ShieldReleaseReceiver.PRAY_NOW_ID, n) }
    }
}
