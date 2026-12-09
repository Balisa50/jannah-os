package com.jannahos.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jannahos.siraj.flow.DailyTerms
import com.jannahos.siraj.flow.DayPlan
import com.jannahos.siraj.flow.FocusUntilSalah
import com.jannahos.siraj.flow.ParkIt
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahType

/** "Around salah": the prayer-anchored prompts, each with its own off switch. */
@Composable
fun DayPlanSection() {
    val ctx = LocalContext.current
    var version by remember { mutableIntStateOf(0) }
    var pickingRole by remember { mutableStateOf(false) }
    var editingDeed by remember { mutableStateOf<String?>(null) }
    var walkDialog by remember { mutableStateOf(false) }
    val role = remember(version) { DayPlan.role(ctx) }

    Column {
        Row(Modifier.fillMaxWidth().clickable { pickingRole = true }.padding(horizontal = 24.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Your day", style = JannahType.body.copy(fontWeight = FontWeight.Medium), color = JannahColors.Ink)
                Text("A line on each adhan card for the time until the next prayer, after al-Ghazali's ordering of the day.",
                    style = JannahType.caption, color = JannahColors.Muted)
            }
            Text(role.label, style = JannahType.caption.copy(fontWeight = FontWeight.SemiBold), color = JannahColors.OrangeDeep)
        }
        HorizontalDivider(color = JannahColors.Divider, modifier = Modifier.padding(horizontal = 24.dp))
        Text("Standing deeds: one small deed after a prayer. Every ${DayPlan.CHECK_EVERY} times SIRAJ asks if it happens without the reminder, and stops prompting once it does.",
            style = JannahType.caption, color = JannahColors.Muted, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
        DayPlan.PRAYERS.forEach { key ->
            val deed = remember(version) { DayPlan.deed(ctx, key) }
            val habit = remember(version) { DayPlan.isHabit(ctx, key) }
            Row(Modifier.fillMaxWidth().clickable { editingDeed = key }.padding(horizontal = 24.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(key.replaceFirstChar { it.uppercase() }, style = JannahType.body, color = JannahColors.Ink, modifier = Modifier.width(84.dp))
                Text(
                    when {
                        deed.isBlank() -> "Add a deed"
                        habit -> "$deed · a habit now"
                        else -> deed
                    },
                    style = JannahType.caption, color = if (deed.isBlank()) JannahColors.Muted else JannahColors.Body,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        HorizontalDivider(color = JannahColors.Divider, modifier = Modifier.padding(horizontal = 24.dp))
        ToggleRow("Park it", "Before salah, note where you stopped; it comes back after.",
            remember(version) { ParkIt.enabled(ctx) }) { ParkIt.setEnabled(ctx, it); version++ }
        ToggleRow("Morning terms, evening account", "After Fajr and Isha, one line by reply. Erased after ${DailyTerms.KEEP_DAYS} days.",
            remember(version) { DailyTerms.enabled(ctx) }) { DailyTerms.setEnabled(ctx, it); version++ }
        Row(Modifier.fillMaxWidth().clickable { walkDialog = true }.padding(horizontal = 24.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Walk to the masjid", style = JannahType.body.copy(fontWeight = FontWeight.Medium), color = JannahColors.Ink)
                Text("\"Focus till salah\" (Quick Settings tile) ends this long before iqamah.", style = JannahType.caption, color = JannahColors.Muted)
            }
            Text("${remember(version) { FocusUntilSalah.walkMinutes(ctx) }} min",
                style = JannahType.caption.copy(fontWeight = FontWeight.SemiBold), color = JannahColors.OrangeDeep)
        }
    }

    if (pickingRole) {
        AlertDialog(
            onDismissRequest = { pickingRole = false },
            title = { Text("Your day") },
            text = {
                Column {
                    DayPlan.Role.values().forEach { r ->
                        Text(r.label, style = JannahType.body, color = if (r == role) JannahColors.Orange else JannahColors.Ink,
                            modifier = Modifier.fillMaxWidth().clickable {
                                DayPlan.setRole(ctx, r); pickingRole = false; version++
                            }.padding(vertical = 12.dp))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickingRole = false }) { Text("Close") } }
        )
    }

    editingDeed?.let { key ->
        var text by remember(key) { mutableStateOf(DayPlan.deed(ctx, key)) }
        AlertDialog(
            onDismissRequest = { editingDeed = null },
            title = { Text("After ${key.replaceFirstChar { it.uppercase() }}") },
            text = {
                OutlinedTextField(value = text, onValueChange = { text = it.take(80) }, singleLine = true,
                    placeholder = { Text("e.g. read one page of Quran") })
            },
            confirmButton = {
                TextButton(onClick = { DayPlan.setDeed(ctx, key, text); editingDeed = null; version++ }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { DayPlan.setDeed(ctx, key, ""); editingDeed = null; version++ }) { Text("Remove") }
            }
        )
    }

    if (walkDialog) {
        AlertDialog(
            onDismissRequest = { walkDialog = false },
            title = { Text("Walk to the masjid") },
            text = {
                Column {
                    listOf(0, 3, 5, 10, 15, 20).forEach { m ->
                        Text(if (m == 0) "I pray where I am" else "$m minutes", style = JannahType.body, color = JannahColors.Ink,
                            modifier = Modifier.fillMaxWidth().clickable {
                                FocusUntilSalah.setWalkMinutes(ctx, m); walkDialog = false; version++
                            }.padding(vertical = 12.dp))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { walkDialog = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = JannahType.body.copy(fontWeight = FontWeight.Medium), color = JannahColors.Ink)
            Text(subtitle, style = JannahType.caption, color = JannahColors.Muted)
        }
        Switch(checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = JannahColors.Orange, checkedThumbColor = JannahColors.OnOrange))
    }
}
