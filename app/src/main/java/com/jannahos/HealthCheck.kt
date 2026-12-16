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
    /** [problem] says what is wrong in plain words; [fix] opens the exact Android screen (null: the city page). */
    data class Item(val title: String, val problem: String, val ok: Boolean, val fix: Intent?)

    private fun app(c: Context) = Uri.parse("package:${c.packageName}")

    fun items(c: Context): List<Item> {
        val nm = c.getSystemService(NotificationManager::class.java)
        val am = c.getSystemService(AlarmManager::class.java)
        val pm = c.getSystemService(PowerManager::class.java)
        val list = mutableListOf<Item>()
        list += Item(tr("City"), tr("No city set"), !(Settings.lat(c) == 0.0 && Settings.lon(c) == 0.0), null)
        list += Item(tr("Notifications"), tr("Notifications are off"),
            NotificationAccess.canPost(c) && nm?.areNotificationsEnabled() != false,
            Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, c.packageName))
        if (Build.VERSION.SDK_INT >= 31) list += Item(tr("On-time alerts"), tr("Alerts may come late"),
            am?.canScheduleExactAlarms() == true,
            Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, app(c)))
        if (Build.VERSION.SDK_INT >= 34) list += Item(tr("Lock screen alerts"), tr("Alerts can't light up a locked phone"),
            nm?.canUseFullScreenIntent() == true,
            Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, app(c)))
        list += Item(tr("Battery"), tr("Battery saver can stop alerts"),
            pm?.isIgnoringBatteryOptimizations(c.packageName) == true,
            Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, app(c)))
        if (PrayerVibration.style(c) != PrayerVibration.Style.OFF) list += Item(tr("Vibration"), tr("Vibration is off on this phone"),
            !vibrationOff(c), Intent(android.provider.Settings.ACTION_SOUND_SETTINGS))
        if (PrayerWindow.silenceOn(c)) list += Item(tr("Silence during prayer"), tr("Silence isn't allowed yet"),
            PrayerWindow.Silence.allowed(c), Intent(android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
        if (Masjid.places(c).isNotEmpty()) list += Item(tr("Location"), tr("SIRAJ can't see you reach the masjid"),
            Masjid.allowed(c), Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app(c)))
        if (PrayerWindow.blockOn(c)) list += Item(tr("App blocking"), tr("App blocking isn't allowed yet"),
            AppBlocker.enabled(c), blockerSettings(c))
        return list
    }

    /** The phone's own vibration switch, or its alarm vibration strength, turned right down. */
    private fun vibrationOff(c: Context): Boolean = listOf("vibrate_on", "alarm_vibration_intensity").any {
        runCatching { android.provider.Settings.System.getInt(c.contentResolver, it, -1) }.getOrDefault(-1) == 0
    }

    /** Android's accessibility list, scrolled to SIRAJ where the phone supports it. */
    fun blockerSettings(c: Context): Intent {
        val name = android.content.ComponentName(c, AppBlocker::class.java).flattenToString()
        return Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
            .putExtra(":settings:fragment_args_key", name)
            .putExtra(":settings:show_fragment_args", android.os.Bundle().apply { putString(":settings:fragment_args_key", name) })
    }

    /** Opens [intent]; some phones lack a given screen, so fall back to SIRAJ's own App info. */
    fun launch(c: Context, intent: Intent) {
        runCatching { c.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure {
            runCatching {
                c.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app(c)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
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
        val open = android.app.PendingIntent.getActivity(c, 7320, Intent(c, MainActivity::class.java).putExtra(MainActivity.EXTRA_ROUTE, "health").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(c, "siraj_health")
            .setSmallIcon(R.drawable.ic_stat_prayer)
            .setContentTitle(tr("Your phone updated"))
            .setContentText(tr("Tap to switch your prayer alerts back on."))
            .setContentIntent(open).setAutoCancel(true).build()
        runCatching { nm.notify(7320, n) }
    }
}
