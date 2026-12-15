package com.jannahos

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jannahos.ui.SwipeBackScreen
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import com.jannahos.ui.TopBar
import com.jannahos.ui.screens.CityPickerScreen
import com.jannahos.ui.screens.PermissionSetupScreen
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahSpacing
import com.jannahos.ui.theme.JannahType

class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            com.jannahos.ui.theme.JannahTheme {
                SwipeBackScreen(onBack = { finish() }) { SettingsScreen(onBack = { finish() }) }
            }
        }
    }
}

@Composable
private fun SettingsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var showCityPicker by remember { mutableStateOf(false) }
    var showPermissions by remember { mutableStateOf(false) }
    var cityName by remember { mutableStateOf(CityStore.name(ctx)) }

    if (showCityPicker) {
        CityPickerScreen(onBack = { showCityPicker = false }, onPicked = { c, cn ->
            CityStore.set(ctx, c, cn)
            cityName = c
            showCityPicker = false
        })
        return
    }
    if (showPermissions) {
        PermissionSetupScreen(onAllSet = { showPermissions = false }, onBack = { showPermissions = false })
        return
    }

    var calculationMethod by remember { mutableStateOf(Settings.method(ctx)) }
    var showCalculationMethods by remember { mutableStateOf(false) }

    if (showCalculationMethods) {
        val methods = PrayerCalculationMethods.all.map { it.id to "${it.label} · ${it.authority}" }
        AlertDialog(
            onDismissRequest = { showCalculationMethods = false },
            title = { Text(tr("Prayer calculation method")) },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    methods.forEach { (value, label) ->
                        TextButton(
                            onClick = {
                                calculationMethod = value
                                Settings.setMethod(ctx, value)
                                ctx.getSharedPreferences("siraj_prayer_profile", Context.MODE_PRIVATE).edit().putBoolean("method_manual", true).apply()
                                PrayerReminderScheduler.scheduleAllForToday(ctx)
                                showCalculationMethods = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (calculationMethod == value) "✓  $label" else label)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCalculationMethods = false }) { Text(tr("Close")) }
            }
        )
    }


    Column(
        Modifier.fillMaxSize().background(JannahColors.Cream)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
    ) {
        com.jannahos.ui.kit.PageTitle(
            title = tr("Settings"),
            eyebrow = "SIRAJ",
            subtitle = tr("Prayer times, your masjid and alerts."),
            onBack = onBack
        )

        com.jannahos.ui.kit.SectionLabel(tr("Language"))
        com.jannahos.ui.LanguagePicker(Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
        com.jannahos.ui.kit.SectionLabel(tr("Prayer"))
        ListRow(tr("City"), if (cityName.isBlank()) tr("Not set") else cityName) { showCityPicker = true }
        ListRow(tr("Calculation method"), calculationMethodLabel(calculationMethod)) { showCalculationMethods = true }
        Divider()
        com.jannahos.ui.kit.SectionLabel(tr("Your masjid"))
        com.jannahos.ui.screens.PrayerProfileSection()
        Divider()
        var alertStyle by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(PrayerVibration.style(ctx)) }
        var pickingStyle by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
        ListRow(tr("Alert style"), tr("{0}. Strong at adhan, shorter for reminders.", alertStyle.label)) { pickingStyle = true }
        if (pickingStyle) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { pickingStyle = false; PrayerVibration.stop(ctx) },
                title = { Text(tr("Alert style")) },
                text = {
                    Column {
                        Text(tr("Tap one to feel it."),
                            style = com.jannahos.ui.theme.JannahType.caption, color = com.jannahos.ui.theme.JannahColors.Muted)
                        PrayerVibration.Style.values().forEach { st ->
                            Column(Modifier.fillMaxWidth().clickable {
                                alertStyle = st
                                PrayerVibration.setStyle(ctx, st)
                                PrayerVibration.stop(ctx)
                                PrayerVibration.play(ctx, PrayerVibration.Strength.FULL, st)
                            }.padding(vertical = 10.dp)) {
                                Text(st.label, style = com.jannahos.ui.theme.JannahType.body,
                                    color = if (st == alertStyle) com.jannahos.ui.theme.JannahColors.Orange else com.jannahos.ui.theme.JannahColors.Ink)
                                Text(st.description, style = com.jannahos.ui.theme.JannahType.caption, color = com.jannahos.ui.theme.JannahColors.Muted)
                            }
                        }
                    }
                },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = { pickingStyle = false; PrayerVibration.stop(ctx) }) { Text(tr("Done")) }
                }
            )
        }
        Divider()
        com.jannahos.ui.kit.SectionLabel(tr("Sound"))
        com.jannahos.ui.screens.SoundSection()
        com.jannahos.ui.kit.SectionLabel(tr("During prayer"))
        com.jannahos.ui.screens.PrayerWindowSection()
        com.jannahos.ui.kit.SectionLabel(tr("Tahajjud"))
        com.jannahos.ui.screens.TahajjudSection()
        com.jannahos.ui.kit.SectionLabel(tr("Where I'll pray"))
        PrayerPlan.Editor()
        com.jannahos.ui.kit.SectionLabel(tr("Strictness"))
        com.jannahos.ui.screens.StrictnessSection()
        com.jannahos.ui.kit.SectionLabel(tr("What SIRAJ has learned"))
        com.jannahos.ui.screens.LearningSection()
        com.jannahos.ui.kit.SectionLabel(tr("Check everything works"))
        com.jannahos.ui.screens.HealthSection()
        // Android 14+ may need this switched on for the prayer screen to appear when locked.
        if (android.os.Build.VERSION.SDK_INT >= 34) {
            val nm = ctx.getSystemService(android.app.NotificationManager::class.java)
            if (nm != null && !nm.canUseFullScreenIntent()) {
                ListRow(tr("Show the prayer screen when locked"), tr("Allow full-screen alerts so adhan lights up your phone")) {
                    runCatching {
                        ctx.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                            android.net.Uri.parse("package:${ctx.packageName}")))
                    }
                }
            }
        }
        ListRow(tr("Test the prayer alert"), tr("Fires in 10 seconds: lock your phone and watch it appear")) {
            val intent = Intent(ctx, PrayerReminderReceiver::class.java).apply {
                putExtra("prayer", "Fajr (Test)")
                putExtra("type", "test")
            }
            val pi = android.app.PendingIntent.getBroadcast(ctx, 7302, intent,
                android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT)
            val am = ctx.getSystemService(android.app.AlarmManager::class.java)
            val at = System.currentTimeMillis() + 10_000L
            runCatching {
                if (android.os.Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms())
                    am.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, at, pi)
                else am.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, at, pi)
            }
            android.widget.Toast.makeText(ctx, tr("Lock your phone now. The test alert comes in 10 seconds."), android.widget.Toast.LENGTH_LONG).show()
        }

        com.jannahos.ui.kit.SectionLabel(tr("System"))
        ListRow(tr("Permissions & alarms"), tr("Notifications, exact alarms, battery"), showDivider = false) { showPermissions = true }

        Spacer(Modifier.height(48.dp))
    }
}

@Composable
private fun ListRow(title: String, subtitle: String, toggle: Boolean? = null, showDivider: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = JannahType.body.copy(fontWeight = FontWeight.Medium), color = JannahColors.Ink)
            Text(subtitle, style = JannahType.caption, color = JannahColors.Muted)
        }
        if (toggle != null) {
            androidx.compose.material3.Switch(
                checked = toggle,
                onCheckedChange = { onClick() },
                colors = androidx.compose.material3.SwitchDefaults.colors(
                    checkedTrackColor = JannahColors.Orange,
                    checkedThumbColor = JannahColors.OnOrange
                )
            )
        } else {
            Text("\u203A", fontSize = 22.sp, color = JannahColors.Faint)
        }
    }
    if (showDivider) Divider()
}

@Composable
private fun Divider() {
    androidx.compose.material3.HorizontalDivider(color = JannahColors.Divider, modifier = Modifier.padding(horizontal = 24.dp))
}


private fun calculationMethodLabel(value: String): String = PrayerCalculationMethods.label(value)
