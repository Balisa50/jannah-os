package com.jannahos

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahType

/**
 * An if-then plan per prayer ("When Asr comes in, I'll pray at the masjid"). Plans made in
 * advance are followed far more often; every reminder repeats the person's own plan back.
 */
object PrayerPlan {
    enum class Place {
        MASJID, HOME, WORK, WHEREVER;

        val label: String get() = when (this) {
            MASJID -> tr("Masjid"); HOME -> tr("Home"); WORK -> tr("Work or school"); WHEREVER -> tr("Anywhere")
        }
        val phrase: String get() = when (this) {
            MASJID -> tr("at the masjid"); HOME -> tr("at home"); WORK -> tr("at work or school"); WHEREVER -> tr("wherever you are")
        }
    }

    private const val PREFS = "siraj_plan"
    private val PRAYERS = listOf("fajr", "dhuhr", "asr", "maghrib", "isha")

    fun place(c: Context, prayer: String): Place? =
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(prayer.lowercase(), null)
            ?.let { runCatching { Place.valueOf(it) }.getOrNull() }

    fun setPlace(c: Context, prayer: String, place: Place) =
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(prayer.lowercase(), place.name).apply()

    /** Pure: the line shown on reminders. */
    fun line(prayer: String, place: Place?): String? = place?.let { tr("Your plan: pray {0} {1}.", prayer, it.phrase) }

    /** The five prayers, each with the four places to tap. */
    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    fun Editor() {
        val ctx = LocalContext.current
        var version by remember { mutableIntStateOf(0) }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            PRAYERS.forEach { key ->
                val chosen = remember(version) { place(ctx, key) }
                Column {
                    Text(tr(SalahTracker.label(key)), style = JannahType.body, color = JannahColors.Ink, modifier = Modifier.padding(bottom = 8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Place.values().forEach { p ->
                            val on = p == chosen
                            Text(p.label, style = JannahType.bodySmall, color = if (on) JannahColors.OnOrange else JannahColors.Ink,
                                modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) JannahColors.Orange else JannahColors.SurfaceAlt)
                                    .clickable { setPlace(ctx, key, p); version++ }.padding(horizontal = 14.dp, vertical = 9.dp))
                        }
                    }
                }
            }
        }
    }
}
