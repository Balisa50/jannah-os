package com.jannahos.ui

import com.jannahos.tr
import com.jannahos.R
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Phone
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jannahos.CityStore
import com.jannahos.Settings
import com.jannahos.ui.screens.CityPickerScreen
import com.jannahos.ui.screens.GirihPattern
import com.jannahos.ui.screens.PermissionSetupScreen
import com.jannahos.ui.theme.*

private val Amiri = FontFamily(Font(R.font.amiri_quran))

@Composable
fun OnboardingFlow(onDone: () -> Unit) {
    val ctx = LocalContext.current
    var step by remember { mutableStateOf(0) }
    var name by remember { mutableStateOf("") }
    var showCityPicker by remember { mutableStateOf(false) }

    if (showCityPicker) {
        CityPickerScreen(onBack = { showCityPicker = false }, onPicked = { c, cn ->
            CityStore.set(ctx, c, cn)
            showCityPicker = false
            step = 4
        })
        return
    }

    // Your masjid: set iqamah once (or scan the masjid's code) so every alert matches it.
    if (step == 4) {
        Column(Modifier.fillMaxSize().background(JannahColors.Cream)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Text(tr("Your masjid"), style = JannahType.display.copy(fontWeight = FontWeight.Light), color = JannahColors.Ink,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 36.dp))
                Text(tr("Set each iqamah as it is on your masjid's board. Tap a prayer to change it. Your alerts and the lock follow these times."),
                    style = JannahType.body, color = JannahColors.Muted, modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp))
                com.jannahos.ui.screens.PrayerProfileSection()
            }
            Box(
                Modifier.padding(20.dp).fillMaxWidth().height(58.dp).clip(RoundedCornerShape(18.dp)).background(JannahColors.Orange)
                    .pressClickable { step = 6 },
                contentAlignment = Alignment.Center
            ) {
                Text(tr("Continue"), style = JannahType.button.copy(fontSize = 16.sp), color = JannahColors.OnOrange)
            }
        }
        return
    }

    // If-then plan: where each prayer will be prayed.
    if (step == 6) {
        Column(Modifier.fillMaxSize().background(JannahColors.Cream)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Text(tr("Where will you pray?"), style = JannahType.display.copy(fontWeight = FontWeight.Light), color = JannahColors.Ink,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 36.dp))
                Text(tr("When each prayer comes in, where will you be? SIRAJ reminds you of your own plan."),
                    style = JannahType.body, color = JannahColors.Muted, modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp))
                com.jannahos.PrayerPlan.Editor()
            }
            Box(
                Modifier.padding(20.dp).fillMaxWidth().height(58.dp).clip(RoundedCornerShape(18.dp)).background(JannahColors.Orange)
                    .pressClickable { step = 5 },
                contentAlignment = Alignment.Center
            ) {
                Text(tr("Continue"), style = JannahType.button.copy(fontSize = 16.sp), color = JannahColors.OnOrange)
            }
        }
        return
    }

    if (step == 5) {
        PermissionSetupScreen(onAllSet = {
            Settings.setDisplayName(ctx, name)
            onDone()
        })
        return
    }

    Box(Modifier.fillMaxSize().background(JannahColors.Cream)) {
        GirihPattern(Modifier.fillMaxSize())

        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp),
        ) {
            Spacer(Modifier.height(36.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(4) { i ->
                    Box(Modifier.size(if (i == step) 24.dp else 6.dp, 6.dp).clip(CircleShape)
                        .background(if (i <= step) JannahColors.Orange else JannahColors.Border))
                }
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        val dir = if (targetState > initialState) 1 else -1
                        (slideInHorizontally(initialOffsetX = { dir * it / 4 }, animationSpec = tween(350)) + fadeIn(tween(350))) togetherWith
                            (slideOutHorizontally(targetOffsetX = { -dir * it / 4 }, animationSpec = tween(350)) + fadeOut(tween(350)))
                    },
                    label = "onboarding_transition"
                ) { currentStep ->
                    when (currentStep) {
                        0 -> Welcome()
                        1 -> OutsideTheApp()
                        2 -> AskName(name) { name = it }
                        3 -> AskLocation()
                    }
                }
            }

            Box(
                modifier = Modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(18.dp)).background(JannahColors.Orange)
                    .pressClickable {
                        if (step == 3) showCityPicker = true
                        else step++
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    when (step) { 0 -> tr("Begin"); 3 -> tr("Choose my city"); else -> tr("Continue") },
                    style = JannahType.button.copy(fontSize = 16.sp), color = com.jannahos.ui.theme.JannahColors.OnOrange
                )
            }
            if (step > 0) {
                Text(
                    tr("Back"), style = JannahType.button, color = JannahColors.Muted, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(50))
                        .pressClickable { step-- }.padding(vertical = 12.dp)
                )
            } else {
                Spacer(Modifier.height(46.dp))
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun Welcome() {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        LanguagePicker(Modifier.padding(bottom = 32.dp))
        Text("سِرَاج", fontFamily = Amiri, fontSize = 88.sp, lineHeight = 110.sp, color = JannahColors.Orange,
            textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
        Text("SIRAJ", style = JannahType.eyebrow.copy(fontSize = 16.sp, letterSpacing = 8.sp), color = JannahColors.Muted,
            textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(48.dp))
        Text(tr("A lamp for your day,\narranged around salah."), style = JannahType.display.copy(fontWeight = FontWeight.Light),
            color = JannahColors.Ink)
    }
}

@Composable
private fun OutsideTheApp() {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
        Text(tr("Every prayer,\non time."), style = JannahType.display.copy(fontWeight = FontWeight.Light), color = JannahColors.Ink)
        Spacer(Modifier.height(32.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Line(Icons.Default.LocationOn, tr("Accurate for your city"), tr("The official method for your country, worked out on your phone."))
            Line(Icons.Default.Notifications, tr("A countdown on your lock screen"), tr("30, 10 and 5 minutes before each prayer, and at adhan and iqamah."))
            Line(Icons.Default.Phone, tr("Rings like a call"), tr("Your ringtone and a strong buzz, even on silent."))
        }
        Spacer(Modifier.height(32.dp))
        Text(tr("No accounts, no tracking. Your city stays on this phone."),
            style = JannahType.bodySmall, color = JannahColors.Muted)
    }
}

@Composable
private fun Line(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, desc: String) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(JannahColors.Card).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(JannahColors.OrangeSoft), contentAlignment = Alignment.Center) {
            androidx.compose.material3.Icon(icon, contentDescription = null, tint = JannahColors.Orange, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = JannahType.body.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold), color = JannahColors.Ink)
            Spacer(Modifier.height(2.dp))
            Text(desc, style = JannahType.bodySmall, color = JannahColors.Muted)
        }
    }
}

@Composable
private fun AskName(current: String, onChange: (String) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
        Text(tr("What should\nSIRAJ call you?"), style = JannahType.display.copy(fontWeight = FontWeight.Light), color = JannahColors.Ink)
        Spacer(Modifier.height(8.dp))
        Text(tr("Optional. It stays on this phone."), style = JannahType.bodySmall, color = JannahColors.Muted)
        Spacer(Modifier.height(28.dp))
        OutlinedTextField(
            value = current, onValueChange = onChange, label = { Text(tr("Name")) },
            modifier = Modifier.fillMaxWidth(), singleLine = true,
            textStyle = JannahType.body.copy(fontSize = 18.sp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                focusedBorderColor = JannahColors.Orange, unfocusedBorderColor = JannahColors.Border,
                focusedLabelColor = JannahColors.Orange, unfocusedLabelColor = JannahColors.Muted,
                cursorColor = JannahColors.Orange
            )
        )
    }
}

@Composable
private fun AskLocation() {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        Text(tr("Where do\nyou pray?"), style = JannahType.display.copy(fontWeight = FontWeight.Light), color = JannahColors.Ink)
        Spacer(Modifier.height(16.dp))
        Text(tr("Pick your city once. SIRAJ works out every prayer time on your phone and never tracks where you go."),
            style = JannahType.body, color = JannahColors.Body)
        Spacer(Modifier.height(10.dp))
        Text(tr("You can set your masjid's iqamah times later."), style = JannahType.bodySmall, color = JannahColors.Muted)
    }
}
