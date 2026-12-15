package com.jannahos

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import androidx.core.app.NotificationCompat

/**
 * The single place prayer notifications are built.
 *
 * Every prayer gets ONE notification card that evolves in place
 * (soon -> adhan -> reminders -> iqamah) instead of a stack of separate alerts.
 * The card is always readable on the lock screen (VISIBILITY_PUBLIC on both the
 * channel and the notification, plus an explicit public version for OEM skins
 * such as One UI), uses a crescent glyph instead of the generic alarm clock, and
 * shows a live system-drawn countdown, so the owner knows what is happening
 * without unlocking the phone.
 */
object PrayerNotifications {

    enum class Stage { SOON, ADHAN, REMINDER, IQAMAH, TEST, JUMUAH, LAST_CHANCE, TAHAJJUD, MISSED, PICKED_UP }

    /** Heads-up channel for adhan, reminders and iqamah. */
    const val ALERT_CHANNEL = "siraj_prayer_alerts_v2"

    /** Quiet channel for the "prayer soon" card: visible on the lock screen, no sound or heads-up. */
    const val SOON_CHANNEL = "siraj_prayer_soon_v2"

    // Channel lock-screen visibility cannot be changed after a channel is created,
    // so the old channels are replaced rather than edited.
    private val legacyChannels = listOf("prayer_alerts", "pre_prayer")

    private const val ACCENT = "#1F9E73"

    fun notificationId(prayer: String): Int = 10_000 + (prayer.lowercase().hashCode() and 0x7fff)

    /** One id per stage: Android lights up the screen only for a new notification, never an updated one. */
    private fun stageId(prayer: String, stage: Stage): Int = notificationId(prayer) + (stage.ordinal + 1) * 100_000

    /** Removes every card for [prayer]. */
    fun clear(context: Context, prayer: String, keepMissed: Boolean = false) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        Stage.values().filter { !keepMissed || it != Stage.MISSED }.forEach { runCatching { nm.cancel(stageId(prayer, it)) } }
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        legacyChannels.forEach { runCatching { nm.deleteNotificationChannel(it) } }

        nm.createNotificationChannel(
            NotificationChannel(ALERT_CHANNEL, "Prayer alerts", NotificationManager.IMPORTANCE_HIGH).apply {
                description = tr("Adhan time, reminders and iqamah. Shown in full on the lock screen.")
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                // Vibration is driven explicitly by the receiver so its length can vary per stage.
                enableVibration(false)
                setSound(null, null)
                setBypassDnd(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(SOON_CHANNEL, "Prayer approaching", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = tr("A countdown on the lock screen before each prayer.")
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                enableVibration(false)
                setSound(null, null)
            }
        )
    }

    /**
     * @param adhanAt  epoch millis of the adhan, or 0 if unknown (alarms armed by an older build).
     * @param iqamahAt epoch millis of the iqamah, or 0 if unknown.
     */
    fun post(
        context: Context,
        prayer: String,
        stage: Stage,
        adhanAt: Long,
        iqamahAt: Long,
        contentIntent: PendingIntent?,
        note: String? = null,
        fullScreen: PendingIntent? = null
    ) {
        if (!NotificationAccess.canPost(context)) return
        ensureChannels(context)
        val id = stageId(prayer, stage)
        val place = PrayerPlan.place(context, prayer)
        val rain = (stage == Stage.SOON || stage == Stage.ADHAN) && place == PrayerPlan.Place.MASJID && adhanAt > 0 && Weather.rainLikely(context, adhanAt)
        val plan = if (stage == Stage.SOON || stage == Stage.ADHAN)
            listOfNotNull(PrayerPlan.line(prayer, place), if (rain) tr("Rain is likely around {0}. Leave a little earlier.", prayer) else null)
                .joinToString("\n").ifBlank { null }
        else null
        val content = describe(context, prayer, stage, adhanAt, iqamahAt, System.currentTimeMillis())
            .let { c -> if (plan != null) c.copy(body = c.body + "\n" + plan) else c }
            .let { if (note != null) it.copy(body = note) else it }

        fun builder(): NotificationCompat.Builder {
            val channel = if (stage == Stage.SOON || stage == Stage.JUMUAH || stage == Stage.MISSED) SOON_CHANNEL else ALERT_CHANNEL
            return NotificationCompat.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_stat_prayer)
                .setColor(Color.parseColor(ACCENT))
                .setContentTitle(content.title)
                .setContentText(content.body)
                .setSubText(content.subText)
                // Custom layouts make the countdown large enough to read at a glance;
                // the standard style shows it only in the tiny header line.
                .setStyle(NotificationCompat.DecoratedCustomViewStyle())
                .setCustomContentView(cardViews(context, R.layout.notif_prayer_small, content))
                .setCustomHeadsUpContentView(cardViews(context, R.layout.notif_prayer_small, content))
                .setCustomBigContentView(cardViews(context, R.layout.notif_prayer_big, content))
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setCategory(
                    if (stage == Stage.SOON) NotificationCompat.CATEGORY_REMINDER
                    else NotificationCompat.CATEGORY_ALARM
                )
                .setPriority(
                    if (stage == Stage.SOON) NotificationCompat.PRIORITY_DEFAULT
                    else NotificationCompat.PRIORITY_HIGH
                )
                .setOnlyAlertOnce(stage == Stage.SOON)
                .setAutoCancel(true)
                .apply {
                    if (content.countdownTo > 0L) {
                        setWhen(content.countdownTo)
                        setShowWhen(true)
                        setUsesChronometer(true)
                        setChronometerCountDown(true)
                    } else {
                        setShowWhen(true)
                    }
                    content.timeoutMs?.let { setTimeoutAfter(it) }
                    contentIntent?.let { setContentIntent(it) }
                    // At adhan and iqamah the prayer screen lights up the phone, even when locked.
                    fullScreen?.let { setFullScreenIntent(it, true) }
                    // Saying you're going stops the nudges for this prayer (nothing is recorded).
                    if (stage in setOf(Stage.SOON, Stage.ADHAN, Stage.REMINDER, Stage.LAST_CHANCE, Stage.PICKED_UP) && adhanAt > 0 &&
                        !SalahFlow.responded(context, adhanAt) &&
                        // The Fajr walk can't be skipped from the card.
                        !(stage == Stage.ADHAN && prayer == "Fajr" && SalahFlow.fajrWalk(context))) {
                        addAction(R.drawable.ic_stat_prayer, tr("I'm going to pray"), PrayerReminderReceiver.goingIntent(context, prayer, adhanAt,
                            // Two stages use iqamahAt for something else.
                            if (stage == Stage.LAST_CHANCE || stage == Stage.PICKED_UP) 0L else iqamahAt))
                    }
                    // Swiping the card away stops its vibration.
                    setDeleteIntent(PendingIntent.getBroadcast(
                        context, id + 60, Intent(context, StopVibrationReceiver::class.java),
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                    ))
                }
        }

        val notification = builder()
            // Some OEM lock screens use the public version even when the
            // notification itself is public; make it identical so nothing is redacted.
            .setPublicVersion(builder().build())
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        Stage.values().filter { it != stage }.forEach { runCatching { nm.cancel(stageId(prayer, it)) } }
        runCatching { nm.notify(id, notification) }
    }

    /** One card layout filled with the stage's text and a live, system-drawn countdown. */
    private fun cardViews(context: Context, layout: Int, content: Content): android.widget.RemoteViews {
        val now = System.currentTimeMillis()
        val rv = android.widget.RemoteViews(context.packageName, layout)
        rv.setTextViewText(R.id.prayer_title, content.title)
        rv.setTextViewText(R.id.prayer_body, content.body)
        if (content.countdownTo > now) {
            val base = android.os.SystemClock.elapsedRealtime() + (content.countdownTo - now)
            rv.setChronometer(R.id.prayer_count, base, null, true)
            rv.setChronometerCountDown(R.id.prayer_count, true)
            rv.setViewVisibility(R.id.prayer_count, android.view.View.VISIBLE)
            rv.setViewVisibility(R.id.prayer_now, android.view.View.GONE)
        } else {
            rv.setViewVisibility(R.id.prayer_count, android.view.View.GONE)
            rv.setTextViewText(R.id.prayer_now, tr("Now"))
            rv.setViewVisibility(R.id.prayer_now, android.view.View.VISIBLE)
        }
        return rv
    }

    data class Content(
        val title: String,
        val body: String,
        val subText: String,
        /** Epoch millis the system chronometer counts down to, or 0 for none. */
        val countdownTo: Long,
        val timeoutMs: Long?
    )

    /** Pure text/timing logic, kept separate so it can be unit-tested without Android. */
    internal fun describe(
        context: Context?,
        prayer: String,
        stage: Stage,
        adhanAt: Long,
        iqamahAt: Long,
        now: Long
    ): Content {
        val fmt: (Long) -> String = { t ->
            if (context != null) Fmt.time(context, t)
            else java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(java.util.Date(t))
        }
        val minutesTo = { t: Long -> ((t - now + 59_999L) / 60_000L).coerceAtLeast(0L) }
        val fiveMin = 5 * 60_000L

        return when (stage) {
            Stage.SOON -> Content(
                title = if (adhanAt > 0) tr("{0} in {1} min", prayer, minutesTo(adhanAt)) else tr("{0} is approaching", prayer),
                body = buildString {
                    append(tr("Time to make wudu."))
                    if (iqamahAt > 0) append(tr(" Iqamah at {0}.", fmt(iqamahAt)))
                },
                subText = tr("Prayer approaching"),
                countdownTo = adhanAt.takeIf { it > now } ?: 0L,
                timeoutMs = if (adhanAt > now) adhanAt - now + 60_000L else fiveMin
            )

            Stage.ADHAN -> Content(
                title = tr("{0} · Adhan", prayer),
                body = if (iqamahAt > now) tr("Iqamah at {0}.", fmt(iqamahAt))
                else tr("Time to pray."),
                subText = tr("Prayer time"),
                countdownTo = iqamahAt.takeIf { it > now } ?: 0L,
                timeoutMs = if (iqamahAt > now) iqamahAt - now + fiveMin else fiveMin
            )

            Stage.REMINDER -> Content(
                title = if (iqamahAt > now) tr("{0} · Iqamah in {1} min", prayer, minutesTo(iqamahAt))
                else tr("{0} · Iqamah approaching", prayer),
                body = tr("Time to go."),
                subText = tr("Prayer time"),
                countdownTo = iqamahAt.takeIf { it > now } ?: 0L,
                timeoutMs = if (iqamahAt > now) iqamahAt - now + fiveMin else fiveMin
            )

            Stage.IQAMAH -> Content(
                title = tr("{0} · Iqamah now", prayer),
                body = tr("Stand for prayer."),
                subText = tr("Prayer time"),
                countdownTo = 0L,
                timeoutMs = 2 * fiveMin
            )

            // For LAST_CHANCE, [iqamahAt] carries the moment the prayer's time ends.
            Stage.LAST_CHANCE -> Content(
                title = tr("{0} is ending", prayer),
                body = if (iqamahAt > now) tr("Until {0}. Pray now.", fmt(iqamahAt)) else tr("Pray now."),
                subText = tr("Last chance"),
                countdownTo = iqamahAt.takeIf { it > now } ?: 0L,
                timeoutMs = if (iqamahAt > now) iqamahAt - now else fiveMin
            )

            // For PICKED_UP, [iqamahAt] carries when the prayer window closes.
            Stage.PICKED_UP -> Content(
                title = tr("It's time for {0}", prayer),
                body = tr("Put the phone down and pray."),
                subText = tr("Prayer time"),
                countdownTo = 0L,
                timeoutMs = 5 * 60_000L
            )

            Stage.MISSED -> Content(
                title = tr("The time for {0} has passed", prayer),
                body = tr("What happened?"),
                subText = tr("Missed"),
                countdownTo = 0L,
                timeoutMs = null
            )

            Stage.TAHAJJUD -> Content(
                title = tr("Tahajjud"),
                body = tr("Time to get up."),
                subText = tr("Night prayer"),
                countdownTo = 0L,
                timeoutMs = 30 * 60_000L
            )

            Stage.JUMUAH -> Content(
                title = if (adhanAt > now) tr("Jumu'ah in {0}", untilWords(adhanAt - now)) else tr("Jumu'ah"),
                body = buildString {
                    append(tr("Go early."))
                    if (iqamahAt > 0) append(tr(" Salah at {0}.", fmt(iqamahAt)))
                },
                subText = tr("Friday"),
                countdownTo = adhanAt.takeIf { it > now } ?: 0L,
                timeoutMs = if (adhanAt > now) adhanAt - now + 60_000L else fiveMin
            )

            Stage.TEST -> Content(
                title = tr("Test alert"),
                body = tr("Your prayer alerts work."),
                subText = tr("Test"),
                countdownTo = now + 60_000L,
                timeoutMs = fiveMin
            )
        }
    }

    /** Pure: "1 h 5 min" / "45 min". */
    internal fun untilWords(ms: Long): String {
        val mins = ((ms + 59_999L) / 60_000L).coerceAtLeast(0L)
        return if (mins >= 60) tr("{0} h", mins / 60) + (if (mins % 60 > 0) tr(" {0} min", mins % 60) else "") else tr("{0} min", mins)
    }
}
