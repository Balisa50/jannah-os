package com.jannahos

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
    // Fajr walk: the ring stops only after this many rhythmic steps (or the safe fallback).
    private var detector = StepDetector()
    private var steps by mutableIntStateOf(0)
    private var walkMode by mutableStateOf(false)
    private var walked by mutableStateOf(false)

    // State, so a new prayer's alert replaces what is on screen straight away.
    private var prayer by mutableStateOf("Fajr")
    private var adhanAt by mutableLongStateOf(0L)
    private var iqamahAt by mutableLongStateOf(0L)
    private var endsAt by mutableLongStateOf(0L)
    private var ending by mutableStateOf(false)
    private var openedAt by mutableLongStateOf(0L)

    private fun load(i: android.content.Intent) {
        prayer = i.getStringExtra("prayer") ?: "Fajr"
        adhanAt = i.getLongExtra(PrayerReminderReceiver.EXTRA_ADHAN_AT, 0L)
        iqamahAt = i.getLongExtra(PrayerReminderReceiver.EXTRA_IQAMAH_AT, 0L)
        endsAt = i.getLongExtra(PrayerReminderReceiver.EXTRA_ENDS_AT, 0L)
        ending = i.getBooleanExtra(EXTRA_ENDING, false)
        openedAt = System.currentTimeMillis()
        detector = StepDetector(); steps = 0; walked = false
        val sensors = getSystemService(android.hardware.SensorManager::class.java)
        sensors?.unregisterListener(this)
        val accel = sensors?.getDefaultSensor(android.hardware.Sensor.TYPE_ACCELEROMETER)
        // Only the wake-up itself asks for the walk, not Fajr's later cards.
        walkMode = prayer == "Fajr" && !ending && accel != null && !SalahFlow.responded(this, adhanAt) &&
            ((adhanAt > 0 && SalahFlow.fajrWalk(this)) || i.getBooleanExtra(EXTRA_WALK_TEST, false))
        if (walkMode) sensors?.registerListener(this, accel, android.hardware.SensorManager.SENSOR_DELAY_GAME)
    }

    override fun onSensorChanged(e: android.hardware.SensorEvent) {
        if (!walkMode || walked) return
        steps = detector.add(e.timestamp / 1_000_000, e.values[0], e.values[1], e.values[2])
        if (steps >= SalahFlow.FAJR_STEPS) {
            walked = true
            stopVibration()
            if (adhanAt > 0) SalahFlow.respond(this, adhanAt)
        }
    }

    override fun onAccuracyChanged(sensor: android.hardware.Sensor?, accuracy: Int) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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

        load(intent)

        setContent {
            JannahTheme {
                // A live countdown to iqamah (to the second).
                var now by remember { androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis()) }
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    while (true) {
                        kotlinx.coroutines.delay(1_000)
                        now = System.currentTimeMillis()
                        // This prayer's time is over: never keep showing it into the next one.
                        if (endsAt in 1..now) { finishAndRemoveTask(); break }
                    }
                }
                Column(
                    Modifier.fillMaxSize().background(com.jannahos.ui.theme.JannahColors.Cream)
                        .verticalScroll(rememberScrollState()).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(if (prayer == "Test") tr("Test alert") else if (ending) tr("{0} is ending", prayer) else tr("{0} is now", prayer), fontFamily = com.jannahos.ui.theme.Serif, fontSize = 44.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, color = com.jannahos.ui.theme.JannahColors.Ink)
                    val target = if (ending) endsAt else iqamahAt
                    if (target > now) {
                        Spacer(Modifier.height(12.dp))
                        Text(if (ending) tr("Time left") else tr("Iqamah in"), style = JannahType.caption, color = Color.White.copy(alpha = 0.6f))
                        Text(SalahClock.hms(target - now), style = JannahType.hero, fontSize = 56.sp,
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
                        if (now - openedAt > 60_000L) {
                            Spacer(Modifier.height(32.dp))
                            var holding by remember { mutableStateOf(false) }
                            LaunchedEffect(holding) {
                                if (holding) { kotlinx.coroutines.delay(5_000); stopVibration(); finishAndRemoveTask() }
                            }
                            Text(if (holding) tr("Keep holding…") else tr("Can't walk? Hold 5 seconds"),
                                style = JannahType.caption, color = Color.White.copy(alpha = 0.6f), textAlign = TextAlign.Center,
                                modifier = Modifier.clip(RoundedCornerShape(50)).background(JannahColors.Card)
                                    .pointerInput(Unit) {
                                        detectTapGestures(onPress = { holding = true; tryAwaitRelease(); holding = false })
                                    }.padding(horizontal = 18.dp, vertical = 14.dp))
                        }
                        return@Column
                    }
                    if (walked) {
                        Text(tr("You're up. Make wudu."), style = JannahType.title, color = JannahColors.Ink, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(24.dp))
                    }
                    Box(
                        Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(50))
                            .background(JannahColors.Orange)
                            .pressClickable {
                                if (adhanAt > 0) SalahFlow.respond(this@PrayerAlarmActivity, adhanAt)
                                stopVibration()
                                SalahFlow.follower(this@PrayerAlarmActivity, prayer, adhanAt, iqamahAt)?.let {
                                    runCatching { androidx.core.content.ContextCompat.startForegroundService(this@PrayerAlarmActivity, it) }
                                }
                                finishAndRemoveTask()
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

    private fun stopVibration() {
        PrayerVibration.stop(this)
        PrayerSound.stop(this)
        PrayerNotifications.clear(this, prayer)
    }

    /** Another alert while this screen is still up, e.g. Isha over Maghrib: show the new one. */
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        load(intent)
    }

    override fun onDestroy() {
        getSystemService(android.hardware.SensorManager::class.java)?.unregisterListener(this)
        // A Fajr walk alarm keeps ringing (up to 10 minutes) if the screen is closed without walking.
        if (isFinishing && (!walkMode || walked)) stopVibration()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_WALK_TEST = "walk_test"
        /** The last warning before this prayer's time runs out. */
        const val EXTRA_ENDING = "ending"
    }
}
