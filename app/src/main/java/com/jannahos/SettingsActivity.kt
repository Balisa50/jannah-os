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
import com.jannahos.FaceDownService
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

    var prayerLockOn by remember { mutableStateOf(PrayerLock.enabled(ctx)) }
    var quranLockOn by remember { mutableStateOf(QuranReadingLock.enabled(ctx)) }
    var bedtimeLockOn by remember { mutableStateOf(Settings.isBedtimeLockEnabled(ctx)) }
    var silentTahajjud by remember { mutableStateOf(Settings.isTahajjudSilent(ctx)) }
    var faceDownOn by remember { mutableStateOf(Settings.isFaceDownEnabled(ctx)) }
    var calculationMethod by remember { mutableStateOf(Settings.method(ctx)) }
    var showCalculationMethods by remember { mutableStateOf(false) }

    if (showCalculationMethods) {
        val methods = listOf(
            "MWL" to "Muslim World League",
            "EGYPT" to "Egyptian General Authority",
            "KARACHI" to "University of Islamic Sciences, Karachi",
            "UMM_AL_QURA" to "Umm al-Qura (Makkah)",
            "NORTH_AMERICA" to "ISNA / North America",
            "SINGAPORE" to "Singapore",
            "DUBAI" to "Dubai",
            "KUWAIT" to "Kuwait",
            "QATAR" to "Qatar",
        )
        AlertDialog(
            onDismissRequest = { showCalculationMethods = false },
            title = { Text("Prayer calculation method") },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    methods.forEach { (value, label) ->
                        TextButton(
                            onClick = {
                                calculationMethod = value
                                Settings.setMethod(ctx, value)
                                PrayerReminderScheduler.scheduleAllForToday(ctx)
                                if (Settings.isTahajjudEnabled(ctx)) {
                                    TahajjudScheduler.scheduleAlarm(ctx, Settings.getTahajjudOffset(ctx))
                                }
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
                TextButton(onClick = { showCalculationMethods = false }) { Text("Close") }
            }
        )
    }

    var iqamahGap by remember { mutableStateOf(Settings.getIqamahGap(ctx)) }

    Column(
        Modifier.fillMaxSize().background(JannahColors.Cream)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
    ) {
        com.jannahos.ui.kit.PageTitle(
            title = "Settings",
            eyebrow = "SIRAJ",
            subtitle = "Prayer, alerts and the locks you choose.",
            onBack = onBack
        )

        com.jannahos.ui.kit.SectionLabel("Prayer")
        ListRow("City", if (cityName.isBlank()) "Not set" else cityName) { showCityPicker = true }
        ListRow("Calculation method", calculationMethodLabel(calculationMethod)) { showCalculationMethods = true }
        Column(Modifier.padding(horizontal = 24.dp, vertical = 14.dp)) {
            Text("Iqamah after adhan", style = JannahType.body.copy(fontWeight = FontWeight.Medium), color = JannahColors.Ink)
            Text("Reminders and the lock-screen countdown follow this. Jumu'ah uses 45 minutes.", style = JannahType.caption, color = JannahColors.Muted)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 10, 15, 20, 30).forEach { m ->
                    val on = iqamahGap == m
                    Text(
                        "$m min",
                        modifier = Modifier.clip(RoundedCornerShape(50))
                            .background(if (on) JannahColors.Ink else JannahColors.Surface)
                            .border(1.dp, if (on) JannahColors.Ink else JannahColors.Border, RoundedCornerShape(50))
                            .clickable {
                                iqamahGap = m
                                Settings.setIqamahGap(ctx, m)
                                PrayerReminderScheduler.scheduleAllForToday(ctx)
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        style = JannahType.caption, color = if (on) JannahColors.Cream else JannahColors.Ink
                    )
                }
            }
        }
        Divider()
        ListRow("Test the prayer alert", "Shows the lock-screen card and vibrates now") {
            val intent = Intent(ctx, PrayerReminderReceiver::class.java).apply {
                putExtra("prayer", "Fajr (Test)")
                putExtra("type", "test")
            }
            ctx.sendBroadcast(intent)
        }

        com.jannahos.ui.kit.SectionLabel("Locks")
        ListRow("Prayer Lock", "Hard lock on apps during fard prayers", prayerLockOn) {
            prayerLockOn = !prayerLockOn
            PrayerLock.setEnabled(ctx, prayerLockOn)
        }
        ListRow("Quran reading lock", "A daily reading moment before midnight", quranLockOn) {
            quranLockOn = !quranLockOn
            QuranReadingLock.setEnabled(ctx, quranLockOn)
        }
        ListRow("Bedtime lock", "Surah al-Mulk before sleep", bedtimeLockOn) {
            bedtimeLockOn = !bedtimeLockOn
            Settings.setBedtimeLockEnabled(ctx, bedtimeLockOn)
        }
        ListRow("Face-down sleep trigger", "Turning the phone over starts the bedtime lock", faceDownOn) {
            faceDownOn = !faceDownOn
            Settings.setFaceDownEnabled(ctx, faceDownOn)
            if (faceDownOn) {
                val intent = android.content.Intent(ctx, FaceDownService::class.java)
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    ctx.startForegroundService(intent)
                } else {
                    ctx.startService(intent)
                }
            } else {
                ctx.stopService(android.content.Intent(ctx, FaceDownService::class.java))
            }
        }
        ListRow("Silent Tahajjud", "Vibrate only, no sound", silentTahajjud, showDivider = false) {
            silentTahajjud = !silentTahajjud
            Settings.setTahajjudSilent(ctx, silentTahajjud)
        }

        com.jannahos.ui.kit.SectionLabel("System")
        ListRow("Permissions & alarms", "Notifications, exact alarms, battery, Do Not Disturb", showDivider = false) { showPermissions = true }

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


private fun calculationMethodLabel(value: String): String = when (value) {
    "MWL" -> "Muslim World League"
    "EGYPT" -> "Egyptian General Authority"
    "KARACHI" -> "Karachi"
    "UMM_AL_QURA" -> "Umm al-Qura"
    "NORTH_AMERICA" -> "ISNA / North America"
    "SINGAPORE" -> "Singapore"
    "DUBAI" -> "Dubai"
    "KUWAIT" -> "Kuwait"
    "QATAR" -> "Qatar"
    else -> "Muslim World League"
}
