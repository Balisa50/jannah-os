package com.jannahos

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat

/**
 * Everything that can silently stop the alerts, checked in one place with a one-tap fix.
 * Phone makers' battery savers and Android updates are the usual culprits; after an
 * update SIRAJ checks again and asks the person to fix anything that was switched off.
 */
object HealthCheck {
    data class Item(val title: String, val why: String, val ok: Boolean, val fix: Intent?)

    private fun app(c: Context) = Uri.parse("package:${c.packageName}")

    fun items(c: Context): List<Item> {
        val nm = c.getSystemService(NotificationManager::class.java)
        val am = c.getSystemService(AlarmManager::class.java)
        val pm = c.getSystemService(PowerManager::class.java)
        val list = mutableListOf<Item>()
        list += Item(tr("City"), tr("Prayer times need your city once"),
            !(Settings.lat(c) == 0.0 && Settings.lon(c) == 0.0), null)
        list += Item(tr("Notifications"), tr("Prayer alerts are notifications"),
            NotificationAccess.canPost(c),
            Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, c.packageName))
        if (Build.VERSION.SDK_INT >= 31) list += Item(tr("Exact timing"), tr("So alerts come on the minute, not late"),
            am?.canScheduleExactAlarms() == true,
            Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, app(c)))
        if (Build.VERSION.SDK_INT >= 34) list += Item(tr("Show over the lock screen"), tr("So adhan lights up a locked phone"),
            nm?.canUseFullScreenIntent() == true,
            Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, app(c)))
        list += Item(tr("Battery saver"), tr("Stops your phone killing SIRAJ in the background"),
            pm?.isIgnoringBatteryOptimizations(c.packageName) == true,
            Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, app(c)))
        if (PrayerWindow.silenceOn(c)) list += Item(tr("Do Not Disturb access"), tr("So SIRAJ can silence the phone at prayer"),
            PrayerWindow.Silence.allowed(c), Intent(android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
        if (PrayerWindow.blockOn(c)) list += Item(tr("App blocker"), tr("So chosen apps pause during prayer"),
            AppBlocker.enabled(c), Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
        return list
    }

    fun problems(c: Context) = items(c).count { !it.ok }

    /** After a reboot: if Android was updated and something is off, say so. */
    fun afterBoot(c: Context) {
        val prefs = c.getSharedPreferences("siraj_health", Context.MODE_PRIVATE)
        val before = prefs.getString("fingerprint", null)
        prefs.edit().putString("fingerprint", Build.FINGERPRINT).apply()
        if (before == null || before == Build.FINGERPRINT || problems(c) == 0 || !NotificationAccess.canPost(c)) return
        val nm = c.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(
            android.app.NotificationChannel("siraj_health", "SIRAJ check", NotificationManager.IMPORTANCE_DEFAULT))
        val open = android.app.PendingIntent.getActivity(c, 7320, Intent(c, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(c, "siraj_health")
            .setSmallIcon(R.drawable.ic_stat_prayer)
            .setContentTitle(tr("Your phone updated. Check SIRAJ still works"))
            .setContentText(tr("Some settings were switched off. Tap to fix them so you don't miss a prayer."))
            .setContentIntent(open).setAutoCancel(true).build()
        runCatching { nm.notify(7320, n) }
    }
}
