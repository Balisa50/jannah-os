package com.jannahos

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

object PrayerReminderScheduler {
    private val orderedPrayers = listOf("fajr", "dhuhr", "asr", "maghrib", "isha")

    private val worker = java.util.concurrent.Executors.newSingleThreadExecutor()

    /** The screens' way in: arming ~100 alarms on the main thread made taps stutter. */
    fun reschedule(ctx: Context) {
        val app = ctx.applicationContext
        worker.execute {
            runCatching { scheduleAllForToday(app) }
            runCatching { SirajWidget.refreshAll(app) }
        }
    }

    @Synchronized
    fun scheduleAllForToday(ctx: Context) {
        cancelLegacyAlarmsOnce(ctx)
        // Yesterday too: Isha's time can run past midnight.
        scheduleDate(ctx, Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) })
        scheduleDate(ctx, Calendar.getInstance())
        scheduleNextDay(ctx)
    }

    /** Every alarm slot a prayer can use; cancelled before each re-arm so nothing switched off still fires. */
    internal val SLOTS: List<Int> = listOf(0, 1) + (10..13) + (20..31) + listOf(90) + (93..99)

    private fun cancelDate(ctx: Context, dateKey: Int) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(ctx, PrayerReminderReceiver::class.java)
        for (index in orderedPrayers.indices) for (code in SLOTS) {
            val pi = PendingIntent.getBroadcast(ctx, requestCode(dateKey, index, code), intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE) ?: continue
            am.cancel(pi)
            pi.cancel()
        }
    }

    // Called by alarm receivers as a rolling horizon, so schedules remain
    // populated even when the user does not reopen the app every day.
    @Synchronized
    fun scheduleNextDay(ctx: Context) {
        val tomorrow = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
        }
        scheduleDate(ctx, tomorrow)
    }

    private fun scheduleDate(ctx: Context, date: Calendar) {
        val lat = Settings.lat(ctx)
        val lon = Settings.lon(ctx)
        if (lat == 0.0 && lon == 0.0) return

        val times = SalahScheduler.timesForDate(ctx, lat, lon, date)
        val nextFajr = SalahScheduler.timesForDate(ctx, lat, lon, (date.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) })["fajr"]
        val now = System.currentTimeMillis()
        val dateKey = dateKey(date)
        val isFriday = date.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY
        val since = Settings.onboardedAt(ctx)
        cancelDate(ctx, dateKey)

        if (SalahFlow.tahajjudOn(ctx)) {
            val fajr = times["fajr"]
            val prevMaghrib = SalahScheduler.timesForDate(ctx, lat, lon, (date.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) })["maghrib"]
            if (fajr != null && prevMaghrib != null) {
                val at = SalahFlow.tahajjudAt(prevMaghrib, fajr, SalahFlow.tahajjudBeforeFajr(ctx))
                if (at > now) {
                    val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                    setAlarm(ctx, am, "Tahajjud", at, "tahajjud", dateKey, 0, 90, fajr to 0L)
                }
            }
        }

        for ((index, key) in orderedPrayers.withIndex()) {
            val adhanTime = times[key] ?: continue
            val windowEnd = SalahFlow.windowEnd(key, times, nextFajr)
            // A prayer still to come, or one running now (its iqamah and last warning are still ahead).
            if (adhanTime > now || (windowEnd != null && windowEnd > now && adhanTime >= since)) {
                schedulePrayerSequence(
                    ctx = ctx,
                    prayerName = SalahTracker.label(key),
                    adhanTime = adhanTime,
                    isJummah = key == "dhuhr" && isFriday,
                    dateKey = dateKey,
                    prayerIndex = index,
                    windowEnd = windowEnd
                )
            }
        }
    }

    private fun schedulePrayerSequence(
        ctx: Context,
        prayerName: String,
        adhanTime: Long,
        isJummah: Boolean,
        dateKey: Int,
        prayerIndex: Int,
        windowEnd: Long?
    ) {
        val alarmManager = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val prayerKey = orderedPrayers[prayerIndex]
        val iqamahTime = com.jannahos.siraj.prayer.PrayerProfile.iqamahAt(
            ctx, prayerKey, adhanTime, com.jannahos.siraj.prayer.PrayerProfile.dayOf(adhanTime)
        )

        val times = adhanTime to iqamahTime

        // Nudges before the adhan: they say how long is left and never lock. A prayer the
        // person has been missing (for work, forgetting, or often) also gets one at 45 minutes.
        val adapt = PrayerLog.adapt(ctx, prayerKey)
        // The first reminder's time is learned per person (60, 45 or 30 minutes before).
        val first = if (adhanTime > System.currentTimeMillis()) Learner.leadFor(ctx, prayerKey, adhanTime) else PRE_MINUTES.first()
        val pre = (listOf(first) + (if (adapt.early && first < 45) listOf(45) else emptyList()) + PRE_MINUTES.drop(1)).distinct().sortedDescending()
        pre.forEachIndexed { i, minutes ->
            val at = adhanTime - minutes * 60_000L
            if (at > System.currentTimeMillis()) setAlarm(ctx, alarmManager, prayerName, at, "pre", dateKey, prayerIndex, 10 + i, times, windowEnd ?: 0L)
        }

        // Jumu'ah: a reminder an hour early, so you can go early.
        if (isJummah) {
            val early = adhanTime - 60 * 60_000L
            if (early > System.currentTimeMillis()) setAlarm(ctx, alarmManager, prayerName, early, "jumuah", dateKey, prayerIndex, 96, times, windowEnd ?: 0L)
        }

        if (adhanTime > System.currentTimeMillis()) setAlarm(ctx, alarmManager, prayerName, adhanTime, "adhan", dateKey, prayerIndex, 1, times, windowEnd ?: 0L)

        // Forgetting this prayer lately: a nudge every 5 minutes until iqamah.
        if (adapt.nudges) {
            val gap = ((iqamahTime - adhanTime) / 60_000L).toInt()
            (5 until gap step 5).take(12).forEachIndexed { i, m ->
                val at = adhanTime + m * 60_000L
                if (at > System.currentTimeMillis()) setAlarm(ctx, alarmManager, prayerName, at, "reminder", dateKey, prayerIndex, 20 + i, times, windowEnd ?: 0L)
            }
        }

        // If the window is set to open before iqamah rather than at adhan.
        val lockAt = iqamahTime - LOCK_LEAD_MINUTES * 60_000L
        if (lockAt > System.currentTimeMillis()) setAlarm(ctx, alarmManager, prayerName, lockAt, "lock", dateKey, prayerIndex, 98, times, windowEnd ?: 0L)

        PrayerSound.chimeAt(adhanTime, iqamahTime)?.let { at ->
            if (at > System.currentTimeMillis()) setAlarm(ctx, alarmManager, prayerName, at, "chime", dateKey, prayerIndex, 93, times, windowEnd ?: 0L)
        }

        if (iqamahTime > System.currentTimeMillis()) setAlarm(ctx, alarmManager, prayerName, iqamahTime, "iqamah", dateKey, prayerIndex, 99, times, windowEnd ?: 0L)

        // If you never said you were going: a last warning before the time runs out,
        // then, once it has passed, the lost-time screen waits for you.
        if (windowEnd != null && windowEnd > System.currentTimeMillis()) {
            setAlarm(ctx, alarmManager, prayerName, windowEnd, "missed", dateKey, prayerIndex, 94, times, endsAt = windowEnd)
        }
        if (windowEnd != null) {
            val last = windowEnd - SalahFlow.LAST_CHANCE_MINUTES * 60_000L
            if (last > iqamahTime && last > System.currentTimeMillis()) {
                setAlarm(ctx, alarmManager, prayerName, last, "lastchance", dateKey, prayerIndex, 97, times, endsAt = windowEnd)
            }
        }
    }

    private fun setAlarm(
        ctx: Context,
        alarmManager: AlarmManager,
        prayer: String,
        time: Long,
        type: String,
        dateKey: Int,
        prayerIndex: Int,
        code: Int,
        times: Pair<Long, Long>,
        endsAt: Long = 0L
    ) {
        val intent = Intent(ctx, PrayerReminderReceiver::class.java).apply {
            putExtra("prayer", prayer)
            putExtra("type", type)
            putExtra(PrayerReminderReceiver.EXTRA_ADHAN_AT, times.first)
            putExtra(PrayerReminderReceiver.EXTRA_IQAMAH_AT, times.second)
            putExtra(PrayerReminderReceiver.EXTRA_ENDS_AT, endsAt)
        }
        val requestCode = requestCode(dateKey, prayerIndex, code)
        val pendingIntent = PendingIntent.getBroadcast(
            ctx,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        when {
            !exact -> alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pendingIntent)
            // A real alarm clock to Android: no battery saver or app standby may hold it back.
            type in CLOCK_TYPES -> alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(time, PendingIntent.getActivity(
                ctx, 7300, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)), pendingIntent)
            else -> alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pendingIntent)
        }
    }

    val PRE_MINUTES = listOf(30, 10, 5)
    const val LOCK_LEAD_MINUTES = 5

    /** The alerts that must never be late. */
    private val CLOCK_TYPES = setOf("adhan", "chime", "iqamah", "lastchance", "tahajjud")


    /** Compact per-day key: last digit of the year plus day-of-year (0..9366). */
    internal fun dateKey(date: Calendar): Int =
        (date.get(Calendar.YEAR) % 10) * 1000 + date.get(Calendar.DAY_OF_YEAR)

    /**
     * Unique PendingIntent request code per (day, prayer, alarm slot).
     * The previous scheme (`year*1000 + doy + index*100 + code`) made consecutive
     * days overlap: tomorrow's adhan (code 1) had the same code as today's first
     * reminder (code 2), so scheduling tomorrow silently replaced today's reminder.
     */
    internal fun requestCode(dateKey: Int, prayerIndex: Int, code: Int): Int =
        dateKey * 1000 + prayerIndex * 100 + code

    /**
     * Builds before this change armed alarms with the old overlapping request codes.
     * Cancel today's and tomorrow's legacy codes once, so an upgraded install does
     * not deliver every alert twice.
     */
    private fun cancelLegacyAlarmsOnce(ctx: Context) {
        val prefs = ctx.getSharedPreferences("siraj_prayer_alarms", Context.MODE_PRIVATE)
        if (prefs.getBoolean("legacy_codes_cleared", false)) return
        val alarmManager = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(ctx, PrayerReminderReceiver::class.java)
        for (offset in 0..1) {
            val day = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, offset) }
            val legacyKey = day.get(Calendar.YEAR) * 1000 + day.get(Calendar.DAY_OF_YEAR)
            for (index in orderedPrayers.indices) {
                for (code in listOf(1, 2, 3, 4, 99)) {
                    val pi = PendingIntent.getBroadcast(
                        ctx, legacyKey + index * 100 + code, intent,
                        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                    ) ?: continue
                    alarmManager.cancel(pi)
                    pi.cancel()
                }
            }
        }
        prefs.edit().putBoolean("legacy_codes_cleared", true).apply()
    }
}
