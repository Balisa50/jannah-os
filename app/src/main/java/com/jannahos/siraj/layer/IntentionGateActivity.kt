package com.jannahos.siraj.layer

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * The pause screen. Dark, quiet, and about the user's own words, not ours.
 * "Close" is the primary action; "Open anyway" unlocks after a short pause.
 */
class IntentionGateActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pkg = intent.getStringExtra(EXTRA_PACKAGE).orEmpty()
        val kind = intent.getStringExtra(EXTRA_WINDOW_KIND).orEmpty()
        val label = intent.getStringExtra(EXTRA_WINDOW_LABEL).orEmpty()
        val windowEnd = intent.getLongExtra(EXTRA_WINDOW_END, System.currentTimeMillis())
        val appName = runCatching {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        }.getOrDefault("this app")
        val intention = LayerSettings.intention(this)

        setContent {
            BackHandler { goHome() }
            GateScreen(
                appName = appName,
                context = IntentionGate.contextLine(kind, label, windowEnd, System.currentTimeMillis()),
                intention = intention,
                onClose = { goHome() },
                onContinue = {
                    IntentionGate.grantPass(pkg, windowEnd)
                    finish()
                }
            )
        }
    }

    private fun goHome() {
        startActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        finish()
    }

    companion object {
        const val EXTRA_PACKAGE = "package"
        const val EXTRA_WINDOW_KIND = "window_kind"
        const val EXTRA_WINDOW_LABEL = "window_label"
        const val EXTRA_WINDOW_END = "window_end"
    }
}

private val Night = Color(0xFF141010)
private val Paper = Color(0xFFF4EDE2)
private val Dim = Color(0xFF9C8F84)
private val Ember = Color(0xFFC2410C)

@Composable
private fun GateScreen(
    appName: String,
    context: String,
    intention: String,
    onClose: () -> Unit,
    onContinue: () -> Unit
) {
    var secondsLeft by remember { mutableIntStateOf(PAUSE_SECONDS) }
    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            delay(1_000)
            secondsLeft--
        }
    }
    val reveal by animateFloatAsState(if (secondsLeft == 0) 1f else 0.25f, tween(400), label = "reveal")

    Box(
        Modifier
            .fillMaxSize()
            .background(Night)
            .padding(horizontal = 32.dp, vertical = 48.dp)
    ) {
        Column(Modifier.align(Alignment.TopStart)) {
            Text("SIRAJ", color = Ember, fontSize = 12.sp, letterSpacing = 3.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            Text(context, color = Dim, fontSize = 15.sp)
        }

        Column(Modifier.align(Alignment.CenterStart), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Text(
                if (intention.isNotBlank()) "You wrote:" else "You asked SIRAJ to pause you here.",
                color = Dim, fontSize = 14.sp
            )
            if (intention.isNotBlank()) {
                Text(
                    "“$intention”",
                    color = Paper,
                    fontSize = 30.sp,
                    lineHeight = 38.sp,
                    fontFamily = com.jannahos.ui.theme.Barlow
                )
            }
            Text(
                "Do you still want to open $appName?",
                color = Paper.copy(alpha = 0.8f),
                fontSize = 16.sp
            )
        }

        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                "Close $appName",
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Ember)
                    .clickable(onClick = onClose)
                    .padding(vertical = 18.dp),
                color = Paper,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Text(
                if (secondsLeft > 0) "Open anyway in $secondsLeft" else "Open anyway",
                modifier = Modifier
                    .alpha(reveal)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = secondsLeft == 0, onClick = onContinue)
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                color = Dim,
                fontSize = 14.sp
            )
        }
    }
}

private const val PAUSE_SECONDS = 5
