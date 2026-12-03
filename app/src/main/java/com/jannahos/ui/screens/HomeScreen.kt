package com.jannahos.ui.screens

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

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }
        Box(Modifier.fillMaxSize().background(tone.brush(wPx, hPx)))
        GirihPattern(Modifier.fillMaxSize())

        Column(Modifier.fillMaxSize().padding(horizontal = 28.dp)) {
            val greg = SimpleDateFormat("EEEE d MMMM", Locale.getDefault()).format(Date(now))
            Text(
                if (hijri.isNotBlank()) "$greg · $hijri" else greg,
                style = JannahType.caption, color = Color.White.copy(alpha = 0.75f),
                modifier = Modifier.padding(top = 24.dp)
            )

            if (times.isEmpty()) {
                Spacer(Modifier.weight(1f))
                Text("Set your city", style = JannahType.display, color = Color.White)
                Spacer(Modifier.height(8.dp))
                Text("SIRAJ works out prayer times on your phone. It needs your location once.",
                    style = JannahType.body, color = Color.White.copy(alpha = 0.8f))
                Spacer(Modifier.height(20.dp))
                DockButton("Set city", filled = true) { ctx.startActivity(Intent(ctx, SettingsActivity::class.java)) }
                Spacer(Modifier.weight(1.4f))
                return@Column
            }

            Spacer(Modifier.weight(0.6f))
            Text(
                PrayerTone.arabicName[tone] ?: "",
                fontFamily = AmiriQuran, fontSize = 72.sp, lineHeight = 84.sp, color = Color.White,
                textAlign = TextAlign.End,
                // Amiri leaves ~0.06em of side bearing after the last letter; pull it onto the gutter.
                modifier = Modifier.fillMaxWidth().offset(x = emToDp(72.sp, 0.06f))
            )
            val englishLine = buildString {
                append(SalahTracker.label(currentKey))
                when {
                    praying -> append(" · praying")
                    window?.kind == ProtectedWindow.Kind.NIGHT -> append(" · night")
                    adhanJustCalled -> append(" · adhan now")
                }
            }
            Text(
                englishLine.uppercase(), style = JannahType.eyebrow.copy(fontSize = 14.sp, letterSpacing = 5.sp),
                color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.End,
                // Letter-spacing trails the last letter; shift so the final glyph meets the gutter.
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp).offset(x = emToDp(14.sp, 0.24f))
            )

            Spacer(Modifier.weight(0.7f))
            val hero: String
            val sub: String
            if (showIqamah) {
                hero = clock.format(Date(iqamahAt!!))
                sub = "iqamah at your masjid · in ${untilText(iqamahAt, now)}"
            } else if (nextAt != null) {
                hero = countdownText(nextAt, now)
                sub = "until $nextLabel · ${clock.format(Date(nextAt))}"
            } else {
                hero = "–"; sub = ""
            }
            Text(hero, style = JannahType.hero, color = Color.White,
                // Barlow Light's left bearing at 104sp sits ~4dp inside the gutter; align optically.
                modifier = Modifier.offset(x = emToDp(JannahType.hero.fontSize, -0.04f)).semantics { contentDescription = if (showIqamah) "Iqamah at $hero" else "$sub" })
            if (sub.isNotBlank()) Text(sub, style = JannahType.body.copy(fontSize = 18.sp), color = Color.White.copy(alpha = 0.85f))

            if (shieldOn && (window != null || held > 0)) {
                Spacer(Modifier.height(18.dp))
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.12f))
                        .clickable { onNavigate("layer") }.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(JannahColors.Success))
                    Spacer(Modifier.width(10.dp))
                    val waiting = when (held) { 0 -> "nothing waiting"; 1 -> "1 notification waiting"; else -> "$held notifications waiting" }
                    Text("Shield on · $waiting", style = JannahType.bodySmall, color = Color.White)
                }
            }

            Spacer(Modifier.weight(1f))
            DayLine(times, currentKey, now)
            Spacer(Modifier.height(26.dp))

            Row(Modifier.fillMaxWidth().padding(bottom = 22.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                DockButton(if (praying) "I'm\nback" else "Pray\nnow", filled = true) {
                    if (praying) PrayNow.stop(ctx) else { LayerSettings.setShieldEnabled(ctx, true); PrayNow.start(ctx) }
                    praying = PrayNow.isActive(ctx)
                    refresh++
                }
                DockButton("Write") { onNavigate("notes") }
                DockButton("Quran") {
                    if (lastSurah != null) onNavigate("read/${lastSurah.number}/${QuranReaderPrefs.lastAyah(ctx).coerceAtLeast(1)}")
                    else onNavigate("quran")
                }
                DockButton("Qibla") { ctx.startActivity(Intent(ctx, QiblaActivity::class.java)) }
            }
        }
    }
}

/** Converts a fraction of a font size into dp, for optical alignment that scales with text size. */
@Composable
private fun emToDp(fontSize: TextUnit, fraction: Float): Dp = with(LocalDensity.current) { (fontSize * fraction).toDp() }

/**
 * The five prayers on one line; the one we are in glows. The first and last dots sit on
 * the page gutters, like the first and last buttons below, and the line runs dot to dot.
 * Labels centre under their dot but never cross the gutters.
 */
@Composable
private fun DayLine(times: Map<String, Long>, currentKey: String, now: Long) {
    val dot = 16.dp
    Layout(
        modifier = Modifier.fillMaxWidth(),
        content = {
            Box(Modifier.background(Color.White.copy(alpha = 0.25f)))
            prayerOrder.forEach { key ->
                val isNow = key == currentKey
                val past = (times[key] ?: Long.MAX_VALUE) <= now
                Box(Modifier.size(dot), contentAlignment = Alignment.Center) {
                    if (isNow) Box(Modifier.size(dot).clip(CircleShape).background(Color.White.copy(alpha = 0.22f)))
                    Box(Modifier.size(if (isNow) 10.dp else 8.dp).clip(CircleShape)
                        .background(if (isNow) Color.White else Color.White.copy(alpha = if (past) 0.55f else 0.4f)))
                }
            }
            prayerOrder.forEach { key ->
                val isNow = key == currentKey
                Text(SalahTracker.label(key), style = JannahType.micro.copy(fontWeight = if (isNow) FontWeight.SemiBold else FontWeight.Normal),
                    color = Color.White.copy(alpha = if (isNow) 1f else 0.7f))
            }
        }
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val dotPx = dot.roundToPx()
        val gap = 8.dp.roundToPx()
        val span = (width - dotPx).coerceAtLeast(0)
        val line = measurables[0].measure(Constraints.fixed(span, 1.5.dp.roundToPx().coerceAtLeast(1)))
        val dots = measurables.subList(1, 6).map { it.measure(Constraints()) }
        val labels = measurables.subList(6, 11).map { it.measure(Constraints()) }
        val labelHeight = labels.maxOf { it.height }
        fun centerX(i: Int) = dotPx / 2 + span * i / 4
        layout(width, dotPx + gap + labelHeight) {
            line.place(dotPx / 2, (dotPx - line.height) / 2)
            dots.forEachIndexed { i, p -> p.place(centerX(i) - p.width / 2, 0) }
            labels.forEachIndexed { i, p ->
                p.place((centerX(i) - p.width / 2).coerceIn(0, (width - p.width).coerceAtLeast(0)), dotPx + gap)
            }
        }
    }
}

@Composable
private fun DockButton(label: String, filled: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.size(68.dp).clip(CircleShape)
            .background(if (filled) Color.White else Color.Transparent)
            .border(1.5.dp, if (filled) Color.White else Color.White.copy(alpha = 0.45f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontFamily = Barlow, fontSize = 13.sp, lineHeight = 15.sp, textAlign = TextAlign.Center,
            fontWeight = if (filled) FontWeight.SemiBold else FontWeight.Medium,
            color = if (filled) Color(0xFF140D0A) else Color.White)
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
