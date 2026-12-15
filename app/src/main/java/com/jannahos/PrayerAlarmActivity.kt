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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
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

class PrayerAlarmActivity : ComponentActivity(), android.hardware.SensorEventListener {
    private var vibrator: Vibrator? = null

    // Fajr walk: the ring stops only after this many rhythmic steps (or the safe fallback).
    private val detector = StepDetector()
    private var steps by mutableIntStateOf(0)
    private var walkMode = false
    private var walked by mutableStateOf(false)

    override fun onSensorChanged(e: android.hardware.SensorEvent) {
        if (!walkMode || walked) return
        steps = detector.add(e.timestamp / 1_000_000, e.values[0], e.values[1], e.values[2])
        if (steps >= SalahFlow.FAJR_STEPS) {
            walked = true
            stopVibration()
            val adhanAt = intent.getLongExtra(PrayerReminderReceiver.EXTRA_ADHAN_AT, 0L)
            if (adhanAt > 0) SalahFlow.respond(this, adhanAt)
        }
    }

    override fun onAccuracyChanged(sensor: android.hardware.Sensor?, accuracy: Int) {}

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
        val sensors = getSystemService(android.hardware.SensorManager::class.java)
        val accel = sensors?.getDefaultSensor(android.hardware.Sensor.TYPE_ACCELEROMETER)
        walkMode = prayer == "Fajr" && accel != null &&
            ((adhanAt > 0 && SalahFlow.fajrWalk(this)) || intent.getBooleanExtra(EXTRA_WALK_TEST, false))
        if (walkMode) sensors?.registerListener(this, accel, android.hardware.SensorManager.SENSOR_DELAY_GAME)
        val openedAt = System.currentTimeMillis()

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
                    Spacer(Modifier.height(48.dp))
                    if (walkMode && !walked) {
                        Text(tr("Walk to stop the alarm"), style = JannahType.title, color = JannahColors.Ink, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(8.dp))
                        Text(tr("{0} of {1} steps", steps, SalahFlow.FAJR_STEPS), style = JannahType.body, color = JannahColors.Muted)
                        Spacer(Modifier.height(12.dp))
                        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(JannahColors.Border)) {
                            Box(Modifier.fillMaxWidth((steps.toFloat() / SalahFlow.FAJR_STEPS).coerceIn(0f, 1f)).height(8.dp)
                                .clip(RoundedCornerShape(50)).background(JannahColors.Orange))
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(tr("Get up and walk with the phone in your hand or pocket."), style = JannahType.caption,
                            color = JannahColors.Muted, textAlign = TextAlign.Center)
                        if (now - openedAt > 60_000L) {
                            Spacer(Modifier.height(32.dp))
                            var holding by remember { mutableStateOf(false) }
                            LaunchedEffect(holding) {
                                if (holding) { kotlinx.coroutines.delay(5_000); stopVibration(); finishAndRemoveTask() }
                            }
                            Text(if (holding) tr("Keep holding…") else tr("Can't walk right now? Hold 5 seconds"),
                                style = JannahType.caption, color = Color.White.copy(alpha = 0.6f), textAlign = TextAlign.Center,
                                modifier = Modifier.clip(RoundedCornerShape(50)).background(JannahColors.Card)
                                    .pointerInput(Unit) {
                                        detectTapGestures(onPress = { holding = true; tryAwaitRelease(); holding = false })
                                    }.padding(horizontal = 18.dp, vertical = 14.dp))
                        }
                        return@Column
                    }
                    if (walked) {
                        Text(tr("You're up. Make wudu and pray."), style = JannahType.title, color = JannahColors.Ink, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(24.dp))
                    }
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
        getSystemService(android.hardware.SensorManager::class.java)?.unregisterListener(this)
        // A Fajr walk alarm keeps ringing (up to 10 minutes) if the screen is closed without walking.
        if (!walkMode || walked) stopVibration()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_WALK_TEST = "walk_test"
    }
}
