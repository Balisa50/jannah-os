package com.jannahos.ui.screens

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.jannahos.AppBlocker
import com.jannahos.CityStore
import com.jannahos.HealthCheck
import com.jannahos.PrayerAlarmActivity
import com.jannahos.PrayerCalculationMethods
import com.jannahos.PrayerLog
import com.jannahos.PrayerPlan
import com.jannahos.PrayerReminderReceiver
import com.jannahos.PrayerReminderScheduler
import com.jannahos.PrayerSound
import com.jannahos.PrayerVibration
import com.jannahos.PrayerWindow
import com.jannahos.SalahFlow
import com.jannahos.SalahTracker
import com.jannahos.Settings
import com.jannahos.Weather
import com.jannahos.siraj.prayer.PrayerProfile
import com.jannahos.tr
import com.jannahos.ui.Nav
import com.jannahos.ui.Route
import com.jannahos.ui.kit.Group
import com.jannahos.ui.kit.Kit
import com.jannahos.ui.kit.LinkRow
import com.jannahos.ui.kit.Page
import com.jannahos.ui.kit.PageBar
import com.jannahos.ui.kit.PickDialog
import com.jannahos.ui.kit.PickRow
import com.jannahos.ui.kit.SwitchRow
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Counts up each time the screen comes back, e.g. from an Android settings page. */
@Composable
internal fun rememberResumes(): Int {
    var n by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { n++; onPauseOrDispose { } }
    return n
}

/** The settings front page: one line per area, with its current state. */
@Composable
fun SettingsPage(nav: Nav) {
    val ctx = LocalContext.current
    val resumes = rememberResumes()
    val problems = remember(resumes) { HealthCheck.problems(ctx) }
    val during = when {
        PrayerWindow.silenceOn(ctx) && PrayerWindow.blockOn(ctx) -> tr("Silent, apps paused")
        PrayerWindow.silenceOn(ctx) -> tr("Silent")
        PrayerWindow.blockOn(ctx) -> tr("Apps paused")
        else -> tr("Off")
    }
    Page(tr("Settings"), nav::back) {
        Group {
            LinkRow(tr("Prayer times"), CityStore.name(ctx).ifBlank { tr("Not set") }, Icons.Default.DateRange) { nav.go(Route.TIMES) }
            LinkRow(tr("My masjid"), icon = Icons.Default.LocationOn) { nav.go(Route.MASJID) }
            LinkRow(tr("Alerts"), PrayerVibration.style(ctx).label, Icons.Default.Notifications) { nav.go(Route.ALERTS) }
            LinkRow(tr("During prayer"), during, Icons.Default.Lock) { nav.go(Route.DURING) }
            LinkRow(tr("Where I pray"), icon = Icons.Default.Home) { nav.go(Route.PLAN) }
        }
        Group {
            LinkRow(
                tr("Alert check"),
                if (problems == 0) tr("All good") else tr("{0} to fix", problems),
                if (problems == 0) Icons.Default.CheckCircle else Icons.Default.Warning,
                valueColor = if (problems == 0) JannahColors.Muted else JannahColors.Danger
            ) { nav.go(Route.HEALTH) }
        }
    }
}

@Composable
fun TimesPage(nav: Nav) {
    val ctx = LocalContext.current
    var hanafi by remember { mutableStateOf(PrayerProfile.hanafiAsr(ctx)) }
    Page(tr("Prayer times"), nav::back) {
        Group {
            LinkRow(tr("City"), CityStore.name(ctx).ifBlank { tr("Not set") }) { nav.go(Route.CITY) }
            LinkRow(tr("Method"), PrayerCalculationMethods.label(Settings.method(ctx))) { nav.go(Route.METHOD) }
            SwitchRow(tr("Hanafi Asr"), hanafi) {
                hanafi = it; PrayerProfile.setHanafiAsr(ctx, it); PrayerReminderScheduler.reschedule(ctx)
            }
        }
    }
}

@Composable
fun MethodPage(nav: Nav) {
    val ctx = LocalContext.current
    var method by remember { mutableStateOf(PrayerCalculationMethods.spec(Settings.method(ctx)).id) }
    Page(tr("Method"), nav::back) {
        Group {
            PrayerCalculationMethods.all.forEach { m ->
                PickRow(m.label, m.id == method) {
                    method = m.id
                    Settings.setMethod(ctx, m.id)
                    // Chosen by hand: changing city no longer replaces it.
                    ctx.getSharedPreferences("siraj_prayer_profile", Context.MODE_PRIVATE).edit().putBoolean("method_manual", true).apply()
                    PrayerReminderScheduler.reschedule(ctx)
                }
            }
        }
    }
}

@Composable
fun AlertsPage(nav: Nav) {
    val ctx = LocalContext.current
    var style by remember { mutableStateOf(PrayerVibration.style(ctx)) }
    var seconds by remember { mutableIntStateOf(PrayerVibration.seconds(ctx)) }
    var pickSeconds by remember { mutableStateOf(false) }
    var rings by remember { mutableStateOf(SalahTracker.ALL.filter { PrayerSound.rings(ctx, it) }.toSet()) }
    var tones by remember { mutableIntStateOf(0) }
    val tone by produceState("", tones) { value = withContext(Dispatchers.IO) { PrayerSound.ringtoneName(ctx) } }
    var chime by remember { mutableStateOf(PrayerSound.chimeOn(ctx)) }
    val pickTone = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        @Suppress("DEPRECATION")
        val uri = r.data?.getParcelableExtra<android.net.Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        if (uri != null) { PrayerSound.setRingtone(ctx, uri); tones++ }
    }
    var walk by remember { mutableStateOf(SalahFlow.fajrWalk(ctx)) }
    var tahajjud by remember { mutableStateOf(SalahFlow.tahajjudOn(ctx)) }
    var before by remember { mutableIntStateOf(SalahFlow.tahajjudBeforeFajr(ctx)) }
    var pickBefore by remember { mutableStateOf(false) }
    var countdown by remember { mutableIntStateOf(0) }
    fun label(m: Int) = if (m == 0) tr("Last third of the night") else tr("{0} min before Fajr", m)

    // Leaving the page stops the samples.
    DisposableEffect(Unit) { onDispose { PrayerSound.stop(ctx); PrayerVibration.stop(ctx) } }
    LaunchedEffect(countdown) { if (countdown > 0) { delay(1_000); countdown-- } }

    Page(tr("Alerts"), nav::back) {
        Group(tr("Vibration")) {
            PrayerVibration.Style.values().forEach { s ->
                PickRow(s.label, s == style) {
                    style = s
                    PrayerVibration.setStyle(ctx, s)
                    PrayerVibration.stop(ctx)
                    PrayerVibration.play(ctx, 6_000L, s)
                }
            }
        }
        if (style != PrayerVibration.Style.OFF) Group {
            LinkRow(tr("Lasts"), tr("{0} seconds", seconds)) { pickSeconds = true }
        }
        Group(tr("Ringtone")) {
            SalahTracker.ALL.forEach { p ->
                SwitchRow(tr(p), p in rings) { on -> rings = if (on) rings + p else rings - p; PrayerSound.setRings(ctx, p, on) }
            }
            if (rings.isNotEmpty()) LinkRow(tr("Sound"), tone) {
                runCatching {
                    pickTone.launch(Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE or RingtoneManager.TYPE_ALARM)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, PrayerSound.ringtone(ctx)))
                }
            }
        }
        Group(tr("Last 5 minutes before iqamah")) {
            SwitchRow(tr("Chime"), chime) { chime = it; PrayerSound.setChimeOn(ctx, it); if (!it) PrayerSound.stop(ctx) }
            if (chime) LinkRow(tr("Play it"), chevron = false) { PrayerSound.chime(ctx, System.currentTimeMillis() + 3_500L) }
        }
        Group(tr("Fajr")) {
            SwitchRow(tr("Walk 20 steps to stop"), walk) { walk = it; SalahFlow.setFajrWalk(ctx, it) }
            if (walk) LinkRow(tr("Try the walk")) {
                ctx.startActivity(Intent(ctx, PrayerAlarmActivity::class.java)
                    .putExtra("prayer", "Fajr").putExtra(PrayerAlarmActivity.EXTRA_WALK_TEST, true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
        Group(tr("Tahajjud")) {
            SwitchRow(tr("Wake me"), tahajjud) { tahajjud = it; SalahFlow.setTahajjudOn(ctx, it); PrayerReminderScheduler.reschedule(ctx) }
            if (tahajjud) LinkRow(tr("When"), label(before)) { pickBefore = true }
        }
        Group {
            LinkRow(
                if (countdown > 0) tr("Lock your phone now") else tr("Send a test alert"),
                if (countdown > 0) "$countdown" else null,
                valueColor = JannahColors.Orange, chevron = false
            ) { if (countdown == 0) { sendTestAlert(ctx); countdown = 10 } }
        }
    }
    if (pickSeconds) PickDialog(tr("Lasts"), PrayerVibration.SECONDS_CHOICES.map { it to tr("{0} seconds", it) }, seconds, {
        seconds = it; PrayerVibration.setSeconds(ctx, it)
    }) { pickSeconds = false }
    if (pickBefore) PickDialog(tr("Tahajjud"), SalahFlow.TAHAJJUD_CHOICES.map { it to label(it) }, before, {
        before = it; SalahFlow.setTahajjudBeforeFajr(ctx, it); PrayerReminderScheduler.reschedule(ctx)
    }) { pickBefore = false }
}

/** A real alert, ten seconds from now, through the same alarm path as a prayer. */
private fun sendTestAlert(ctx: Context) {
    val pi = PendingIntent.getBroadcast(ctx, 7302,
        Intent(ctx, PrayerReminderReceiver::class.java).putExtra("prayer", "Test").putExtra("type", "test"),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    val am = ctx.getSystemService(AlarmManager::class.java) ?: return
    val at = System.currentTimeMillis() + 10_000L
    runCatching {
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }
}

@Composable
fun DuringPage(nav: Nav) {
    val ctx = LocalContext.current
    val resumes = rememberResumes()
    var silence by remember { mutableStateOf(PrayerWindow.silenceOn(ctx)) }
    var block by remember { mutableStateOf(PrayerWindow.blockOn(ctx)) }
    var start by remember { mutableStateOf(PrayerWindow.start(ctx)) }
    var release by remember { mutableIntStateOf(PrayerWindow.releaseAfter(ctx)) }
    var emergencies by remember { mutableIntStateOf(PrayerWindow.emergencyLimit(ctx)) }
    var strict by remember { mutableStateOf(PrayerLog.keepStrict(ctx)) }
    var pocket by remember { mutableStateOf(com.jannahos.PocketWatch.enabled(ctx)) }
    var dialog by remember { mutableStateOf("") }
    val silenceAllowed = remember(resumes) { PrayerWindow.Silence.allowed(ctx) }
    val blockAllowed = remember(resumes) { AppBlocker.enabled(ctx) }
    fun ends(m: Int) = if (m == 0) tr("At iqamah") else tr("{0} min after iqamah", m)
    fun allowSilence() = HealthCheck.launch(ctx, Intent(AndroidSettings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))

    Page(tr("During prayer"), nav::back) {
        Group {
            SwitchRow(tr("Silence the phone"), silence) {
                silence = it; PrayerWindow.setSilenceOn(ctx, it)
                if (it && !silenceAllowed) allowSilence()
            }
            if (silence && !silenceAllowed) LinkRow(tr("Not allowed yet"), tr("Allow"), valueColor = JannahColors.Orange) { allowSilence() }
            SwitchRow(tr("Pause apps"), block) {
                block = it; PrayerWindow.setBlockOn(ctx, it)
                if (it && !blockAllowed) dialog = "blocker"
            }
            if (block && !blockAllowed) LinkRow(tr("Not allowed yet"), tr("Allow"), valueColor = JannahColors.Orange) { dialog = "blocker" }
            if (block) LinkRow(tr("Keep open"), PrayerWindow.allowed(ctx).size.let { if (it == 0) tr("None") else "$it" }) { nav.go(Route.APPS) }
        }
        if (silence || block) Group {
            LinkRow(tr("Starts"), start.label) { dialog = "start" }
            LinkRow(tr("Ends"), ends(release)) { dialog = "end" }
        }
        Group {
            SwitchRow(tr("Notice prayer from my pocket"), pocket) { pocket = it; com.jannahos.PocketWatch.setEnabled(ctx, it) }
        }
        if (block) Group {
            LinkRow(tr("Emergency unlocks"), tr("{0} a day", emergencies)) { dialog = "emergency" }
            SwitchRow(tr("Never get lighter"), strict) { strict = it; PrayerLog.setKeepStrict(ctx, it) }
        }
    }
    when (dialog) {
        "start" -> PickDialog(tr("Starts"), PrayerWindow.Start.values().map { it to it.label }, start, { start = it; PrayerWindow.setStart(ctx, it) }) { dialog = "" }
        "end" -> PickDialog(tr("Ends"), PrayerWindow.RELEASE_CHOICES.map { it to ends(it) }, release, { release = it; PrayerWindow.setReleaseAfter(ctx, it) }) { dialog = "" }
        "emergency" -> PickDialog(tr("Emergency unlocks"), PrayerWindow.EMERGENCY_CHOICES.map { it to tr("{0} a day", it) }, emergencies,
            { emergencies = it; PrayerWindow.setEmergencyLimit(ctx, it) }) { dialog = "" }
        "blocker" -> BlockerDialog { dialog = "" }
    }
}

/** What the Accessibility permission is for, before Android's own screen opens. */
@Composable
internal fun BlockerDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = JannahColors.Card,
        title = { Text(tr("Allow app pausing"), style = JannahType.title, color = JannahColors.Ink) },
        text = {
            Text(tr("SIRAJ uses Accessibility to see which app is open, only to pause it at prayer. Nothing is saved or sent.\n\nTurn on “SIRAJ prayer blocker” on the next screen."),
                style = JannahType.bodySmall, color = JannahColors.Body)
        },
        confirmButton = {
            TextButton(onClick = { onDismiss(); HealthCheck.launch(ctx, HealthCheck.blockerSettings(ctx)) }) { Text(tr("Continue"), color = JannahColors.Orange) }
        },
        dismissButton = {
            // Android 13+ greys the switch out for apps installed outside the Play Store.
            TextButton(onClick = {
                onDismiss()
                HealthCheck.launch(ctx, Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:${ctx.packageName}")))
            }) { Text(tr("It's greyed out"), color = JannahColors.Muted) }
        }
    )
}

@Composable
fun AppsPage(nav: Nav) {
    val ctx = LocalContext.current
    var open by remember { mutableStateOf(PrayerWindow.allowed(ctx)) }
    // Reading every app's name is slow; do it off the main thread so the page slides in smoothly.
    val apps by produceState<List<Pair<String, String>>?>(null) {
        value = withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            val essentials = AppBlocker.essentials(ctx)
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
                .distinctBy { it.first }.filter { it.first !in essentials }.sortedBy { it.second.lowercase() }
        }
    }
    Column(Modifier.fillMaxSize().background(JannahColors.Cream)) {
        PageBar(tr("Keep open"), nav::back)
        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = Kit.Gutter).clip(Kit.Card)) {
            items(apps.orEmpty(), key = { it.first }) { (pkg, label) ->
                Column(Modifier.background(JannahColors.Card)) {
                    PickRow(label, pkg in open) {
                        open = if (pkg in open) open - pkg else open + pkg
                        PrayerWindow.setAllowed(ctx, open)
                    }
                }
            }
        }
    }
}

@Composable
fun PlanPage(nav: Nav) {
    val ctx = LocalContext.current
    var rain by remember { mutableStateOf(Weather.enabled(ctx)) }
    Page(tr("Where I pray"), nav::back) {
        Group { PrayerPlan.Editor() }
        Group { SwitchRow(tr("Warn me about rain"), rain) { rain = it; Weather.setEnabled(ctx, it) } }
        Text(tr("Sends your area, not your address, to Open-Meteo."), style = JannahType.caption, color = JannahColors.Faint,
            modifier = Modifier.padding(start = 16.dp, top = 8.dp))
    }
}

@Composable
fun HealthPage(nav: Nav) {
    Page(tr("Alert check"), nav::back) { Group { HealthRows(onCity = { nav.go(Route.CITY) }) } }
}

/** What each alert needs. Tapping one that is off opens the exact Android screen for it. */
@Composable
internal fun HealthRows(onCity: () -> Unit, skipCity: Boolean = false) {
    val ctx = LocalContext.current
    val resumes = rememberResumes()
    var asked by remember { mutableIntStateOf(0) }
    val items = remember(resumes, asked) { HealthCheck.items(ctx) }.filter { !skipCity || it.fix != null }
    val fix = rememberFixer(onCity) { asked++ }
    items.forEach { item ->
        LinkRow(item.title, if (item.ok) tr("On") else tr("Fix"), valueColor = if (item.ok) JannahColors.Muted else JannahColors.Orange, chevron = !item.ok) {
            if (!item.ok) fix(item)
        }
    }
}
