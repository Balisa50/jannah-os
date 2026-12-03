package com.jannahos.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.jannahos.BedtimeActivity
import com.jannahos.R
import com.jannahos.Settings
import com.jannahos.SettingsActivity
import com.jannahos.siraj.ai.SirajProviderSettings
import com.jannahos.siraj.layer.LayerSettings
import com.jannahos.siraj.layer.PrayNow
import com.jannahos.ui.kit.Kit
import com.jannahos.ui.kit.NavRow
import com.jannahos.ui.kit.SectionLabel
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahType

@Composable
fun YouScreen(onNavigate: (String) -> Unit = {}) {
    val ctx = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        refresh++
        onPauseOrDispose { }
    }
    val name = remember(refresh) { runCatching { Settings.displayName(ctx) }.getOrDefault("") }
    val shield = remember(refresh) { LayerSettings.shieldEnabled(ctx) }
    val gate = remember(refresh) { LayerSettings.gateEnabled(ctx) }
    val praying = remember(refresh) { PrayNow.isActive(ctx) }
    val aiConnected = remember(refresh) { runCatching { SirajProviderSettings.load(ctx) != null }.getOrDefault(false) }
    val version = remember {
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull().orEmpty()
    }
    fun onOff(on: Boolean) = if (on) "On" else "Off"
    fun color(on: Boolean) = if (on) JannahColors.Success else JannahColors.Faint

    Column(Modifier.fillMaxSize().background(JannahColors.Cream).verticalScroll(rememberScrollState())) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Kit.Gutter).padding(top = 28.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("YOUR SPACE", style = JannahType.eyebrow, color = JannahColors.OrangeDeep)
                Text(if (name.isBlank()) "You" else name, fontFamily = com.jannahos.ui.theme.Barlow, fontSize = 36.sp, color = JannahColors.Ink)
            }
            Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(JannahColors.Ink)) {
                Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, modifier = Modifier.fillMaxSize())
            }
        }

        SectionLabel("The layer")
        NavRow("Pray now", "Hold notifications while you pray", if (praying) "Active" else null, JannahColors.Orange) { onNavigate("layer") }
        NavRow("Salah Shield", "Notifications wait during each prayer", onOff(shield), color(shield)) { onNavigate("layer") }
        NavRow("Intention Gate", "A pause before distracting apps", onOff(gate), color(gate), showDivider = false) { onNavigate("layer") }

        SectionLabel("Practice")
        NavRow("Morning & evening adhkar") { onNavigate("adhkar") }
        NavRow("Ramadan", "Suhoor, iftar and make-up fasts") { onNavigate("ramadan") }
        NavRow("Quran reading plan") { onNavigate("plan") }
        NavRow("Tonight", "Bedtime, Tahajjud and Surah al-Mulk") { ctx.startActivity(Intent(ctx, BedtimeActivity::class.java)) }
        NavRow("Diary") { onNavigate("diary") }
        NavRow("Letters to your future self", showDivider = false) { onNavigate("letters") }

        SectionLabel("Knowledge")
        NavRow("Search Quran and hadith", showDivider = false) { onNavigate("search") }

        SectionLabel("Intelligence")
        NavRow(
            "AI provider",
            "Optional. Free features never need it.",
            if (aiConnected) "Connected" else "Not set",
            color(aiConnected),
            showDivider = false
        ) { onNavigate("siraj_ai") }

        SectionLabel("Settings")
        NavRow("Prayer, location & alerts") { ctx.startActivity(Intent(ctx, SettingsActivity::class.java)) }
        NavRow("Backup & restore") { onNavigate("backup") }
        NavRow("About SIRAJ", showDivider = false) { onNavigate("about") }

        Column(Modifier.fillMaxWidth().padding(vertical = 36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("SIRAJ · سِرَاج", style = JannahType.caption, color = JannahColors.Faint)
            if (version.isNotBlank()) Text("Version $version · no ads, no tracking", style = JannahType.micro, color = JannahColors.Faint)
        }
        Spacer(Modifier.height(12.dp))
    }
}
