package com.jannahos.ui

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
import com.jannahos.R
import com.jannahos.Settings
import com.jannahos.ui.screens.CityPickerScreen
import com.jannahos.ui.screens.GirihPattern
import com.jannahos.ui.screens.PermissionSetupScreen
import com.jannahos.ui.theme.*

private val Amiri = FontFamily(Font(R.font.amiri_quran))

/** Onboarding walks through a day: each step is lit like the next prayer. */
private val stepTones = listOf(PrayerTone.Fajr, PrayerTone.Dhuhr, PrayerTone.Asr, PrayerTone.Maghrib)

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

    if (step == 4) {
        PermissionSetupScreen(onAllSet = {
            Settings.setDisplayName(ctx, name)
            onDone()
        })
        return
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(JannahColors.Cream)) {
        val density = LocalDensity.current
        val w = with(density) { maxWidth.toPx() }
        val h = with(density) { maxHeight.toPx() }
        Crossfade(targetState = stepTones[step.coerceIn(0, 3)], animationSpec = tween(700), label = "tone") { tone ->
            Box(Modifier.fillMaxSize().background(tone.brush(w, h)))
        }
        GirihPattern(Modifier.fillMaxSize())

        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp),
        ) {
            Spacer(Modifier.height(36.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(4) { i ->
                    Box(Modifier.size(if (i == step) 24.dp else 6.dp, 6.dp).clip(CircleShape)
                        .background(Color.White.copy(alpha = if (i <= step) 1f else 0.35f)))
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
                modifier = Modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(50)).background(Color.White)
                    .pressClickable {
                        if (step == 3) showCityPicker = true
                        else step++
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    when (step) { 0 -> "Begin"; 3 -> "Choose my city"; else -> "Continue" },
                    style = JannahType.button.copy(fontSize = 16.sp), color = Color(0xFF140D0A)
                )
            }
            if (step > 0) {
                Text(
                    "Back", style = JannahType.button, color = Color.White.copy(alpha = 0.75f), textAlign = TextAlign.Center,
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
        Text("سِرَاج", fontFamily = Amiri, fontSize = 88.sp, lineHeight = 110.sp, color = Color.White,
            textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
        Text("SIRAJ", style = JannahType.eyebrow.copy(fontSize = 16.sp, letterSpacing = 8.sp), color = Color.White,
            textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(48.dp))
        Text("A lamp for your day,\narranged around salah.", style = JannahType.display.copy(fontWeight = FontWeight.Light),
            color = Color.White)
    }
}

@Composable
private fun OutsideTheApp() {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
        Text("It works where\nyou already are.", style = JannahType.display.copy(fontWeight = FontWeight.Light), color = Color.White)
        Spacer(Modifier.height(32.dp))
        Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
            Line("Pray now, from anywhere", "A home-screen button and a quick tile. Notifications wait while you pray.")
            Line("Speak, from any app", "Hold the home button and ask. Religious answers come with their sources.")
            Line("Summon an ayah into any chat", "Type 2:255, select it, tap SIRAJ.")
        }
        Spacer(Modifier.height(32.dp))
        Text("No streaks. No scores. Nothing leaves your phone unless you choose.",
            style = JannahType.bodySmall, color = Color.White.copy(alpha = 0.8f))
    }
}

@Composable
private fun Line(title: String, desc: String) {
    Column {
        Text(title, style = JannahType.body.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold), color = Color.White)
        Spacer(Modifier.height(2.dp))
        Text(desc, style = JannahType.bodySmall, color = Color.White.copy(alpha = 0.78f))
    }
}

@Composable
private fun AskName(current: String, onChange: (String) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
        Text("What should\nSIRAJ call you?", style = JannahType.display.copy(fontWeight = FontWeight.Light), color = Color.White)
        Spacer(Modifier.height(8.dp))
        Text("Optional. It stays on this phone.", style = JannahType.bodySmall, color = Color.White.copy(alpha = 0.78f))
        Spacer(Modifier.height(28.dp))
        OutlinedTextField(
            value = current, onValueChange = onChange, label = { Text("Name") },
            modifier = Modifier.fillMaxWidth(), singleLine = true,
            textStyle = JannahType.body.copy(fontSize = 18.sp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                focusedBorderColor = Color.White, unfocusedBorderColor = Color.White.copy(alpha = 0.5f),
                focusedLabelColor = Color.White, unfocusedLabelColor = Color.White.copy(alpha = 0.7f),
                cursorColor = Color.White
            )
        )
    }
}

@Composable
private fun AskLocation() {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        Text("Where do\nyou pray?", style = JannahType.display.copy(fontWeight = FontWeight.Light), color = Color.White)
        Spacer(Modifier.height(16.dp))
        Text("Pick your city once. SIRAJ works out every prayer time on your phone and never tracks where you go.",
            style = JannahType.body, color = Color.White.copy(alpha = 0.85f))
        Spacer(Modifier.height(10.dp))
        Text("You can set your masjid's iqamah times later.", style = JannahType.bodySmall, color = Color.White.copy(alpha = 0.7f))
    }
}
