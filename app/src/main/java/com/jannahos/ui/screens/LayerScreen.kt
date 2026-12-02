package com.jannahos.ui.screens

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.jannahos.siraj.actions.AndroidDeviceActionExecutor
import com.jannahos.siraj.layer.LayerSettings
import com.jannahos.siraj.layer.PrayNow
import com.jannahos.siraj.layer.PrayerWindows
import com.jannahos.siraj.layer.ProtectedWindow
import com.jannahos.ui.ScreenHeader
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahType

private data class LaunchableApp(val packageName: String, val label: String)

/**
 * The control room for the SIRAJ layer. Users come here once, switch things
 * on, grant access, and then live with the layer outside the app.
 */
@Composable
fun LayerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        refresh++
        onPauseOrDispose { }
    }

    // Re-read live state whenever the user comes back from Android settings.
    val listenerGranted = remember(refresh) { LayerSettings.notificationListenerGranted(context) }
    val caps = remember(refresh) { AndroidDeviceActionExecutor.readCapabilities(context) }
    val activeWindow = remember(refresh) { PrayerWindows.active(context) }

    var shield by remember { mutableStateOf(LayerSettings.shieldEnabled(context)) }
    var gate by remember { mutableStateOf(LayerSettings.gateEnabled(context)) }
    var night by remember { mutableStateOf(LayerSettings.nightEnabled(context)) }
    var nightDelay by remember { mutableIntStateOf(LayerSettings.nightDelayMinutes(context)) }
    var prayNowDnd by remember { mutableStateOf(LayerSettings.prayNowUsesDnd(context)) }
    var intention by remember { mutableStateOf(LayerSettings.intention(context)) }
    var gated by remember { mutableStateOf(LayerSettings.gatedPackages(context)) }
    var allowed by remember { mutableStateOf(LayerSettings.allowedPackages(context)) }
    var praying by remember(refresh) { mutableStateOf(PrayNow.isActive(context)) }
    var showGatePicker by remember { mutableStateOf(false) }
    var disclosure by remember { mutableStateOf<SpecialAccess?>(null) }
    var showAllowPicker by remember { mutableStateOf(false) }
    val apps = remember { launchableApps(context) }

    disclosure?.let { access ->
        AccessDisclosureDialog(
            access = access,
            onAgree = {
                disclosure = null
                access.open(context)
            },
            onDismiss = { disclosure = null }
        )
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(JannahColors.Cream)
            .verticalScroll(rememberScrollState())
    ) {
        com.jannahos.ui.kit.PageTitle(
            title = "The Layer",
            eyebrow = "SIRAJ",
            subtitle = "Set it once. It works on your lock screen, in your notifications and at the moment you reach for a distraction.",
            onBack = onBack
        )

        Column(Modifier.padding(horizontal = 24.dp)) {
            StatusLine(activeWindow)

            // ── Pray now ───────────────────────────────────────────────
            Section("PRAY NOW")
            Body("One tap before you stand for prayer. Notifications are held for ${LayerSettings.PRAY_NOW_MINUTES} minutes, then everything comes back with a one-line summary. Also available as a Quick Settings tile.")
            Spacer(Modifier.height(14.dp))
            PrimaryButton(if (praying) "I'm back" else "Pray now") {
                if (praying) PrayNow.stop(context) else {
                    LayerSettings.setShieldEnabled(context, true)
                    shield = true
                    PrayNow.start(context)
                }
                praying = PrayNow.isActive(context)
            }
            ToggleRow("Also silence calls (Do Not Disturb)", prayNowDnd) {
                prayNowDnd = it
                LayerSettings.setPrayNowUsesDnd(context, it)
            }
            if (prayNowDnd && !caps.notificationPolicyAccess) {
                PermissionRow("Allow Do Not Disturb access") {
                    open(context, Intent(AndroidSettings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                }
            }

            // ── Salah Shield ───────────────────────────────────────────
            Section("SALAH SHIELD")
            Body("From each adhan until the prayer is over, non-urgent notifications wait. Android returns them when the window closes. Calls, alarms and the apps you allow always come through. SIRAJ never reads or stores their content.")
            ToggleRow("Salah Shield", shield) {
                shield = it
                LayerSettings.setShieldEnabled(context, it)
            }
            if (!listenerGranted) {
                PermissionRow("Allow notification access") { disclosure = SpecialAccess.NOTIFICATIONS }
            }
            LinkRow(
                "Always let through",
                if (allowed.isEmpty()) "Calls and alarms only" else "${allowed.size} app(s) + calls and alarms"
            ) { showAllowPicker = !showAllowPicker }
            if (showAllowPicker) {
                AppPicker(apps, allowed) {
                    allowed = it
                    LayerSettings.setAllowedPackages(context, it)
                }
            }

            // ── Intention Gate ─────────────────────────────────────────
            Section("INTENTION GATE")
            Body("When you open an app you choose during a prayer window, SIRAJ shows you your own words for five seconds. Then you decide. Nothing is blocked, counted or reported.")
            ToggleRow("Intention Gate", gate) {
                gate = it
                LayerSettings.setGateEnabled(context, it)
            }
            if (!caps.accessibilityServiceEnabled) {
                PermissionRow("Turn on SIRAJ in Accessibility") { disclosure = SpecialAccess.ACCESSIBILITY }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = intention,
                onValueChange = {
                    intention = it.take(200)
                    LayerSettings.setIntention(context, intention)
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Your intention, in your words") },
                placeholder = { Text("I don't want to give my prayer time to my feed.") },
                minLines = 2
            )
            LinkRow(
                "Apps to pause",
                if (gated.isEmpty()) "None chosen" else "${gated.size} app(s)"
            ) { showGatePicker = !showGatePicker }
            if (showGatePicker) {
                AppPicker(apps, gated) {
                    gated = it
                    LayerSettings.setGatedPackages(context, it)
                }
            }

            // ── Night ──────────────────────────────────────────────────
            Section("NIGHT")
            Body("Extend the Intention Gate from after Isha until Fajr, when the worst scrolling happens.")
            ToggleRow("Night window", night) {
                night = it
                LayerSettings.setNightEnabled(context, it)
            }
            if (night) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    listOf(30, 60, 90, 120).forEach { m ->
                        Chip("Isha + ${m}m", selected = nightDelay == m) {
                            nightDelay = m
                            LayerSettings.setNightDelayMinutes(context, m)
                        }
                    }
                }
            }

            // ── Assistant ──────────────────────────────────────────────
            Section("HOLD TO SPEAK")
            Body("Make SIRAJ your phone's digital assistant. Then hold the power or home button, from any app, and say: “pray now”, “remind me after Isha to call my mother”, “enable salah shield”.")
            PermissionRow("Choose digital assistant app") {
                open(context, Intent(AndroidSettings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
            }

            Spacer(Modifier.height(48.dp))
        }
    }
}

@Composable
private fun StatusLine(window: ProtectedWindow?) {
    val text = if (window == null) "No window is open right now" else when (window.kind) {
        ProtectedWindow.Kind.SALAH -> "Now: ${window.prayer} window"
        ProtectedWindow.Kind.MANUAL -> "Now: in prayer"
        ProtectedWindow.Kind.NIGHT -> "Now: night window"
    }
    Row(
        Modifier
            .padding(top = 4.dp, bottom = 8.dp)
            .clip(RoundedCornerShape(50))
            .background(if (window != null) JannahColors.OrangeSoft else JannahColors.SurfaceAlt)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, style = JannahType.caption, color = if (window != null) JannahColors.OrangeDeep else JannahColors.Muted)
    }
}

@Composable
private fun Section(label: String) {
    Spacer(Modifier.height(32.dp))
    HorizontalDivider(color = JannahColors.Divider)
    Spacer(Modifier.height(20.dp))
    Text(label, style = JannahType.eyebrow, color = JannahColors.Orange)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun Body(text: String) {
    Text(text, style = JannahType.bodySmall, color = JannahColors.Muted)
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = JannahType.body, color = JannahColors.Ink, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = JannahColors.Orange,
                checkedThumbColor = JannahColors.OnOrange
            )
        )
    }
}

@Composable
private fun PermissionRow(label: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, JannahColors.Border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = JannahType.bodySmall, color = JannahColors.OrangeDeep, modifier = Modifier.weight(1f))
        Text("→", style = JannahType.body, color = JannahColors.OrangeDeep)
    }
}

@Composable
private fun LinkRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = JannahType.body, color = JannahColors.Ink, modifier = Modifier.weight(1f))
        Text(value, style = JannahType.caption, color = JannahColors.Muted)
    }
}

@Composable
private fun PrimaryButton(label: String, onClick: () -> Unit) {
    Text(
        label,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(JannahColors.Orange)
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp),
        style = JannahType.button,
        color = JannahColors.OnOrange,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center
    )
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) JannahColors.Ink else JannahColors.Surface)
            .border(1.dp, if (selected) JannahColors.Ink else JannahColors.Border, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        style = JannahType.caption,
        color = if (selected) JannahColors.Cream else JannahColors.Ink
    )
}

@Composable
private fun AppPicker(apps: List<LaunchableApp>, selected: Set<String>, onChange: (Set<String>) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, JannahColors.Border, RoundedCornerShape(12.dp))
            .padding(vertical = 4.dp)
    ) {
        apps.forEach { app ->
            val on = app.packageName in selected
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onChange(if (on) selected - app.packageName else selected + app.packageName) }
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = on,
                    onCheckedChange = { onChange(if (on) selected - app.packageName else selected + app.packageName) },
                    colors = CheckboxDefaults.colors(checkedColor = JannahColors.Orange)
                )
                Spacer(Modifier.width(4.dp))
                Text(app.label, style = JannahType.bodySmall, color = JannahColors.Ink)
            }
        }
    }
}

private fun launchableApps(context: Context): List<LaunchableApp> {
    val pm = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return runCatching {
        pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .map { LaunchableApp(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
            .filter { it.packageName != context.packageName }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }.getOrDefault(emptyList())
}

private fun open(context: Context, intent: Intent) {
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
