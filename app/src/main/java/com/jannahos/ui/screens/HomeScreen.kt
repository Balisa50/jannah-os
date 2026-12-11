package com.jannahos.ui.screens

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import com.jannahos.QiblaActivity
import com.jannahos.QuranReaderPrefs
import com.jannahos.R
import com.jannahos.SalahScheduler
import com.jannahos.SalahTracker
import com.jannahos.Settings
import com.jannahos.SettingsActivity
import com.jannahos.siraj.layer.LayerSettings
import com.jannahos.siraj.layer.PrayNow
import com.jannahos.siraj.layer.PrayerWindows
import com.jannahos.siraj.layer.ProtectedWindow
import com.jannahos.siraj.layer.ShieldLedger
import com.jannahos.siraj.notes.SurahCatalog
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
        mins >= 1 -> "$mins min"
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
fun HomeScreen(onNavigate: (String) -> Unit) {
    val ctx = LocalContext.current
    var now by remember { mutableLongStateOf(com.jannahos.SirajClock.now()) }
    var refresh by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000)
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
    val window = remember(now, refresh) { runCatching { PrayerWindows.active(ctx, now) }.getOrNull() }
    val shieldOn = remember(refresh) { LayerSettings.shieldEnabled(ctx) }
    val held = remember(now, refresh) { runCatching { ShieldLedger.pending(ctx, now) }.getOrDefault(0) }
    var praying by remember(refresh, now) { mutableStateOf(PrayNow.isActive(ctx, now)) }
    val hijri = remember(dayKey) { runCatching { HijriDate.today() }.getOrDefault("") }
    val lastSurah = remember(refresh) { SurahCatalog.byNumber(QuranReaderPrefs.lastSurah(ctx)) }
    val clock = remember { android.text.format.DateFormat.getTimeFormat(ctx) }

    val currentKey = currentPrayerKey(times, now)
    val tone = PrayerTone.of(currentKey)
    val nextKey = prayerOrder.firstOrNull { (times[it] ?: 0L) > now }
    val nextLabel = nextKey?.let { SalahTracker.label(it) } ?: "Fajr"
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
            Text(
                if (hijri.isNotBlank()) "$greg \u00B7 $hijri" else greg,
                style = JannahType.caption, color = JannahColors.Muted,
                modifier = Modifier.padding(top = 22.dp)
            )

            if (times.isEmpty()) {
                TodayCard {
                    Text("Set your city", style = JannahType.title, color = JannahColors.Ink)
                    Spacer(Modifier.height(6.dp))
                    Text("SIRAJ works out prayer times on your phone. It needs your city once.",
                        style = JannahType.body, color = JannahColors.Muted)
                    Spacer(Modifier.height(16.dp))
                    PrimaryPill("Set city") { ctx.startActivity(Intent(ctx, SettingsActivity::class.java)) }
                }
                return@Column
            }

            // The one thing that matters: the next prayer and how long until it.
            TodayCard {
                Text(
                    if (city.isNotBlank()) "Next prayer \u00B7 $city" else "Next prayer",
                    style = JannahType.caption, color = JannahColors.Muted
                )
                Spacer(Modifier.height(6.dp))
                val headKey = if (showIqamah) currentKey else (nextKey ?: "fajr")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        SalahTracker.label(headKey) + if (showIqamah) " \u00B7 iqamah" else "",
                        style = JannahType.title, color = JannahColors.Ink, modifier = Modifier.weight(1f)
                    )
                    Text(
                        PrayerTone.arabicName[PrayerTone.of(headKey)] ?: "",
                        fontFamily = AmiriQuran, fontSize = 26.sp, color = JannahColors.Orange
                    )
                }
                val target = if (showIqamah) iqamahAt else nextAt
                Text(
                    if (target != null) countdownText(target, now) else "\u2013",
                    fontFamily = Barlow, fontSize = 64.sp, lineHeight = 70.sp, fontWeight = FontWeight.Light,
                    color = JannahColors.Ink,
                    modifier = Modifier.semantics {
                        contentDescription = if (target != null) "${SalahTracker.label(headKey)} in ${untilText(target, now)}" else ""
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

            if (shieldOn && (window != null || held > 0)) {
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(JannahColors.OrangeSoft)
                        .clickable { onNavigate("layer") }.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(JannahColors.Orange))
                    Spacer(Modifier.width(10.dp))
                    val waiting = when (held) { 0 -> "nothing waiting"; 1 -> "1 notification waiting"; else -> "$held notifications waiting" }
                    Text("Shield on \u00B7 $waiting", style = JannahType.bodySmall, color = JannahColors.Ink)
                }
            }

            // The day at a glance.
            TodayCard(padding = 6.dp) {
                prayerOrder.forEachIndexed { i, key ->
                    val isNow = key == currentKey && !(window?.kind == ProtectedWindow.Kind.NIGHT)
                    val past = (times[key] ?: Long.MAX_VALUE) <= now && !isNow
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(if (isNow) JannahColors.OrangeSoft else androidx.compose.ui.graphics.Color.Transparent)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val color = when { isNow -> JannahColors.Orange; past -> JannahColors.Faint; else -> JannahColors.Ink }
                        Text(SalahTracker.label(key) + if (isNow && praying) " \u00B7 praying" else "",
                            style = JannahType.body.copy(fontWeight = if (isNow) FontWeight.SemiBold else FontWeight.Normal),
                            color = color, modifier = Modifier.weight(1f))
                        Text(times[key]?.let { clock.format(Date(it)) } ?: "\u2013",
                            style = JannahType.body.copy(fontWeight = if (isNow) FontWeight.SemiBold else FontWeight.Normal),
                            color = color)
                    }
                    if (i < prayerOrder.lastIndex) HorizontalDivider(color = JannahColors.Divider, modifier = Modifier.padding(horizontal = 14.dp))
                }
            }

            Row(Modifier.fillMaxWidth().padding(bottom = 22.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                ActionTile(if (praying) Icons.Default.Check else Icons.Default.PlayArrow, if (praying) "I'm back" else "Pray now", strong = true) {
                    if (praying) PrayNow.stop(ctx) else { LayerSettings.setShieldEnabled(ctx, true); PrayNow.start(ctx) }
                    praying = PrayNow.isActive(ctx)
                    refresh++
                }
                ActionTile(Icons.Default.Edit, "Write") { onNavigate("notes") }
                ActionTile(painterResource(R.drawable.ic_tab_quran), "Quran") {
                    if (lastSurah != null) onNavigate("read/${lastSurah.number}/${QuranReaderPrefs.lastAyah(ctx).coerceAtLeast(1)}")
                    else onNavigate("quran")
                }
                ActionTile(Icons.Default.LocationOn, "Qibla") { ctx.startActivity(Intent(ctx, QiblaActivity::class.java)) }
            }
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

@Composable
private fun ActionTile(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, strong: Boolean = false, onClick: () -> Unit) =
    ActionTile(androidx.compose.ui.graphics.vector.rememberVectorPainter(icon), label, strong, onClick)

@Composable
private fun ActionTile(icon: androidx.compose.ui.graphics.painter.Painter, label: String, strong: Boolean = false, onClick: () -> Unit) {
    Column(
        Modifier.width(76.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(54.dp).clip(RoundedCornerShape(18.dp))
                .background(if (strong) JannahColors.Orange else JannahColors.OrangeSoft),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.material3.Icon(icon, contentDescription = null,
                tint = if (strong) JannahColors.OnOrange else JannahColors.Orange, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = JannahType.caption, color = JannahColors.Body)
    }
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
