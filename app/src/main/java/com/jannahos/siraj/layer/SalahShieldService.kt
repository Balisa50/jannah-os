package com.jannahos.siraj.layer

import android.app.AlarmManager
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * Salah Shield.
 *
 * While a salah window (or a manual "I'm about to pray" window) is open,
 * non-essential notifications are snoozed by the system until the window
 * ends. Android re-posts them itself, so nothing is lost or copied, and SIRAJ
 * never stores what they say: only how many came from which app, for a
 * single summary line when the window closes.
 */
class SalahShieldService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val context = applicationContext
        if (!LayerSettings.shieldEnabled(context)) return
        val now = System.currentTimeMillis()
        val window = PrayerWindows.active(context, now) ?: return

        val n = sbn.notification
        val decision = ShieldPolicy.shouldHold(
            packageName = sbn.packageName,
            ownPackage = packageName,
            category = n.category,
            ongoing = sbn.isOngoing,
            clearable = sbn.isClearable,
            foregroundService = (n.flags and Notification.FLAG_FOREGROUND_SERVICE) != 0,
            allowedPackages = LayerSettings.allowedPackages(context),
            windowKind = window.kind,
            millisLeft = window.end - now
        )
        if (!decision) return

        runCatching { snoozeNotification(sbn.key, window.end - now) }.onSuccess {
            val isSummary = (n.flags and Notification.FLAG_GROUP_SUMMARY) != 0
            if (!isSummary) ShieldLedger.record(context, window.end, sbn.packageName, sbn.key)
            ShieldReleaseReceiver.scheduleAt(context, window.end)
        }
    }
}

/** Pure decision logic, unit-tested. */
object ShieldPolicy {
    /** Categories that must always reach the user, even mid-prayer. */
    // Literal values of Notification.CATEGORY_* so this stays testable on the JVM.
    private val alwaysThrough = setOf(
        "call", "alarm", "navigation", "transport", "stopwatch",
        "sys", "service", "progress", "missed_call"
    )

    /** Phone, clock and system packages are never held. */
    private val alwaysThroughPackages = setOf(
        "android", "com.android.systemui", "com.android.phone", "com.android.server.telecom",
        "com.android.dialer", "com.google.android.dialer", "com.samsung.android.dialer",
        "com.samsung.android.incallui", "com.android.incallui",
        "com.android.deskclock", "com.google.android.deskclock", "com.sec.android.app.clockpackage"
    )

    fun shouldHold(
        packageName: String,
        ownPackage: String,
        category: String?,
        ongoing: Boolean,
        clearable: Boolean,
        foregroundService: Boolean,
        allowedPackages: Set<String>,
        windowKind: ProtectedWindow.Kind,
        millisLeft: Long
    ): Boolean {
        if (windowKind == ProtectedWindow.Kind.NIGHT) return false
        if (millisLeft < 30_000L) return false
        if (packageName == ownPackage) return false
        if (packageName in alwaysThroughPackages || packageName in allowedPackages) return false
        if (ongoing || !clearable || foregroundService) return false
        if (category != null && category in alwaysThrough) return false
        return true
    }
}

/**
 * Counts of held notifications per app for the current window.
 * Keys are kept only to avoid double-counting an updated notification and are
 * deleted as soon as the summary is shown.
 */
object ShieldLedger {
    private const val PREFS = "siraj_shield_ledger"

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Synchronized
    fun record(context: Context, windowEnd: Long, pkg: String, key: String) {
        val p = prefs(context)
        val entries = p.getStringSet("entries", emptySet()).orEmpty().toMutableSet()
        entries += "$windowEnd\u0001$pkg\u0001$key"
        p.edit().putStringSet("entries", entries).apply()
    }

    /** Returns app -> count for windows that have ended, and forgets them. */
    @Synchronized
    fun drain(context: Context, now: Long): Map<String, Int> {
        val p = prefs(context)
        val entries = p.getStringSet("entries", emptySet()).orEmpty()
        val (due, keep) = entries.partition { (it.substringBefore('\u0001').toLongOrNull() ?: 0L) <= now + 5_000L }
        p.edit().putStringSet("entries", keep.toSet()).apply()
        return due.map { it.split('\u0001').getOrElse(1) { "" } }
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()
    }

    /** How many notifications are being held for windows still open. Reads only. */
    fun pending(context: Context, now: Long): Int =
        prefs(context).getStringSet("entries", emptySet()).orEmpty()
            .count { (it.substringBefore('\u0001').toLongOrNull() ?: 0L) > now }

    fun clear(context: Context) = prefs(context).edit().clear().apply()
}

internal fun scheduleInexact(context: Context, at: Long, pi: PendingIntent) {
    val am = context.getSystemService(AlarmManager::class.java) ?: return
    // Release does not need to-the-second accuracy; snoozed notifications are
    // re-posted by the system on time regardless of this alarm.
    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
}

internal fun broadcast(context: Context, cls: Class<*>, requestCode: Int, block: Intent.() -> Unit = {}): PendingIntent =
    PendingIntent.getBroadcast(
        context, requestCode, Intent(context, cls).apply(block),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
