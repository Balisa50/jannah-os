package com.jannahos

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jannahos.ui.pressClickable
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahTheme
import com.jannahos.ui.theme.JannahType

class PrayerAlarmActivity : ComponentActivity() {
    private var vibrator: Vibrator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        overridePendingTransition(0, 0)
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val prayer = intent.getStringExtra("prayer") ?: "Fajr"
        val adhanAt = intent.getLongExtra(PrayerReminderReceiver.EXTRA_ADHAN_AT, 0L)
        val iqamahAt = intent.getLongExtra(PrayerReminderReceiver.EXTRA_IQAMAH_AT, 0L)

        setContent {
            JannahTheme {
                // A live countdown to iqamah (to the second).
                var now by remember { androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis()) }
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    while (true) { kotlinx.coroutines.delay(1_000); now = System.currentTimeMillis() }
                }
                Column(
                    Modifier.fillMaxSize().background(com.jannahos.ui.theme.JannahColors.Cream).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(tr("PRAYER ALARM"), style = JannahType.eyebrow, color = JannahColors.Orange)
                    Spacer(Modifier.height(16.dp))
                    Text(tr("{0} is now", prayer), fontFamily = com.jannahos.ui.theme.Serif, fontSize = 48.sp, fontWeight = FontWeight.Medium, color = com.jannahos.ui.theme.JannahColors.Ink)
                    if (iqamahAt > now) {
                        Spacer(Modifier.height(12.dp))
                        Text(tr("Iqamah in"), style = JannahType.caption, color = Color.White.copy(alpha = 0.6f))
                        Text(SalahClock.hms(iqamahAt - now), fontFamily = com.jannahos.ui.theme.Barlow, fontSize = 56.sp,
                            fontWeight = FontWeight.Light, color = JannahColors.Orange)
                    }
                    Spacer(Modifier.height(24.dp))
                    Text(tr("“Verily, the prayer is enjoined on the believers at fixed hours.”"), fontFamily = com.jannahos.ui.theme.Barlow, fontStyle = FontStyle.Italic, fontSize = 18.sp, color = Color.White.copy(alpha = 0.7f), textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    Text(tr("Qur'an 4:103"), style = JannahType.caption, color = Color.White.copy(alpha = 0.4f))
                    Spacer(Modifier.height(64.dp))
                    Box(
                        Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(50))
                            .background(JannahColors.Orange)
                            .pressClickable {
                                if (adhanAt > 0) SalahFlow.respond(this@PrayerAlarmActivity, adhanAt)
                                stopVibration(); finishAndRemoveTask()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(tr("I'm going to pray"), style = JannahType.button, color = JannahColors.OnOrange, fontSize = 18.sp)
                    }
                    Spacer(Modifier.height(24.dp))
                    Text(tr("Dismiss"), style = JannahType.caption, color = Color.White.copy(alpha = 0.5f), modifier = Modifier.pressClickable {
                        stopVibration(); finishAndRemoveTask()
                    }.padding(16.dp))
                }
            }
        }
    }

    private fun startVibration() {
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        val pattern = longArrayOf(0, 1000, 500, 1000, 500, 1000)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 1))
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(pattern, 1)
        }
    }

    private fun stopVibration() {
        vibrator?.cancel()
        PrayerVibration.stop(this)
        PrayerSound.stop(this)
        // Clear the notification when the alarm is dismissed
        val notificationId = intent.getIntExtra("notification_id", -1)
        if (notificationId >= 0) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            nm.cancel(notificationId)
        }
    }

    override fun onDestroy() {
        stopVibration()
        super.onDestroy()
    }
}
