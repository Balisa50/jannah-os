package com.jannahos.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jannahos.AppBlocker
import com.jannahos.PrayerSound
import com.jannahos.PrayerWindow
import com.jannahos.SalahFlow
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahType

@Composable
private fun SettingRow(title: String, subtitle: String, toggle: Boolean? = null, value: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = JannahType.body.copy(fontWeight = FontWeight.Medium), color = JannahColors.Ink)
            Text(subtitle, style = JannahType.caption, color = JannahColors.Muted)
        }
        when {
            toggle != null -> Switch(checked = toggle, onCheckedChange = { onClick() },
                colors = SwitchDefaults.colors(checkedTrackColor = JannahColors.Orange, checkedThumbColor = JannahColors.OnOrange))
            value != null -> Text(value, style = JannahType.caption.copy(fontWeight = FontWeight.SemiBold), color = JannahColors.OrangeDeep)
        }
    }
    HorizontalDivider(color = JannahColors.Divider, modifier = Modifier.padding(horizontal = 24.dp))
}

@Composable
private fun <T> ChoiceDialog(title: String, options: List<Pair<T, String>>, selected: T, onPick: (T) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { (v, label) ->
                    Text(label, style = JannahType.body, color = if (v == selected) JannahColors.Orange else JannahColors.Ink,
                        modifier = Modifier.fillMaxWidth().clickable { onPick(v); onDismiss() }.padding(vertical = 12.dp))
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

/** Ring at adhan, Fajr loud, early reminders, the soft chime before iqamah. */
@Composable
fun SoundSection() {
    val ctx = LocalContext.current
    var adhan by remember { mutableStateOf(SalahFlow.alertSound(ctx)) }
    var fajr by remember { mutableStateOf(SalahFlow.fajrSound(ctx)) }
    var pre by remember { mutableStateOf(SalahFlow.reminderSound(ctx)) }
    var ding by remember { mutableIntStateOf(SalahFlow.dingMinutes(ctx)) }
    var tone by remember { mutableIntStateOf(SalahFlow.dingTone(ctx)) }
    var pickDing by remember { mutableStateOf(false) }
    var pickTone by remember { mutableStateOf(false) }
    Column {
        SettingRow("Ring at every adhan", "Your ringtone for 45 seconds, even on silent, until you respond", adhan) {
            adhan = !adhan; SalahFlow.setAlertSound(ctx, adhan)
        }
        SettingRow("Fajr wakes me loud", "Fajr rings at full volume, again until you get up", fajr) {
            fajr = !fajr; SalahFlow.setFajrSound(ctx, fajr)
        }
        SettingRow("Ring the early reminders", "A short ring 30, 10 and 5 minutes before. They never lock.", pre) {
            pre = !pre; SalahFlow.setReminderSound(ctx, pre)
        }
        SettingRow("Soft chime before iqamah", "A gentle chime every 15 seconds", value = if (ding == 0) "Off" else "Last $ding min") { pickDing = true }
        if (ding > 0) SettingRow("Chime sound", "Tap to choose and hear it", value = PrayerSound.DING_TONES[tone].first) { pickTone = true }
    }
    if (pickDing) ChoiceDialog("Soft chime before iqamah", listOf(0 to "Off", 3 to "Last 3 minutes", 5 to "Last 5 minutes", 10 to "Last 10 minutes"),
        ding, { ding = it; SalahFlow.setDingMinutes(ctx, it); com.jannahos.PrayerReminderScheduler.scheduleAllForToday(ctx) }) { pickDing = false }
    if (pickTone) ChoiceDialog("Chime sound", PrayerSound.DING_TONES.mapIndexed { i, t -> i to t.first }, tone, {
        tone = it; SalahFlow.setDingTone(ctx, it)
        PrayerSound.ding(ctx, System.currentTimeMillis() + 2_000L, it)
    }) { pickTone = false }
}

/** Silence, app blocking, when it starts and ends, emergency limit. */
@Composable
fun PrayerWindowSection() {
    val ctx = LocalContext.current
    var silence by remember { mutableStateOf(PrayerWindow.silenceOn(ctx)) }
    var block by remember { mutableStateOf(PrayerWindow.blockOn(ctx)) }
    var start by remember { mutableStateOf(PrayerWindow.start(ctx)) }
    var release by remember { mutableIntStateOf(PrayerWindow.releaseAfter(ctx)) }
    var emergencies by remember { mutableIntStateOf(PrayerWindow.emergencyLimit(ctx)) }
    var pickStart by remember { mutableStateOf(false) }
    var pickRelease by remember { mutableStateOf(false) }
    var pickEmergency by remember { mutableStateOf(false) }
    var pickApps by remember { mutableStateOf(false) }
    var explainBlocker by remember { mutableStateOf(false) }
    Column {
        SettingRow("Silence the phone", "Do Not Disturb during prayer. Starred contacts and alarms still come through.", silence) {
            silence = !silence; PrayerWindow.setSilenceOn(ctx, silence)
            if (silence && !PrayerWindow.Silence.allowed(ctx)) runCatching {
                ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            }
        }
        SettingRow("Block apps during prayer", "Chosen apps pause; calls and your home screen keep working", block) {
            block = !block; PrayerWindow.setBlockOn(ctx, block)
            if (block && !AppBlocker.enabled(ctx)) explainBlocker = true
        }
        if (block) SettingRow("Apps to leave open", "Everything else pauses", value = "${PrayerWindow.allowed(ctx).size} chosen") { pickApps = true }
        SettingRow("Starts", "When silence and blocking begin", value = start.label) { pickStart = true }
        SettingRow("Ends", "Or earlier, when you tap I prayed", value = if (release == 0) "At iqamah" else "$release min after iqamah") { pickRelease = true }
        SettingRow("Emergency unlocks", "Per day; the count left is always shown", value = "$emergencies a day") { pickEmergency = true }
    }
    if (pickStart) ChoiceDialog("Starts", PrayerWindow.Start.values().map { it to it.label }, start,
        { start = it; PrayerWindow.setStart(ctx, it) }) { pickStart = false }
    if (pickRelease) ChoiceDialog("Ends", PrayerWindow.RELEASE_CHOICES.map { it to if (it == 0) "At iqamah" else "$it minutes after iqamah" }, release,
        { release = it; PrayerWindow.setReleaseAfter(ctx, it) }) { pickRelease = false }
    if (pickEmergency) ChoiceDialog("Emergency unlocks", PrayerWindow.EMERGENCY_CHOICES.map { it to "$it a day" }, emergencies,
        { emergencies = it; PrayerWindow.setEmergencyLimit(ctx, it) }) { pickEmergency = false }
    if (pickApps) AppsToLeaveOpen { pickApps = false }
    if (explainBlocker) AlertDialog(
        onDismissRequest = { explainBlocker = false },
        title = { Text("Allow SIRAJ to pause apps") },
        text = {
            Text("SIRAJ uses Android's Accessibility service only to see which app is in front during the prayer window, " +
                "so it can pause the apps you chose. It doesn't read your screen or keep a list of apps you open.\n\n" +
                "On the next screen: Installed apps, SIRAJ prayer blocker, switch it on. If Android says the setting is " +
                "restricted, open SIRAJ's App info, tap the three dots, Allow restricted settings, then try again.",
                style = JannahType.body, color = JannahColors.Body)
        },
        confirmButton = {
            TextButton(onClick = {
                explainBlocker = false
                runCatching { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }) { Text("Continue") }
        },
        dismissButton = {
            TextButton(onClick = {
                explainBlocker = false
                runCatching { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))) }
            }) { Text("Open App info") }
        }
    )
}

@Composable
private fun AppsToLeaveOpen(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val pm = ctx.packageManager
    val apps = remember {
        val essentials = AppBlocker.essentials(ctx)
        pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .distinctBy { it.first }
            .filter { it.first !in essentials }
            .sortedBy { it.second.lowercase() }
    }
    var chosen by remember { mutableStateOf(PrayerWindow.allowed(ctx)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Leave these open") },
        text = {
            Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
                Text("Calls, your home screen and keyboard always work. Tick any other app to keep it open during prayer.",
                    style = JannahType.caption, color = JannahColors.Muted)
                apps.forEach { (pkg, label) ->
                    Row(Modifier.fillMaxWidth().clickable {
                        chosen = if (pkg in chosen) chosen - pkg else chosen + pkg
                    }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = pkg in chosen, onCheckedChange = null,
                            colors = CheckboxDefaults.colors(checkedColor = JannahColors.Orange))
                        Text(label, style = JannahType.body, color = JannahColors.Ink)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { PrayerWindow.setAllowed(ctx, chosen); onDismiss() }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** Wake for night prayer. */
@Composable
fun TahajjudSection() {
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(SalahFlow.tahajjudOn(ctx)) }
    var before by remember { mutableIntStateOf(SalahFlow.tahajjudBeforeFajr(ctx)) }
    var pick by remember { mutableStateOf(false) }
    fun label(m: Int) = if (m == 0) "Last third of the night" else "$m min before Fajr"
    Column {
        SettingRow("Wake me for Tahajjud", "Rings like Fajr. Off by default.", on) {
            on = !on; SalahFlow.setTahajjudOn(ctx, on); com.jannahos.PrayerReminderScheduler.scheduleAllForToday(ctx)
        }
        if (on) SettingRow("When", "Choose when it rings", value = label(before)) { pick = true }
    }
    if (pick) ChoiceDialog("Tahajjud", SalahFlow.TAHAJJUD_CHOICES.map { it to label(it) }, before, {
        before = it; SalahFlow.setTahajjudBeforeFajr(ctx, it); com.jannahos.PrayerReminderScheduler.scheduleAllForToday(ctx)
    }) { pick = false }
}

/** The self-check: each thing that can stop alerts, with a one-tap fix. */
@Composable
fun HealthSection() {
    val ctx = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { refresh++; onPauseOrDispose { } }
    val items = remember(refresh) { com.jannahos.HealthCheck.items(ctx) }
    Column {
        items.forEach { item ->
            SettingRow(item.title, item.why, value = if (item.ok) "✓ OK" else "Fix") {
                if (!item.ok) item.fix?.let { runCatching { ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
            }
        }
    }
}

/** The strictness ladder: where the person is, and the option to keep it strong. */
@Composable
fun StrictnessSection() {
    val ctx = LocalContext.current
    var keep by remember { mutableStateOf(com.jannahos.PrayerLog.keepStrict(ctx)) }
    val level = remember(keep) { com.jannahos.PrayerLog.level(ctx) }
    val inARow = remember { com.jannahos.PrayerLog.inARow(ctx) }
    Column {
        SettingRow("Now: ${level.label}", level.description + " Answered in a row: $inARow.") { }
        SettingRow("Keep it strong", "Don't ease the lock as the habit grows", keep) {
            keep = !keep; com.jannahos.PrayerLog.setKeepStrict(ctx, keep)
        }
    }
}
