package com.jannahos.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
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
                    when (step) { 0 -> "Begin"; 3 -> "Choose my city"; else -> "Continue" },
                    style = JannahType.button.copy(fontSize = 16.sp), color = com.jannahos.ui.theme.JannahColors.OnOrange
                )
            }
            if (step > 0) {
                Text(
                    "Back", style = JannahType.button, color = JannahColors.Muted, textAlign = TextAlign.Center,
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
        Text("سِرَاج", fontFamily = Amiri, fontSize = 88.sp, lineHeight = 110.sp, color = JannahColors.Orange,
            textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
        Text("SIRAJ", style = JannahType.eyebrow.copy(fontSize = 16.sp, letterSpacing = 8.sp), color = JannahColors.Muted,
            textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(48.dp))
        Text("A lamp for your day,\narranged around salah.", style = JannahType.display.copy(fontWeight = FontWeight.Light),
            color = JannahColors.Ink)
    }
}

@Composable
private fun OutsideTheApp() {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
        Text("It works where\nyou already are.", style = JannahType.display.copy(fontWeight = FontWeight.Light), color = JannahColors.Ink)
        Spacer(Modifier.height(32.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Line(Icons.Default.Notifications, "Prayer on your lock screen", "A live countdown to adhan and iqamah, and a strong buzz 15 minutes before.")
            Line(Icons.Default.PlayArrow, "Pray now, from anywhere", "A quick tile and a home-screen button. Notifications wait while you pray.")
            Line(Icons.Default.Edit, "Quran and hadith in any app", "Select 2:255 in any chat, tap SIRAJ, and the ayah drops in.")
        }
        Spacer(Modifier.height(32.dp))
        Text("No streaks. No scores. Nothing leaves your phone unless you choose.",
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
        Text("What should\nSIRAJ call you?", style = JannahType.display.copy(fontWeight = FontWeight.Light), color = JannahColors.Ink)
        Spacer(Modifier.height(8.dp))
        Text("Optional. It stays on this phone.", style = JannahType.bodySmall, color = JannahColors.Muted)
        Spacer(Modifier.height(28.dp))
        OutlinedTextField(
            value = current, onValueChange = onChange, label = { Text("Name") },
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
        Text("Where do\nyou pray?", style = JannahType.display.copy(fontWeight = FontWeight.Light), color = JannahColors.Ink)
        Spacer(Modifier.height(16.dp))
        Text("Pick your city once. SIRAJ works out every prayer time on your phone and never tracks where you go.",
            style = JannahType.body, color = JannahColors.Body)
        Spacer(Modifier.height(10.dp))
        Text("You can set your masjid's iqamah times later.", style = JannahType.bodySmall, color = JannahColors.Muted)
    }
}
