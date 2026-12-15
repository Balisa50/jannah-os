package com.jannahos.ui.screens

import com.jannahos.tr
import com.jannahos.R
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.ColumnScope
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.layout.Layout
import androidx.compose.foundation.layout.offset
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.jannahos.HijriDate
import com.jannahos.SalahScheduler
import com.jannahos.SalahTracker
import com.jannahos.Settings
import com.jannahos.SettingsActivity
import com.jannahos.siraj.prayer.PrayerProfile
import com.jannahos.ui.theme.Barlow
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahType
import com.jannahos.ui.theme.PrayerTone
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val prayerOrder = listOf("fajr", "dhuhr", "asr", "maghrib", "isha")
private val AmiriQuran = FontFamily(Font(R.font.amiri_quran))

/** Pure: "1h 05m" / "12 min" / "now". */
internal fun untilText(target: Long, now: Long): String {
    val mins = ((target - now) / 60_000L).coerceAtLeast(0L)
    return when {
        mins >= 60 -> "${mins / 60}h ${"%02d".format(mins % 60)}m"
        mins >= 1 -> tr("{0} min", mins)
        else -> "now"
    }
}

/** Pure: the hero countdown, "1:28" (hours:minutes), rounded up so it never reads 0:00 early. */
internal fun countdownText(target: Long, now: Long): String {
    val mins = ((target - now + 59_999L) / 60_000L).coerceAtLeast(0L)
    return "${mins / 60}:${"%02d".format(mins % 60)}"
}

/** Pure: the prayer whose time we are in. Before Fajr it is still the night of Isha. */
internal fun currentPrayerKey(times: Map<String, Long>, now: Long): String =
    prayerOrder.lastOrNull { (times[it] ?: Long.MAX_VALUE) <= now } ?: "isha"

/**
 * Today: the app breathes with the day. The canvas takes the colour of the current
 * prayer; one word (the prayer), one number (time to the next one, or your masjid's
 * iqamah), the shape of the day, and four things to do. No cards, no scores.
 */
@Composable
fun HomeScreen(onOpenSettings: () -> Unit) {
    val ctx = LocalContext.current
    var now by remember { mutableLongStateOf(com.jannahos.SirajClock.now()) }
    var refresh by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            now = com.jannahos.SirajClock.now()
        }
    }
    LifecycleResumeEffect(Unit) {
        now = com.jannahos.SirajClock.now()
        refresh++
        onPauseOrDispose { }
    }

    val dayKey = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(now))
    val times = remember(dayKey, refresh) {
        runCatching { SalahScheduler.todayTimes(ctx, Settings.lat(ctx), Settings.lon(ctx)) }.getOrDefault(emptyMap())
    }
    val tomorrowFajr = remember(dayKey, refresh) {
        runCatching {
            val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
            SalahScheduler.timesForDate(ctx, Settings.lat(ctx), Settings.lon(ctx), c)["fajr"]
        }.getOrNull()
    }
    val hijri = remember(dayKey) { runCatching { HijriDate.today() }.getOrDefault("") }
    val clock = remember { android.text.format.DateFormat.getTimeFormat(ctx) }

    val currentKey = currentPrayerKey(times, now)
    val tone = PrayerTone.of(currentKey)
    val nextKey = prayerOrder.firstOrNull { (times[it] ?: 0L) > now }
    val nextLabel = nextKey?.let { SalahTracker.label(it) } ?: tr("Fajr")
    val nextAt = nextKey?.let { times[it] } ?: tomorrowFajr

    // Iqamah is the hero only when the user entered their masjid's time and it is still ahead.
    val adhan = times[currentKey]
    val iqamahAt = remember(currentKey, adhan, refresh) {
        if (adhan == null || !PrayerProfile.hasIqamahRule(ctx, currentKey)) null
        else PrayerProfile.iqamahAt(ctx, currentKey, adhan, PrayerProfile.dayOf(adhan))
    }
    val showIqamah = iqamahAt != null && adhan != null && now >= adhan && now < iqamahAt
    val adhanJustCalled = adhan != null && now >= adhan && now - adhan < 15 * 60_000L

    val city = remember(refresh) { runCatching { com.jannahos.CityStore.name(ctx) }.getOrDefault("") }
    Box(Modifier.fillMaxSize().background(JannahColors.Cream)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val greg = SimpleDateFormat("EEEE d MMMM", Locale.getDefault()).format(Date(now))
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (hijri.isNotBlank()) "$greg \u00B7 $hijri" else greg,
                    style = JannahType.caption, color = JannahColors.Muted, modifier = Modifier.weight(1f)
                )
                androidx.compose.material3.IconButton(onClick = onOpenSettings) {
                    androidx.compose.material3.Icon(Icons.Default.Settings, contentDescription = tr("Settings"), tint = JannahColors.Muted)
                }
            }

            if (times.isEmpty()) {
                TodayCard {
                    Text(tr("Set your city"), style = JannahType.title, color = JannahColors.Ink)
                    Spacer(Modifier.height(6.dp))
                    Text(tr("SIRAJ works out prayer times on your phone. It needs your city once."),
                        style = JannahType.body, color = JannahColors.Muted)
                    Spacer(Modifier.height(16.dp))
                    PrimaryPill(tr("Set city")) { ctx.startActivity(Intent(ctx, SettingsActivity::class.java)) }
                }
                return@Column
            }

            // If something could stop the alerts, say so here; one tap goes to the fix.
            val problems = remember(refresh) { com.jannahos.HealthCheck.problems(ctx) }
            if (problems > 0) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(JannahColors.OrangeSoft)
                        .clickable(onClick = onOpenSettings).padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (problems == 1) tr("1 setting could stop your prayer alerts") else tr("{0} settings could stop your prayer alerts", problems),
                        style = JannahType.body, color = JannahColors.Ink, modifier = Modifier.weight(1f))
                    Text(tr("Fix"), style = JannahType.button, color = JannahColors.Orange)
                }
            }

            // The one thing that matters: the next prayer and how long until it.
            TodayCard {
                Text(
                    if (city.isNotBlank()) tr("Next prayer \u00B7 {0}", city) else tr("Next prayer"),
                    style = JannahType.caption, color = JannahColors.Muted
                )
                Spacer(Modifier.height(6.dp))
                val headKey = if (showIqamah) currentKey else (nextKey ?: "fajr")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        tr(SalahTracker.label(headKey)) + if (showIqamah) tr(" \u00B7 iqamah") else "",
                        style = JannahType.title, color = JannahColors.Ink, modifier = Modifier.weight(1f)
                    )
                    Text(
                        PrayerTone.arabicName[PrayerTone.of(headKey)] ?: "",
                        fontFamily = AmiriQuran, fontSize = 26.sp, color = JannahColors.Orange
                    )
                }
                val target = if (showIqamah) iqamahAt else nextAt
                Text(
                    if (target != null) com.jannahos.SalahClock.hms(target - now) else "\u2013",
                    fontFamily = Barlow, fontSize = 58.sp, lineHeight = 66.sp, fontWeight = FontWeight.Light,
                    color = JannahColors.Ink,
                    modifier = Modifier.semantics {
                        contentDescription = if (target != null) tr("{0} in {1}", SalahTracker.label(headKey), untilText(target, now)) else ""
                    }
                )
                val detail = when {
                    showIqamah -> "Iqamah at your masjid \u00B7 ${clock.format(Date(iqamahAt!!))}"
                    nextAt != null -> {
                        val key = nextKey ?: "fajr"
                        val iq = if (nextKey != null && PrayerProfile.hasIqamahRule(ctx, key))
                            PrayerProfile.iqamahAt(ctx, key, nextAt, PrayerProfile.dayOf(nextAt)) else null
                        "Adhan ${clock.format(Date(nextAt))}" + (iq?.let { " \u00B7 Iqamah ${clock.format(Date(it))}" } ?: "")
                    }
                    else -> ""
                }
                if (detail.isNotBlank()) Text(detail, style = JannahType.body, color = JannahColors.Muted)
                val from = adhan?.takeIf { it <= now }
                val to = if (showIqamah) iqamahAt else nextAt
                if (from != null && to != null && to > from) {
                    val fraction = ((now - from).toFloat() / (to - from)).coerceIn(0f, 1f)
                    Spacer(Modifier.height(14.dp))
                    Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)).background(JannahColors.Border)) {
                        Box(Modifier.fillMaxWidth(fraction).height(5.dp).clip(RoundedCornerShape(50)).background(JannahColors.Orange))
                    }
                }
            }

            // The prayer they've found hardest lately, said gently, with what SIRAJ is doing about it.
            val weak = remember(refresh) { com.jannahos.PrayerLog.weakPrayer(ctx) }
            if (weak != null) {
                Text(tr("{0} has been the hardest this month. SIRAJ reminds you earlier and louder for it.", SalahTracker.label(weak)),
                    style = JannahType.bodySmall, color = JannahColors.Muted, modifier = Modifier.padding(horizontal = 4.dp))
            }

            // The day at a glance.
            TodayCard(padding = 6.dp) {
                prayerOrder.forEachIndexed { i, key ->
                    val isNow = key == currentKey
                    val past = (times[key] ?: Long.MAX_VALUE) <= now && !isNow
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(if (isNow) JannahColors.OrangeSoft else androidx.compose.ui.graphics.Color.Transparent)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val color = when { isNow -> JannahColors.Orange; past -> JannahColors.Faint; else -> JannahColors.Ink }
                        Text(tr(SalahTracker.label(key)),
                            style = JannahType.body.copy(fontWeight = if (isNow) FontWeight.SemiBold else FontWeight.Normal),
                            color = color, modifier = Modifier.weight(1f))
                        Text(times[key]?.let { clock.format(Date(it)) } ?: "\u2013",
                            style = JannahType.body.copy(fontWeight = if (isNow) FontWeight.SemiBold else FontWeight.Normal),
                            color = color)
                    }
                    if (i < prayerOrder.lastIndex) HorizontalDivider(color = JannahColors.Divider, modifier = Modifier.padding(horizontal = 14.dp))
                }
            }

            Spacer(Modifier.height(22.dp))
        }
    }
}

@Composable
private fun TodayCard(padding: Dp = 18.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(JannahColors.Card)
            .border(1.dp, JannahColors.Border, RoundedCornerShape(22.dp)).padding(padding),
        content = content
    )
}

@Composable
private fun PrimaryPill(label: String, onClick: () -> Unit) {
    Text(label, style = JannahType.button, color = JannahColors.OnOrange,
        modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(JannahColors.Orange).clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp))
}

/** A faint eight-point star lattice over the canvas, 7% white. */
@Composable
internal fun GirihPattern(modifier: Modifier = Modifier, alpha: Float = 0.07f) {
    Canvas(modifier) {
        val tile = 90.dp.toPx()
        val stroke = Stroke(width = 1.2f)
        val color = Color.White.copy(alpha = alpha)
        var y = 0f
        while (y < size.height) {
            var x = 0f
            while (x < size.width) {
                val c = Offset(x + tile / 2, y + tile / 2)
                val r = tile * 0.45f
                val k = tile * 0.12f
                val star = Path().apply {
                    moveTo(c.x, c.y - r); lineTo(c.x + k, c.y - k); lineTo(c.x + r, c.y); lineTo(c.x + k, c.y + k)
                    lineTo(c.x, c.y + r); lineTo(c.x - k, c.y + k); lineTo(c.x - r, c.y); lineTo(c.x - k, c.y - k); close()
                }
                drawPath(star, color, style = stroke)
                val d = tile * 0.33f
                val diamond = Path().apply {
                    moveTo(c.x, c.y - d); lineTo(c.x + d, c.y); lineTo(c.x, c.y + d); lineTo(c.x - d, c.y); close()
                }
                drawPath(diamond, color, style = stroke)
                x += tile
            }
            y += tile
        }
    }
}
