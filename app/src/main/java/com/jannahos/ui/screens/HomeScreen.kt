package com.jannahos.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jannahos.CityStore
import com.jannahos.Fmt
import com.jannahos.HealthCheck
import com.jannahos.HijriDate
import com.jannahos.Lang
import com.jannahos.PrayerLog
import com.jannahos.PrayerWindow
import com.jannahos.Reward
import com.jannahos.R
import com.jannahos.SalahClock
import com.jannahos.SalahScheduler
import com.jannahos.SalahTracker
import com.jannahos.Settings
import com.jannahos.SirajClock
import com.jannahos.siraj.prayer.PrayerProfile
import com.jannahos.tr
import com.jannahos.ui.Route
import com.jannahos.ui.kit.Kit
import com.jannahos.ui.kit.PrimaryButton
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahType
import com.jannahos.ui.theme.PrayerTone
import kotlinx.coroutines.delay
import java.util.Calendar

private val prayerOrder = listOf("fajr", "dhuhr", "asr", "maghrib", "isha")
private val AmiriQuran = FontFamily(Font(R.font.amiri_quran))

/** Pure: "1h 05m" / "12 min" / "now". */
internal fun untilText(target: Long, now: Long): String {
    val mins = ((target - now) / 60_000L).coerceAtLeast(0L)
    return when {
        mins >= 60 -> tr("{0}h {1}m", mins / 60, "%02d".format(mins % 60))
        mins >= 1 -> tr("{0} min", mins)
        else -> tr("now")
    }
}

/** Pure: the widget countdown, "1:28" (hours:minutes), rounded up so it never reads 0:00 early. */
internal fun countdownText(target: Long, now: Long): String {
    val mins = ((target - now + 59_999L) / 60_000L).coerceAtLeast(0L)
    return "${mins / 60}:${"%02d".format(mins % 60)}"
}

/** Pure: the prayer whose time we are in. Before Fajr it is still the night of Isha. */
internal fun currentPrayerKey(times: Map<String, Long>, now: Long): String =
    prayerOrder.lastOrNull { (times[it] ?: Long.MAX_VALUE) <= now } ?: "isha"

/** What the big card shows. It only changes when a prayer or iqamah comes in, not every second. */
private data class Head(val current: String, val key: String, val iqamah: Boolean, val from: Long?, val target: Long?)

@Composable
private fun rememberNow(): State<Long> {
    val now = remember { mutableLongStateOf(SirajClock.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            // Tick on the second, so the countdown moves evenly.
            delay(1_000L - System.currentTimeMillis() % 1_000L)
            now.longValue = SirajClock.now()
        }
    }
    return now
}

/** Today: the next prayer, how long until it, and the day's times. */
@Composable
fun HomeScreen(go: (Route) -> Unit) {
    val ctx = LocalContext.current
    val now = rememberNow()
    val resumes = rememberResumes()
    var fixed by remember { mutableIntStateOf(0) }

    val day by remember { derivedStateOf { Calendar.getInstance().apply { timeInMillis = now.value }.get(Calendar.DAY_OF_YEAR) } }
    val times = remember(day, resumes) {
        runCatching { SalahScheduler.todayTimes(ctx, Settings.lat(ctx), Settings.lon(ctx)) }.getOrDefault(emptyMap())
    }
    val tomorrowFajr = remember(day, resumes) {
        runCatching {
            SalahScheduler.timesForDate(ctx, Settings.lat(ctx), Settings.lon(ctx), Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) })["fajr"]
        }.getOrNull()
    }
    val head by remember(times, tomorrowFajr) {
        derivedStateOf {
            val t = now.value
            val current = currentPrayerKey(times, t)
            val adhan = times[current]?.takeIf { it <= t }
            // Iqamah leads only when the person entered their masjid's time and it is still ahead.
            val iqamah = adhan?.takeIf { PrayerProfile.hasIqamahRule(ctx, current) }
                ?.let { PrayerProfile.iqamahAt(ctx, current, it, PrayerProfile.dayOf(it)) }?.takeIf { it > t }
            val next = prayerOrder.firstOrNull { (times[it] ?: 0L) > t }
            if (iqamah != null) Head(current, current, true, adhan, iqamah)
            else Head(current, next ?: "fajr", false, adhan, next?.let { times[it] } ?: tomorrowFajr)
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Kit.Gutter)) {
        Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(remember(day, Lang.current) { Fmt.day(now.value) }, style = JannahType.bodySmall, color = JannahColors.Ink)
                Text(remember(day, Lang.current) { runCatching { HijriDate.today() }.getOrDefault("") }, style = JannahType.caption, color = JannahColors.Muted)
            }
            IconButton(onClick = { go(Route.SETTINGS) }) {
                Icon(Icons.Default.Settings, contentDescription = tr("Settings"), tint = JannahColors.Muted)
            }
        }
        Spacer(Modifier.height(8.dp))

        if (times.isEmpty()) {
            Card {
                Text(tr("Set your city"), style = JannahType.title, color = JannahColors.Ink)
                Spacer(Modifier.height(18.dp))
                PrimaryButton(tr("Choose city")) { go(Route.CITY) }
            }
            return@Column
        }

        NextPrayer(head, now)
        Spacer(Modifier.height(14.dp))
        // While a prayer window is open there is always a way to end it, whatever else is switched on.
        val open by remember(resumes, fixed) { derivedStateOf { PrayerWindow.current(ctx, now.value) != null } }
        AnimatedVisibility(open, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            PrimaryButton(tr("I prayed"), Modifier.padding(bottom = 14.dp)) { PrayerWindow.prayed(ctx); fixed++ }
        }
        Gift(resumes + fixed)
        Problems(remember(resumes, fixed, Lang.current) { HealthCheck.items(ctx).filter { !it.ok } }, go) { fixed++ }

        Card(padding = 8.dp) {
            prayerOrder.forEach { key ->
                // Before Fajr, Isha belongs to last night, so nothing in today's list is current yet.
                val isNow = key == head.current && head.from != null
                val past = head.from != null && prayerOrder.indexOf(key) < prayerOrder.indexOf(head.current)
                val color = when { isNow -> JannahColors.Orange; past -> JannahColors.Faint; else -> JannahColors.Ink }
                val style = JannahType.body.copy(fontWeight = if (isNow) FontWeight.SemiBold else FontWeight.Normal)
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (isNow) JannahColors.OrangeSoft else Color.Transparent)
                    .padding(horizontal = 14.dp, vertical = 14.dp)) {
                    Text(tr(SalahTracker.label(key)), style = style, color = color, modifier = Modifier.weight(1f))
                    Text(times[key]?.let { Fmt.time(ctx, it) } ?: "\u2013", style = style, color = color)
                }
            }
        }
        val weak = remember(resumes) { PrayerLog.weakPrayer(ctx) }
        if (weak != null) Text(tr("Hardest this month: {0}", SalahTracker.label(weak)), style = JannahType.caption, color = JannahColors.Muted,
            modifier = Modifier.padding(start = 16.dp, top = 14.dp))
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun NextPrayer(head: Head, now: State<Long>) {
    val ctx = LocalContext.current
    Card {
        Text(CityStore.name(ctx), style = JannahType.caption, color = JannahColors.Muted)
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (head.iqamah) tr("{0} iqamah", SalahTracker.label(head.key)) else tr(SalahTracker.label(head.key)),
                style = JannahType.title, color = JannahColors.Ink, modifier = Modifier.weight(1f))
            // In Arabic the title already says it.
            if (!Lang.rtl) Text(PrayerTone.arabicName[PrayerTone.of(head.key)].orEmpty(), fontFamily = AmiriQuran, fontSize = 24.sp, color = JannahColors.Orange)
        }
        Countdown(head, now)
        if (head.target != null) {
            val iqamah = if (!head.iqamah && PrayerProfile.hasIqamahRule(ctx, head.key))
                PrayerProfile.iqamahAt(ctx, head.key, head.target, PrayerProfile.dayOf(head.target)) else null
            Text(Fmt.time(ctx, head.target) + (iqamah?.let { " \u00B7 " + tr("Iqamah {0}", Fmt.time(ctx, it)) } ?: ""),
                style = JannahType.bodySmall, color = JannahColors.Muted)
        }
        if (head.from != null && head.target != null && head.target > head.from) {
            Spacer(Modifier.height(16.dp))
            // Drawn, not laid out, so a second passing costs one tiny redraw.
            Box(Modifier.fillMaxWidth().height(5.dp).drawBehind {
                val r = CornerRadius(size.height / 2)
                val done = ((now.value - head.from).toFloat() / (head.target - head.from)).coerceIn(0f, 1f) * size.width
                drawRoundRect(JannahColors.Border, cornerRadius = r)
                drawRoundRect(JannahColors.Orange, topLeft = Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - done else 0f, 0f),
                    size = Size(done, size.height), cornerRadius = r)
            })
        }
    }
}

/** The only text that changes every second. */
@Composable
private fun Countdown(head: Head, now: State<Long>) {
    val target = head.target
    val spoken = if (target != null) tr("{0} in {1}", SalahTracker.label(head.key), untilText(target, now.value)) else ""
    Text(
        if (target != null) SalahClock.hms(target - now.value) else "\u2013",
        style = JannahType.hero, fontSize = 58.sp, lineHeight = 72.sp, letterSpacing = (-1).sp, maxLines = 1, color = JannahColors.Ink,
        modifier = Modifier.clearAndSetSemantics { contentDescription = spoken }
    )
}

/** A verse that sometimes comes after a prayer. Only the person sees it; a tap puts it away. */
@Composable
private fun Gift(refresh: Int) {
    val ctx = LocalContext.current
    var shown by remember(refresh) { mutableStateOf(Reward.current(ctx) != null) }
    val verse = remember(refresh) { Reward.current(ctx) }
    AnimatedVisibility(shown && verse != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
        if (verse != null) Column(Modifier.padding(bottom = 14.dp).fillMaxWidth().clip(Kit.Card).background(JannahColors.OrangeSoft)
            .clickable(onClickLabel = tr("Close")) { Reward.dismiss(ctx); shown = false }.padding(20.dp)) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Text(verse.arabic, fontFamily = AmiriQuran, fontSize = 22.sp, lineHeight = 44.sp, color = JannahColors.Ink, modifier = Modifier.fillMaxWidth())
            }
            if (!Lang.rtl) {
                Spacer(Modifier.height(10.dp))
                Text(verse.english, style = JannahType.bodySmall, color = JannahColors.Body)
            }
            Spacer(Modifier.height(10.dp))
            Text(tr("Quran {0}", "${verse.surah}:${verse.ayah}"), style = JannahType.caption, color = JannahColors.Muted)
        }
    }
}

/** Names exactly what is wrong; tapping a line opens the screen that fixes it. */
@Composable
private fun Problems(items: List<HealthCheck.Item>, go: (Route) -> Unit, onChanged: () -> Unit) {
    val fix = rememberFixer(onCity = { go(Route.CITY) }, onChanged = onChanged)
    if (items.isEmpty()) return
    Column(Modifier.fillMaxWidth().clip(Kit.Card).background(JannahColors.Card)) {
        items.forEach { item ->
            Row(Modifier.fillMaxWidth().clickable { fix(item) }.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = JannahColors.Danger, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(14.dp))
                Text(item.problem, style = JannahType.bodySmall, color = JannahColors.Ink, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(12.dp))
                Text(tr("Fix"), style = JannahType.button, color = JannahColors.Orange)
            }
        }
    }
    Spacer(Modifier.height(14.dp))
}

@Composable
private fun Card(padding: Dp = 20.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(Kit.Card).background(JannahColors.Card).padding(padding), verticalArrangement = Arrangement.Top, content = content)
}
