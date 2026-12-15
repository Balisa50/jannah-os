package com.jannahos.ui.screens

import com.jannahos.tr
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
import androidx.compose.ui.graphics.asImageBitmap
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
    "fajr" to tr("Fajr"), "dhuhr" to tr("Dhuhr"), "asr" to tr("Asr"), "maghrib" to tr("Maghrib"),
    "isha" to tr("Isha"), PrayerProfile.JUMUAH to tr("Jumu'ah")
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
            tr("Match your masjid. Set iqamah as it appears on the board, and nudge any adhan by a minute or two if your local timetable differs."),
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
                        Text(tr("Fridays"), style = JannahType.caption, color = JannahColors.Muted)
                    }
                }
                Text(tr("Iqamah {0}", ruleText(rule, adhan, clock)), style = JannahType.caption.copy(fontWeight = FontWeight.SemiBold),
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
                Text(tr("Hanafi Asr"), style = JannahType.body.copy(fontWeight = FontWeight.Medium), color = JannahColors.Ink)
                Text(tr("Later Asr (shadow twice the length). Off follows the Shafi'i, Maliki and Hanbali time."),
                    style = JannahType.caption, color = JannahColors.Muted)
            }
            Switch(checked = hanafi, onCheckedChange = { hanafi = it; PrayerProfile.setHanafiAsr(ctx, it); changed() },
                colors = SwitchDefaults.colors(checkedTrackColor = JannahColors.Orange, checkedThumbColor = JannahColors.OnOrange))
        }
        MasjidCodeRows(onApplied = { hanafi = PrayerProfile.hanafiAsr(ctx); changed() })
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
                    Text(tr("ADHAN ADJUSTMENT"), style = JannahType.eyebrow, color = JannahColors.OrangeDeep)
                    Spacer(Modifier.height(8.dp))
                    Stepper(tr("{0}{1} min", if (adj > 0) "+" else "", adj), { adj = (adj - 1).coerceAtLeast(-30) }, { adj = (adj + 1).coerceAtMost(30) })
                    Spacer(Modifier.height(20.dp))
                }
                Text("IQAMAH", style = JannahType.eyebrow, color = JannahColors.OrangeDeep)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip(tr("After adhan"), rule is IqamahRule.After) { if (rule !is IqamahRule.After) rule = IqamahRule.After(15) }
                    Chip(tr("Fixed time"), rule is IqamahRule.AtTime) {
                        val now = (rule as? IqamahRule.AtTime)
                        TimePickerDialog(ctx, { _, h, m -> rule = IqamahRule.AtTime(h, m) },
                            now?.hour ?: 19, now?.minute ?: 0, android.text.format.DateFormat.is24HourFormat(ctx)).show()
                    }
                }
                Spacer(Modifier.height(12.dp))
                when (val r = rule) {
                    is IqamahRule.After -> Stepper(tr("{0} min after adhan", r.minutes),
                        { rule = IqamahRule.After((r.minutes - 1).coerceAtLeast(1)) },
                        { rule = IqamahRule.After((r.minutes + 1).coerceAtMost(180)) })
                    is IqamahRule.AtTime -> Text(tr("Every day at {0}. Tap Fixed time to change.", r.label()),
                        style = JannahType.bodySmall, color = JannahColors.Body)
                }
            }
        },
        confirmButton = { TextButton(onClick = { save(); onDismiss() }) { Text(tr("Save"), color = JannahColors.OrangeDeep) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel"), color = JannahColors.Muted) } },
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

/** Scan a masjid's code to take its times, or share yours as a QR and a text code. */
@Composable
private fun MasjidCodeRows(onApplied: () -> Unit) {
    val ctx = LocalContext.current
    var showing by remember { mutableStateOf(false) }
    var pasting by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun applyCode(raw: String) {
        val t = com.jannahos.siraj.prayer.MasjidCode.decode(raw)
        if (t == null) { message = tr("That isn't a SIRAJ masjid code."); return }
        com.jannahos.siraj.prayer.MasjidCode.apply(ctx, t)
        onApplied()
        message = tr("Your masjid's times are set.")
    }

    CodeRow(tr("Scan masjid code"), tr("Take your masjid's iqamah times from its QR code")) {
        val scanner = com.google.mlkit.vision.codescanner.GmsBarcodeScanning.getClient(ctx,
            com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions.Builder()
                .setBarcodeFormats(com.google.mlkit.vision.barcode.common.Barcode.FORMAT_QR_CODE).build())
        scanner.startScan()
            .addOnSuccessListener { b -> b.rawValue?.let { applyCode(it) } }
            .addOnFailureListener { message = tr("Scanning isn't available. Paste the code instead.") }
    }
    CodeRow(tr("Paste masjid code"), tr("If someone sent you the code as text")) { pasting = true }
    CodeRow(tr("Share my masjid's times"), tr("Show a QR code others can scan")) { showing = true }
    message?.let {
        Text(it, style = JannahType.caption, color = JannahColors.OrangeDeep, modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp))
    }

    if (showing) {
        val code = remember { com.jannahos.siraj.prayer.MasjidCode.encode(com.jannahos.siraj.prayer.MasjidCode.current(ctx)) }
        val qr = remember(code) { qrBitmap(code, 720) }
        AlertDialog(
            onDismissRequest = { showing = false },
            title = { Text(tr("Your masjid's times")) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    if (qr != null) androidx.compose.foundation.Image(qr.asImageBitmap(), contentDescription = tr("Masjid code"),
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)))
                    Spacer(Modifier.height(10.dp))
                    Text(tr("Others open SIRAJ, Settings, Scan masjid code."), style = JannahType.caption, color = JannahColors.Muted)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(android.content.Intent.EXTRA_TEXT, "My masjid's prayer times for SIRAJ (Settings, Paste masjid code):\n$code")
                    runCatching { ctx.startActivity(android.content.Intent.createChooser(send, tr("Share masjid code"))) }
                }) { Text(tr("Share as text")) }
            },
            dismissButton = { TextButton(onClick = { showing = false }) { Text(tr("Close")) } }
        )
    }

    if (pasting) {
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pasting = false },
            title = { Text(tr("Paste masjid code")) },
            text = {
                androidx.compose.material3.OutlinedTextField(value = text, onValueChange = { text = it },
                    placeholder = { Text(tr("SIRAJ1|fajr=a:20|...")) }, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = { TextButton(onClick = { applyCode(text.substringAfter("\n").ifBlank { text }); pasting = false }) { Text(tr("Use these times")) } },
            dismissButton = { TextButton(onClick = { pasting = false }) { Text(tr("Cancel")) } }
        )
    }
}

@Composable
private fun CodeRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = JannahType.body.copy(fontWeight = FontWeight.Medium), color = JannahColors.Ink)
            Text(subtitle, style = JannahType.caption, color = JannahColors.Muted)
        }
    }
}


/** A QR code as a bitmap (ZXing), dark on white so any phone camera reads it. */
private fun qrBitmap(text: String, size: Int): android.graphics.Bitmap? = runCatching {
    val matrix = com.google.zxing.qrcode.QRCodeWriter().encode(text, com.google.zxing.BarcodeFormat.QR_CODE, size, size,
        mapOf(com.google.zxing.EncodeHintType.MARGIN to 2))
    val pixels = IntArray(size * size) { i -> if (matrix.get(i % size, i / size)) android.graphics.Color.BLACK else android.graphics.Color.WHITE }
    android.graphics.Bitmap.createBitmap(pixels, size, size, android.graphics.Bitmap.Config.ARGB_8888)
}.getOrNull()
