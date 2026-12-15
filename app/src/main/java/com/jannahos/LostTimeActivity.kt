package com.jannahos

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahTheme
import com.jannahos.ui.theme.JannahType
import com.jannahos.ui.theme.Serif
import kotlinx.coroutines.delay

/**
 * Shown when a prayer's time ended with no answer: how long it has been since it began,
 * and one compulsory, tap-only question, "what happened?". Gentle, never shaming; "I did
 * pray" is always there so nobody is stuck. The answer stays on the phone and teaches
 * SIRAJ how to help next time.
 */
class LostTimeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Over the lock screen, but it doesn't turn the screen on: it waits for you to wake.
        if (Build.VERSION.SDK_INT >= 27) setShowWhenLocked(true)
        val pending = PrayerLog.pending(this)
        if (pending == null) { finish(); return }

        setContent {
            JannahTheme {
                var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
                var answered by remember { mutableStateOf<PrayerLog.Reason?>(null) }
                LaunchedEffect(Unit) { while (true) { delay(1_000); now = System.currentTimeMillis() } }
                // The question is compulsory: back does nothing until it is answered.
                BackHandler(enabled = answered == null) { }

                Column(
                    Modifier.fillMaxSize().background(JannahColors.Cream).verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 36.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val prayer = pending.prayer.ifBlank { tr("the prayer") }
                    if (answered == null) {
                        Text(tr("{0} began", prayer), style = JannahType.body, color = JannahColors.Muted)
                        Text(SalahClock.hms(now - pending.adhanAt) + tr(" ago"), fontFamily = Serif, fontSize = 44.sp,
                            color = JannahColors.Ink)
                        Text(tr("The time for {0} has passed. That's all right; what matters is the next one.", prayer),
                            style = JannahType.body, color = JannahColors.Body)
                        Spacer(Modifier.height(10.dp))
                        Text(tr("What happened?"), style = JannahType.title, color = JannahColors.Ink)
                        PrayerLog.Reason.values().forEach { r ->
                            Choice(r.label) {
                                PrayerLog.recordMiss(this@LostTimeActivity, pending.prayer, pending.adhanAt, r)
                                answered = r
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Choice(tr("I did pray"), strong = true) {
                            PrayerLog.prayedAfterAll(this@LostTimeActivity)
                            finish()
                        }
                    } else {
                        Text(tr("Thank you for being honest."), style = JannahType.title, color = JannahColors.Ink)
                        Text(
                            when (answered) {
                                PrayerLog.Reason.ASLEEP -> "SIRAJ will make the wake-up for $prayer stronger."
                                PrayerLog.Reason.WORK -> "SIRAJ will remind you earlier for $prayer."
                                PrayerLog.Reason.FORGOT -> "SIRAJ will remind you earlier and more often."
                                else -> tr("SIRAJ will keep helping you with {0}.", prayer)
                            } + tr(" You can still make it up now."),
                            style = JannahType.body, color = JannahColors.Body
                        )
                        Spacer(Modifier.height(12.dp))
                        Choice(tr("Close"), strong = true) { finish() }
                    }
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun Choice(label: String, strong: Boolean = false, onClick: () -> Unit) {
        Text(
            label,
            style = JannahType.body.copy(fontWeight = if (strong) FontWeight.SemiBold else FontWeight.Normal),
            color = if (strong) JannahColors.OnOrange else JannahColors.Ink,
            textAlign = TextAlign.Start,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                .background(if (strong) JannahColors.Orange else JannahColors.Card)
                .clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 16.dp)
        )
    }
}
