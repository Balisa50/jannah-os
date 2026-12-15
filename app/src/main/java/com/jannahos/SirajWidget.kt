package com.jannahos

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.jannahos.ui.screens.countdownText
import com.jannahos.ui.screens.currentPrayerKey
import com.jannahos.ui.theme.PrayerTone
import java.util.Calendar

/**
 * The home-screen widget: the current prayer (coloured like Today), time to the next one,
 * and three actions. Pray now toggles prayer mode without opening SIRAJ.
 *
 * It refreshes once a minute with a non-waking alarm, so it costs nothing while the
 * screen is off and is current again as soon as the phone wakes.
 */
class SirajWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { manager.updateAppWidget(it, build(context)) }
        scheduleTick(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TICK) refreshAll(context)
    }

    override fun onDisabled(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(tickIntent(context))
    }

    companion object {
        private const val ACTION_TICK = "app.siraj.WIDGET_TICK"
        private val ORDER = listOf("fajr", "dhuhr", "asr", "maghrib", "isha")

        /** Redraws every placed widget; cheap no-op when none are placed. */
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = runCatching { manager.getAppWidgetIds(ComponentName(context, SirajWidget::class.java)) }
                .getOrNull() ?: return
            if (ids.isEmpty()) return
            val views = build(context)
            ids.forEach { manager.updateAppWidget(it, views) }
            scheduleTick(context)
        }

        internal fun build(context: Context): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_siraj)
            val now = SirajClock.now()
            val times = runCatching { SalahScheduler.todayTimes(context, Settings.lat(context), Settings.lon(context)) }
                .getOrDefault(emptyMap())

            if (times.isEmpty()) {
                views.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.widget_bg_isha)
                views.setTextViewText(R.id.widget_prayer, "SIRAJ")
                views.setTextViewText(R.id.widget_countdown, "–")
                views.setTextViewText(R.id.widget_until, context.getString(R.string.widget_set_city))
                views.setTextViewText(R.id.widget_arabic, "سِرَاج")
            } else {
                val current = currentPrayerKey(times, now)
                val tone = PrayerTone.of(current)
                val nextKey = ORDER.firstOrNull { (times[it] ?: 0L) > now }
                val nextAt = nextKey?.let { times[it] } ?: runCatching {
                    val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
                    SalahScheduler.timesForDate(context, Settings.lat(context), Settings.lon(context), c)["fajr"]
                }.getOrNull()
                val clock = android.text.format.DateFormat.getTimeFormat(context)

                views.setInt(R.id.widget_root, "setBackgroundResource", background(tone))
                views.setTextViewText(R.id.widget_prayer, tr(SalahTracker.label(current)).uppercase())
                views.setTextViewText(R.id.widget_arabic, PrayerTone.arabicName[tone] ?: "")
                if (nextAt != null) {
                    views.setTextViewText(R.id.widget_countdown, countdownText(nextAt, now))
                    views.setTextViewText(
                        R.id.widget_until,
                        tr("until {0} · {1}", SalahTracker.label(nextKey ?: "fajr"), clock.format(java.util.Date(nextAt)))
                    )
                } else {
                    views.setTextViewText(R.id.widget_countdown, "–")
                    views.setTextViewText(R.id.widget_until, "")
                }
            }


            // Prayer times only: the old Pray now / Note / Qibla buttons are hidden.
            for (id in intArrayOf(R.id.widget_pray, R.id.widget_note, R.id.widget_qibla)) views.setViewVisibility(id, android.view.View.GONE)
            views.setOnClickPendingIntent(R.id.widget_body, shortcut(context, 4) { })
            return views
        }

        private fun background(tone: PrayerTone) = when (tone) {
            PrayerTone.Fajr -> R.drawable.widget_bg_fajr
            PrayerTone.Dhuhr -> R.drawable.widget_bg_dhuhr
            PrayerTone.Asr -> R.drawable.widget_bg_asr
            PrayerTone.Maghrib -> R.drawable.widget_bg_maghrib
            PrayerTone.Isha -> R.drawable.widget_bg_isha
        }

        private fun shortcut(context: Context, code: Int, extras: Intent.() -> Unit): PendingIntent {
            val intent = Intent(context, MainActivity::class.java)
                .setAction("app.siraj.SHORTCUT")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .apply(extras)
            return PendingIntent.getActivity(
                context, 4100 + code, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun tickIntent(context: Context): PendingIntent =
            PendingIntent.getBroadcast(
                context, 4199,
                Intent(context, SirajWidget::class.java).setAction(ACTION_TICK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

        /** Next minute boundary, non-waking, with a small window so Android can batch it. */
        private fun scheduleTick(context: Context) {
            val am = context.getSystemService(AlarmManager::class.java) ?: return
            val now = System.currentTimeMillis()
            val nextMinute = (now / 60_000L + 1) * 60_000L
            runCatching { am.setWindow(AlarmManager.RTC, nextMinute, 5_000L, tickIntent(context)) }
        }
    }
}
