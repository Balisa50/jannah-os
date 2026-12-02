package com.jannahos.ui.screens

import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jannahos.PrayerReminderScheduler
import com.jannahos.SalahScheduler
import com.jannahos.Settings
import com.jannahos.siraj.prayer.IqamahRule
import com.jannahos.siraj.prayer.PrayerProfile
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahType
import java.util.Calendar
import java.util.Date

private val names = mapOf(
    "fajr" to "Fajr", "dhuhr" to "Dhuhr", "asr" to "Asr", "maghrib" to "Maghrib",
    "isha" to "Isha", PrayerProfile.JUMUAH to "Jumu'ah"
)

/**
 * "Your masjid": match SIRAJ to the timetable on your masjid's wall.
 * Per-prayer minute adjustment of the adhan, and iqamah as a fixed time
 * (e.g. Isha 7:10) or minutes after adhan. Every alarm reschedules at once.
 */
@Composable
fun PrayerProfileSection() {
    val ctx = LocalContext.current
    var version by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<String?>(null) }
    var hanafi by remember { mutableStateOf(PrayerProfile.hanafiAsr(ctx)) }
    val clock = remember { android.text.format.DateFormat.getTimeFormat(ctx) }
    val times = remember(version) {
        runCatching { SalahScheduler.todayTimes(ctx, Settings.lat(ctx), Settings.lon(ctx)) }.getOrDefault(emptyMap())
    }
    fun changed() {
        version++
        runCatching { PrayerReminderScheduler.scheduleAllForToday(ctx) }
    }

    Column {
        Text(
            "Match your masjid. Set iqamah as it appears on the board, and nudge any adhan by a minute or two if your local timetable differs.",
            style = JannahType.caption, color = JannahColors.Muted,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
        )
        (PrayerProfile.PRAYERS + PrayerProfile.JUMUAH).forEach { key ->
            val adhan = times[if (key == PrayerProfile.JUMUAH) "dhuhr" else key]
            val adj = remember(version) { PrayerProfile.adjustment(ctx, key) }
            val rule = remember(version) { PrayerProfile.iqamahRule(ctx, key) }
            Row(
                Modifier.fillMaxWidth().clickable { editing = key }.padding(horizontal = 24.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(names[key].orEmpty(), style = JannahType.body.copy(fontWeight = FontWeight.Medium), color = JannahColors.Ink,
                    modifier = Modifier.width(84.dp))
                Column(Modifier.weight(1f)) {
                    if (key != PrayerProfile.JUMUAH) {
                        Text(
                            (adhan?.let { clock.format(Date(it)) } ?: "–") + if (adj != 0) "  (${if (adj > 0) "+" else ""}$adj)" else "",
                            style = JannahType.caption, color = JannahColors.Muted
                        )
                    } else {
                        Text("Fridays", style = JannahType.caption, color = JannahColors.Muted)
                    }
                }
                Text("Iqamah ${ruleText(rule, adhan, clock)}", style = JannahType.caption.copy(fontWeight = FontWeight.SemiBold),
                    color = JannahColors.OrangeDeep)
            }
            HorizontalDivider(color = JannahColors.Divider, modifier = Modifier.padding(horizontal = 24.dp))
        }
        Row(
            Modifier.fillMaxWidth().clickable {
                hanafi = !hanafi; PrayerProfile.setHanafiAsr(ctx, hanafi); changed()
            }.padding(horizontal = 24.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Hanafi Asr", style = JannahType.body.copy(fontWeight = FontWeight.Medium), color = JannahColors.Ink)
                Text("Later Asr (shadow twice the length). Off follows the Shafi'i, Maliki and Hanbali time.",
                    style = JannahType.caption, color = JannahColors.Muted)
            }
            Switch(checked = hanafi, onCheckedChange = { hanafi = it; PrayerProfile.setHanafiAsr(ctx, it); changed() },
                colors = SwitchDefaults.colors(checkedTrackColor = JannahColors.Orange, checkedThumbColor = JannahColors.OnOrange))
        }
    }

    editing?.let { key ->
        PrayerEditDialog(key = key, onDismiss = { editing = null; changed() })
    }
}

private fun ruleText(rule: IqamahRule, adhan: Long?, clock: java.text.DateFormat): String = when (rule) {
    is IqamahRule.AtTime -> {
        val c = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, rule.hour); set(Calendar.MINUTE, rule.minute) }
        clock.format(c.time)
    }
    is IqamahRule.After -> adhan?.let { clock.format(Date(it + rule.minutes * 60_000L)) + " (+${rule.minutes})" } ?: "+${rule.minutes} min"
}

@Composable
private fun PrayerEditDialog(key: String, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var adj by remember { mutableIntStateOf(PrayerProfile.adjustment(ctx, key)) }
    var rule by remember { mutableStateOf(PrayerProfile.iqamahRule(ctx, key)) }

    fun save() {
        if (key != PrayerProfile.JUMUAH) PrayerProfile.setAdjustment(ctx, key, adj)
        PrayerProfile.setIqamahRule(ctx, key, rule)
    }

    AlertDialog(
        onDismissRequest = { save(); onDismiss() },
        title = { Text(names[key].orEmpty(), style = JannahType.title, color = JannahColors.Ink) },
        text = {
            Column {
                if (key != PrayerProfile.JUMUAH) {
                    Text("ADHAN ADJUSTMENT", style = JannahType.eyebrow, color = JannahColors.OrangeDeep)
                    Spacer(Modifier.height(8.dp))
                    Stepper("${if (adj > 0) "+" else ""}$adj min", { adj = (adj - 1).coerceAtLeast(-30) }, { adj = (adj + 1).coerceAtMost(30) })
                    Spacer(Modifier.height(20.dp))
                }
                Text("IQAMAH", style = JannahType.eyebrow, color = JannahColors.OrangeDeep)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("After adhan", rule is IqamahRule.After) { if (rule !is IqamahRule.After) rule = IqamahRule.After(15) }
                    Chip("Fixed time", rule is IqamahRule.AtTime) {
                        val now = (rule as? IqamahRule.AtTime)
                        TimePickerDialog(ctx, { _, h, m -> rule = IqamahRule.AtTime(h, m) },
                            now?.hour ?: 19, now?.minute ?: 0, android.text.format.DateFormat.is24HourFormat(ctx)).show()
                    }
                }
                Spacer(Modifier.height(12.dp))
                when (val r = rule) {
                    is IqamahRule.After -> Stepper("${r.minutes} min after adhan",
                        { rule = IqamahRule.After((r.minutes - 1).coerceAtLeast(1)) },
                        { rule = IqamahRule.After((r.minutes + 1).coerceAtMost(180)) })
                    is IqamahRule.AtTime -> Text("Every day at ${r.label()}. Tap Fixed time to change.",
                        style = JannahType.bodySmall, color = JannahColors.Body)
                }
            }
        },
        confirmButton = { TextButton(onClick = { save(); onDismiss() }) { Text("Save", color = JannahColors.OrangeDeep) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = JannahColors.Muted) } },
        containerColor = JannahColors.Surface
    )
}

@Composable
private fun Stepper(label: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        StepButton("−", onMinus)
        Text(label, style = JannahType.body.copy(fontWeight = FontWeight.SemiBold), color = JannahColors.Ink,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
        StepButton("+", onPlus)
    }
}

@Composable
private fun StepButton(label: String, onClick: () -> Unit) {
    Text(label, style = JannahType.title, color = JannahColors.Ink,
        modifier = Modifier.clip(RoundedCornerShape(50)).border(1.dp, JannahColors.Border, RoundedCornerShape(50))
            .clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 6.dp))
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(label, style = JannahType.caption, color = if (selected) JannahColors.Cream else JannahColors.Ink,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (selected) JannahColors.Ink else JannahColors.Surface)
            .border(1.dp, if (selected) JannahColors.Ink else JannahColors.Border, RoundedCornerShape(50))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp))
}
