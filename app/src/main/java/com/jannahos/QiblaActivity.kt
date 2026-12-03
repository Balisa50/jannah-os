package com.jannahos

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jannahos.ui.kit.PageTitle
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahTheme
import com.jannahos.ui.theme.JannahType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

class QiblaActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            JannahTheme { QiblaScreen(onBack = { finish() }) }
        }
    }
}

/** Pure Qibla maths, unit-tested. */
object Qibla {
    const val KAABA_LAT = 21.4225
    const val KAABA_LON = 39.8262

    /** Initial great-circle bearing from the user to the Kaaba, degrees from true north. */
    fun bearing(lat: Double, lon: Double): Double {
        val dLon = Math.toRadians(KAABA_LON - lon)
        val lat1 = Math.toRadians(lat)
        val lat2 = Math.toRadians(KAABA_LAT)
        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }

    fun distanceKm(lat: Double, lon: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(KAABA_LAT - lat)
        val dLon = Math.toRadians(KAABA_LON - lon)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat)) * cos(Math.toRadians(KAABA_LAT)) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * r * atan2(sqrt(a), sqrt(1 - a))
    }

    /** Signed turn needed, -180..180: negative = turn left. */
    fun turn(qibla: Double, heading: Double): Double = ((qibla - heading + 540.0) % 360.0) - 180.0

    fun hint(turn: Double): String = when {
        abs(turn) <= 4 -> "You are facing the Qibla"
        turn < 0 -> "Turn left ${abs(turn).roundToInt()}°"
        else -> "Turn right ${turn.roundToInt()}°"
    }
}

@Composable
fun QiblaScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val lat = Settings.lat(ctx)
    val lon = Settings.lon(ctx)
    val hasLocation = lat != 0.0 || lon != 0.0
    val qibla = remember(lat, lon) { Qibla.bearing(lat, lon) }
    var heading by remember { mutableFloatStateOf(0f) }
    var hasCompass by remember { mutableStateOf(true) }

    DisposableEffect(Unit) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (sensor == null) {
            hasCompass = false
            onDispose { }
        } else {
            val rotation = FloatArray(9)
            val orientation = FloatArray(3)
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    SensorManager.getRotationMatrixFromVector(rotation, event.values)
                    SensorManager.getOrientation(rotation, orientation)
                    val deg = ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).toFloat()
                    // Light smoothing so the dial doesn't jitter.
                    val delta = Qibla.turn(deg.toDouble(), heading.toDouble()).toFloat()
                    heading = (heading + delta * 0.2f + 360f) % 360f
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            onDispose { sm.unregisterListener(listener) }
        }
    }

    val turn = Qibla.turn(qibla, heading.toDouble())
    val aligned = hasCompass && abs(turn) <= 4
    val dialRotation by animateFloatAsState(-heading, tween(120), label = "dial")

    Column(
        Modifier.fillMaxSize().background(if (aligned) JannahColors.Ink else JannahColors.Cream)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        PageTitle(title = "Qibla", eyebrow = "Direction to the Kaaba", onBack = onBack)
        if (!hasLocation) {
            Text("Set your city in Settings first. SIRAJ uses it to calculate the direction.",
                style = JannahType.body, color = JannahColors.Muted, modifier = Modifier.padding(24.dp))
            return@Column
        }
        Column(
            Modifier.fillMaxWidth().weight(1f).padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                if (hasCompass) Qibla.hint(turn) else "Face ${qibla.roundToInt()}° from north",
                fontFamily = com.jannahos.ui.theme.Barlow, fontSize = 28.sp, textAlign = TextAlign.Center,
                color = if (aligned) JannahColors.Orange else JannahColors.Ink
            )
            Spacer(Modifier.height(28.dp))
            Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
                val ring = if (aligned) JannahColors.Faint else JannahColors.Border
                val ink = if (aligned) JannahColors.Cream else JannahColors.Ink
                val ember = JannahColors.Orange
                Canvas(Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2f
                    val c = center
                    drawCircle(ring, radius = r * 0.96f, style = Stroke(width = 2.dp.toPx()))
                    rotate(if (hasCompass) dialRotation else 0f) {
                        // Ticks every 30°, north emphasised.
                        for (i in 0 until 12) {
                            val a = Math.toRadians(i * 30.0 - 90.0)
                            val inner = if (i == 0) r * 0.78f else r * 0.86f
                            drawLine(
                                if (i == 0) ember else ring,
                                Offset(c.x + cos(a).toFloat() * inner, c.y + sin(a).toFloat() * inner),
                                Offset(c.x + cos(a).toFloat() * r * 0.94f, c.y + sin(a).toFloat() * r * 0.94f),
                                strokeWidth = (if (i == 0) 4 else 2).dp.toPx()
                            )
                        }
                        // Qibla marker on the dial.
                        rotate(qibla.toFloat()) {
                            val path = Path().apply {
                                moveTo(c.x, c.y - r * 0.92f)
                                lineTo(c.x - r * 0.07f, c.y - r * 0.74f)
                                lineTo(c.x + r * 0.07f, c.y - r * 0.74f)
                                close()
                            }
                            drawPath(path, ember)
                            drawLine(ember.copy(alpha = 0.35f), c, Offset(c.x, c.y - r * 0.72f), strokeWidth = 2.dp.toPx())
                        }
                    }
                    // Fixed pointer: the top of the phone.
                    drawLine(ink, Offset(c.x, c.y + r * 0.2f), Offset(c.x, c.y - r * 0.55f), strokeWidth = 3.dp.toPx())
                    drawCircle(ink, radius = 6.dp.toPx(), center = c)
                }
            }
            Spacer(Modifier.height(24.dp))
            Text(
                "${qibla.roundToInt()}° from north · ${"%,d".format(Qibla.distanceKm(lat, lon).roundToInt())} km to Makkah",
                style = JannahType.caption, color = if (aligned) JannahColors.Faint else JannahColors.Muted
            )
            if (hasCompass) {
                Text("Hold the phone flat, away from metal. If it drifts, move it in a figure eight.",
                    style = JannahType.micro, color = JannahColors.Faint, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}
