package com.jannahos

import android.content.Context

/**
 * Rebuilds user-enabled schedules after boot, app update, date/time changes,
 * and an ordinary app launch (which also recovers schedules after force-stop).
 *
 * Each feature is isolated so one unavailable capability cannot suppress the
 * remaining schedules.
 */
object ScheduleRestorer {
    fun restore(context: Context) {
        val appContext = context.applicationContext

        runCatching { PrayerReminderScheduler.scheduleAllForToday(appContext) }
        runCatching { PrayerWindow.heal(appContext) }
        runCatching { Weather.refreshIfStale(appContext) }
    }
}
