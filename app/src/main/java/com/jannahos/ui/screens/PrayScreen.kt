package com.jannahos.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.jannahos.CityStore
import com.jannahos.QiblaActivity
import com.jannahos.SalahScheduler
import com.jannahos.SalahTracker
import com.jannahos.Settings
import com.jannahos.SettingsActivity
import com.jannahos.ui.kit.NavRow
import com.jannahos.ui.kit.PageTitle
import com.jannahos.ui.kit.SectionLabel
import com.jannahos.ui.kit.SurfaceCard
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahType
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Pure: "02:14:09". */
internal fun clockCountdown(target: Long, now: Long): String {
    val ms = (target - now).coerceAtLeast(0L)
    return String.format(Locale.US, "%02d:%02d:%02d", ms / 3_600_000, (ms / 60_000) % 60, (ms / 1000) % 60)
}

@Composable
fun PrayScreen(onBack: (() -> Unit)? = null) {
    val ctx = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var refresh by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = System.currentTimeMillis()
        }
    }
    LifecycleResumeEffect(Unit) {
        refresh++
        onPauseOrDispose { }
    }

    val dayKey = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(now))
    val hasLocation = remember(refresh) { CityStore.useCity(ctx) || Settings.lat(ctx) != 0.0 || Settings.lon(ctx) != 0.0 }
    val times = remember(dayKey, refresh) {
        if (!hasLocation) emptyMap()
        else runCatching { SalahScheduler.todayTimes(ctx, Settings.lat(ctx), Settings.lon(ctx)) }.getOrDefault(emptyMap())
    }
    val tomorrowFajr = remember(dayKey, refresh) {
        runCatching {
            SalahScheduler.timesForDate(ctx, Settings.lat(ctx), Settings.lon(ctx), Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) })["fajr"]
        }.getOrNull()
    }
    val cityName = remember(refresh) { runCatching { CityStore.name(ctx) }.getOrDefault("") }
    val clock = remember { android.text.format.DateFormat.getTimeFormat(ctx) }
    val order = listOf("fajr", "dhuhr", "asr", "maghrib", "isha")
    val nextKey = order.firstOrNull { (times[it] ?: 0L) > now }
    val nextAt = nextKey?.let { times[it] } ?: tomorrowFajr
    val gap = remember(refresh) { Settings.getIqamahGap(ctx) }

    Column(Modifier.fillMaxSize().background(JannahColors.Cream).verticalScroll(rememberScrollState())) {
        PageTitle(
            title = "Prayer",
            eyebrow = if (cityName.isNotBlank()) cityName else "Prayer times",
            subtitle = "Calculated on your phone. No internet needed.",
            onBack = onBack
        )

        if (times.isEmpty()) {
            SurfaceCard(onClick = { ctx.startActivity(Intent(ctx, SettingsActivity::class.java)) }) {
                Text(if (hasLocation) "Times could not be calculated" else "Choose your city", fontFamily = com.jannahos.ui.theme.Barlow,
                    fontSize = 24.sp, color = JannahColors.Ink)
                Spacer(Modifier.height(6.dp))
                Text(
                    if (hasLocation) "Check your saved city and calculation method in Settings."
                    else "SIRAJ needs your city once to calculate prayer times. Continuous location access is not used.",
                    style = JannahType.bodySmall, color = JannahColors.Muted
                )
                Spacer(Modifier.height(12.dp))
                Text("Open settings →", style = JannahType.button, color = JannahColors.OrangeDeep)
            }
        } else {
            SurfaceCard(dark = true) {
                Text(if (nextKey == null) "TOMORROW" else "NEXT", style = JannahType.eyebrow, color = JannahColors.Orange)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(nextKey?.let { SalahTracker.label(it) } ?: "Fajr", fontFamily = com.jannahos.ui.theme.Barlow, fontSize = 44.sp, color = JannahColors.Cream)
                    Spacer(Modifier.weight(1f))
                    nextAt?.let { Text(clock.format(Date(it)), style = JannahType.title, color = JannahColors.Faint) }
                }
                nextAt?.let {
                    Text(clockCountdown(it, now), fontFamily = FontFamily.Monospace, fontSize = 26.sp, color = JannahColors.Orange)
                }
            }

            Spacer(Modifier.height(10.dp))
            Column(Modifier.padding(horizontal = 4.dp)) {
                order.forEachIndexed { i, key ->
                    val t = times[key]
                    val isNext = key == nextKey
                    val past = t != null && t <= now
                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(
                            when { isNext -> JannahColors.Orange; past -> JannahColors.Border; else -> JannahColors.Faint }
                        ))
                        Text(SalahTracker.label(key), fontFamily = com.jannahos.ui.theme.Barlow, fontSize = 21.sp,
                            fontWeight = if (isNext) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (past) JannahColors.Faint else JannahColors.Ink,
                            modifier = Modifier.weight(1f).padding(start = 14.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(t?.let { clock.format(Date(it)) } ?: "–", style = JannahType.body.copy(fontWeight = if (isNext) FontWeight.SemiBold else FontWeight.Normal),
                                color = if (isNext) JannahColors.OrangeDeep else if (past) JannahColors.Faint else JannahColors.Ink)
                            if (isNext && t != null) {
                                Text("Iqamah ${clock.format(Date(com.jannahos.siraj.prayer.PrayerProfile.iqamahAt(ctx, key, t, com.jannahos.siraj.prayer.PrayerProfile.dayOf(t))))}",
                                    style = JannahType.micro, color = JannahColors.Muted)
                            }
                        }
                    }
                    if (i < order.lastIndex) HorizontalDivider(color = JannahColors.Divider, modifier = Modifier.padding(horizontal = 24.dp))
                }
            }
        }

        SectionLabel("Tools")
        NavRow("Qibla", "Direction to the Kaaba") { ctx.startActivity(Intent(ctx, QiblaActivity::class.java)) }
        NavRow("Alerts, iqamah & calculation", "Alert style, iqamah, calculation method, city", showDivider = false) {
            ctx.startActivity(Intent(ctx, SettingsActivity::class.java))
        }
        Row(Modifier.padding(24.dp), horizontalArrangement = Arrangement.Center) {
            Text("Your lock screen shows a live countdown before each prayer.", style = JannahType.caption, color = JannahColors.Faint)
        }
    }
}
