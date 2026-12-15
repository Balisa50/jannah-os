package com.jannahos.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jannahos.CityStore
import com.jannahos.PrayerPlan
import com.jannahos.R
import com.jannahos.tr
import com.jannahos.ui.kit.Group
import com.jannahos.ui.kit.Kit
import com.jannahos.ui.kit.PrimaryButton
import com.jannahos.ui.screens.CityList
import com.jannahos.ui.screens.HealthRows
import com.jannahos.ui.screens.MasjidTimes
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahType

private val Amiri = FontFamily(Font(R.font.amiri_quran))
private const val LAST = 4

/** Setup, once: language, city, iqamah, where you pray, permissions. Bar and button stay put; only the middle moves. */
@Composable
fun OnboardingFlow(onDone: () -> Unit) {
    val ctx = LocalContext.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    BackHandler(enabled = step > 0) { step-- }

    Column(Modifier.fillMaxSize().background(JannahColors.Cream)) {
        Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp)) {
                if (step > 0) IconButton(onClick = { step-- }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Back"), tint = JannahColors.Ink)
                }
            }
            Spacer(Modifier.width(8.dp))
            val progress by animateFloatAsState(step / LAST.toFloat(), tween(320, easing = FastOutSlowInEasing), label = "progress")
            Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(50)).background(JannahColors.Border)) {
                Box(Modifier.fillMaxWidth(progress).height(4.dp).clip(RoundedCornerShape(50)).background(JannahColors.Orange))
            }
            Spacer(Modifier.width(16.dp))
        }

        AnimatedContent(
            targetState = step, label = "setup", modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = {
                val dir = if (targetState > initialState) SlideDirection.Start else SlideDirection.End
                (slideIntoContainer(dir, tween(320, easing = FastOutSlowInEasing)) + fadeIn(tween(220))) togetherWith
                    (slideOutOfContainer(dir, tween(320, easing = FastOutSlowInEasing)) + fadeOut(tween(160)))
            }
        ) { s ->
            when (s) {
                0 -> Welcome()
                1 -> Step(tr("Your city"), scroll = false) { CityList(onPicked = { step = 2 }) }
                2 -> Step(tr("Your masjid's times")) { MasjidTimes() }
                3 -> Step(tr("Where will you pray?")) { Group { PrayerPlan.Editor() } }
                else -> Step(tr("Let SIRAJ reach you")) { Group { HealthRows(onCity = { step = 1 }, skipCity = true) } }
            }
        }

        PrimaryButton(
            when (step) { 0 -> tr("Begin"); LAST -> tr("Finish"); else -> tr("Continue") },
            Modifier.padding(horizontal = Kit.Gutter, vertical = 16.dp),
            enabled = step != 1 || CityStore.name(ctx).isNotBlank()
        ) { if (step == LAST) onDone() else step++ }
    }
}

@Composable
private fun Step(title: String, scroll: Boolean = true, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Text(title, style = JannahType.display, color = JannahColors.Ink, modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp))
        if (!scroll) content()
        else Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Kit.Gutter)) {
            content()
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun Welcome() {
    Column(Modifier.fillMaxSize().padding(horizontal = 28.dp), verticalArrangement = Arrangement.Center) {
        Text("سِرَاج", fontFamily = Amiri, fontSize = 84.sp, lineHeight = 120.sp, color = JannahColors.Orange)
        Spacer(Modifier.height(16.dp))
        Text(tr("Every prayer, on time."), style = JannahType.display, color = JannahColors.Ink)
        Spacer(Modifier.height(36.dp))
        LanguagePicker()
    }
}
