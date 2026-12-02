package com.jannahos.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.jannahos.DailyHadith
import com.jannahos.HijriDate
import com.jannahos.QuranReaderPrefs
import com.jannahos.SalahScheduler
import com.jannahos.SalahTracker
import com.jannahos.Settings
import com.jannahos.SettingsActivity
import com.jannahos.siraj.layer.LayerSettings
import com.jannahos.siraj.layer.PrayNow
import com.jannahos.siraj.layer.PrayerWindows
import com.jannahos.siraj.layer.ProtectedWindow
import com.jannahos.siraj.notes.SurahCatalog
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahType
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val prayerOrder = listOf("fajr", "dhuhr", "asr", "maghrib", "isha")

/** Pure: "1h 05m" / "12 min" / "now". */
internal fun untilText(target: Long, now: Long): String {
    val mins = ((target - now) / 60_000L).coerceAtLeast(0L)
    return when {
        mins >= 60 -> "${mins / 60}h ${"%02d".format(mins % 60)}m"
        mins >= 1 -> "$mins min"
        else -> "now"
    }
}

/**
 * Today: the home of SIRAJ. Next prayer, the shape of the day, one-tap actions,
 * and what the layer is doing. No scores, no streaks, nothing to scroll forever.
 */
@Composable
fun HomeScreen(onNavigate: (String) -> Unit) {
    val ctx = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var refresh by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(20_000)
            now = System.currentTimeMillis()
        }
    }
    LifecycleResumeEffect(Unit) {
        now = System.currentTimeMillis()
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
    val gateOn = remember(refresh) { LayerSettings.gateEnabled(ctx) }
    var praying by remember(refresh, now) { mutableStateOf(PrayNow.isActive(ctx, now)) }
    val hijri = remember(dayKey) { runCatching { HijriDate.today() }.getOrDefault("") }
    val hadith = remember(dayKey) { runCatching { DailyHadith.today() }.getOrNull() }
    val lastSurah = remember(refresh) { SurahCatalog.byNumber(QuranReaderPrefs.lastSurah(ctx)) }
    val clock = remember { android.text.format.DateFormat.getTimeFormat(ctx) }

    val nextKey = prayerOrder.firstOrNull { (times[it] ?: 0L) > now }
    val nextLabel = nextKey?.let { SalahTracker.label(it) } ?: "Fajr"
    val nextAt = nextKey?.let { times[it] } ?: tomorrowFajr

    Column(Modifier.fillMaxSize().background(JannahColors.Cream).verticalScroll(rememberScrollState())) {
        // Date line
        val greg = SimpleDateFormat("EEEE d MMMM", Locale.getDefault()).format(Date(now))
        Text(
            if (hijri.isNotBlank()) "$greg  ·  $hijri" else greg,
            style = JannahType.caption, color = JannahColors.Muted,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 28.dp)
        )

        if (times.isEmpty()) {
            Column(
                Modifier.padding(20.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(JannahColors.OrangeSoft)
                    .clickable { ctx.startActivity(Intent(ctx, SettingsActivity::class.java)) }.padding(22.dp)
            ) {
                Text("Set your city", fontFamily = FontFamily.Serif, fontSize = 24.sp, color = JannahColors.Ink)
                Text("SIRAJ calculates prayer times on your phone. It needs your location once.", style = JannahType.bodySmall, color = JannahColors.Body)
            }
        } else {
            // Hero: next prayer
            Column(
                Modifier.padding(horizontal = 20.dp, vertical = 14.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(JannahColors.Ink).padding(24.dp)
            ) {
                val w = window
                val status = if (w == null) "NEXT PRAYER" else when (w.kind) {
                    ProtectedWindow.Kind.SALAH -> "${w.prayer} time · window closes in ${untilText(w.end, now)}"
                    ProtectedWindow.Kind.MANUAL -> "In prayer · back in ${untilText(w.end, now)}"
                    ProtectedWindow.Kind.NIGHT -> "Night window · Fajr in ${untilText(w.end, now)}"
                }
                Text(status.uppercase(), style = JannahType.eyebrow, color = JannahColors.Orange)
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(nextLabel, fontFamily = FontFamily.Serif, fontSize = 46.sp, color = JannahColors.Cream)
                    Spacer(Modifier.weight(1f))
                    nextAt?.let { Text(clock.format(Date(it)), style = JannahType.title, color = JannahColors.Faint) }
                }
                nextAt?.let {
                    Text("in ${untilText(it, now)}", fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontSize = 22.sp, color = JannahColors.Orange)
                }
                Spacer(Modifier.height(22.dp))
                // The day's five prayers
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    prayerOrder.forEach { key ->
                        val t = times[key]
                        val isNext = key == nextKey
                        val past = t != null && t <= now
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(6.dp).clip(CircleShape).background(
                                when { isNext -> JannahColors.Orange; past -> JannahColors.Faint.copy(alpha = 0.5f); else -> JannahColors.Faint }
                            ))
                            Spacer(Modifier.height(8.dp))
                            Text(SalahTracker.label(key), style = JannahType.micro.copy(fontWeight = if (isNext) FontWeight.Bold else FontWeight.Normal),
                                color = if (isNext) JannahColors.Cream else JannahColors.Faint)
                            Text(t?.let { clock.format(Date(it)) } ?: "–", style = JannahType.micro,
                                color = if (past) JannahColors.Faint.copy(alpha = 0.6f) else JannahColors.Faint)
                        }
                    }
                }
            }
        }

        // One-tap actions
        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ActionTile(
                title = if (praying) "I'm back" else "Pray now",
                sub = if (praying) "End prayer mode" else "Hold notifications",
                accent = true, modifier = Modifier.weight(1f)
            ) {
                if (praying) PrayNow.stop(ctx) else { LayerSettings.setShieldEnabled(ctx, true); PrayNow.start(ctx) }
                praying = PrayNow.isActive(ctx)
                refresh++
            }
            ActionTile("Write", "Note with sources", modifier = Modifier.weight(1f)) { onNavigate("notes") }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ActionTile(
                title = lastSurah?.let { "Continue" } ?: "Read",
                sub = lastSurah?.name ?: "Open the Quran",
                modifier = Modifier.weight(1f)
            ) {
                if (lastSurah != null) onNavigate("read/${lastSurah.number}/${QuranReaderPrefs.lastAyah(ctx).coerceAtLeast(1)}")
                else onNavigate("quran")
            }
            ActionTile("Ask SIRAJ", "Speak or type", modifier = Modifier.weight(1f)) { onNavigate("siraj") }
        }

        // What the layer is doing
        Column(Modifier.padding(horizontal = 24.dp).padding(top = 28.dp)) {
            Text("THE LAYER", style = JannahType.eyebrow, color = JannahColors.OrangeDeep)
            Spacer(Modifier.height(6.dp))
            LayerLine("Salah Shield", shieldOn) { onNavigate("layer") }
            LayerLine("Intention Gate", gateOn) { onNavigate("layer") }
            Row(Modifier.fillMaxWidth().clickable { onNavigate("pray") }.padding(vertical = 12.dp)) {
                Text("Prayer times, Qibla & alerts", style = JannahType.body, color = JannahColors.Ink, modifier = Modifier.weight(1f))
                Text("→", style = JannahType.body, color = JannahColors.Muted)
            }
        }

        hadith?.let { h ->
            Row(Modifier.padding(horizontal = 24.dp, vertical = 24.dp)) {
                Box(Modifier.width(3.dp).height(64.dp).background(JannahColors.Orange))
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(h.english, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontSize = 17.sp, lineHeight = 26.sp, color = JannahColors.Body)
                    Spacer(Modifier.height(6.dp))
                    Text(h.source, style = JannahType.caption, color = JannahColors.Muted)
                }
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun ActionTile(title: String, sub: String, modifier: Modifier, accent: Boolean = false, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(18.dp))
            .background(if (accent) JannahColors.Orange else JannahColors.Surface)
            .border(1.dp, if (accent) JannahColors.Orange else JannahColors.Border, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick).padding(18.dp)
    ) {
        Text(title, style = JannahType.body.copy(fontWeight = FontWeight.SemiBold), color = if (accent) JannahColors.OnOrange else JannahColors.Ink)
        Text(sub, style = JannahType.caption, color = if (accent) JannahColors.OnOrange.copy(alpha = 0.8f) else JannahColors.Muted)
    }
}

@Composable
private fun LayerLine(label: String, on: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = JannahType.body, color = JannahColors.Ink, modifier = Modifier.weight(1f))
        Text(if (on) "On" else "Off", style = JannahType.caption.copy(fontWeight = FontWeight.SemiBold),
            color = if (on) JannahColors.Success else JannahColors.Faint)
    }
}
