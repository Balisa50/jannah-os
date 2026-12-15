package com.jannahos.ui.screens

import com.jannahos.tr
import com.jannahos.Fmt
import com.jannahos.Masjid
import com.jannahos.ui.kit.Group
import com.jannahos.ui.kit.LinkRow
import androidx.compose.ui.text.style.TextAlign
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


@Composable
fun MasjidPage(nav: com.jannahos.ui.Nav) {
    com.jannahos.ui.kit.Page(tr("My masjid"), nav::back) {
        MasjidTimes()
        MasjidPlaces()
    }
}

/** Save a masjid by standing in it. Then "I'm going to pray" notices arriving and leaving. */
@Composable
private fun MasjidPlaces() {
    val ctx = LocalContext.current
    var places by remember { mutableStateOf(Masjid.places(ctx)) }
    var removing by remember { mutableStateOf<Masjid.Place?>(null) }
    var finding by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var cancel by remember { mutableStateOf<() -> Unit>({}) }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { cancel() } }

    fun save() {
        finding = true
        message = null
        cancel = Masjid.locate(ctx) { here ->
            finding = false
            if (here == null) message = tr("Can't find you. Try outside.")
            else { Masjid.add(ctx, here); places = Masjid.places(ctx) }
        }
    }
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()
    ) { if (Masjid.allowed(ctx)) save() else message = tr("Allow precise location to save it") }

    Group(tr("Location")) {
        places.forEachIndexed { i, p -> LinkRow(tr("Masjid {0}", i + 1), tr("Remove"), chevron = false) { removing = p } }
        LinkRow(tr("I'm at my masjid now"), if (finding) tr("Finding you") else tr("Save"), valueColor = JannahColors.Orange, chevron = false) {
            if (!finding) {
                if (Masjid.allowed(ctx)) save()
                else ask.launch(listOfNotNull(
                    android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION,
                    if (android.os.Build.VERSION.SDK_INT >= 29) android.Manifest.permission.ACTIVITY_RECOGNITION else null).toTypedArray())
            }
        }
    }
    Text(message ?: tr("Used only on your way to pray. Never leaves this phone."), style = JannahType.caption,
        color = if (message != null) JannahColors.OrangeDeep else JannahColors.Faint, modifier = Modifier.padding(start = 16.dp, top = 8.dp))

    removing?.let { p ->
        AlertDialog(
            onDismissRequest = { removing = null }, containerColor = JannahColors.Card,
            title = { Text(tr("Remove this masjid?"), style = JannahType.title, color = JannahColors.Ink) },
            confirmButton = { TextButton(onClick = { Masjid.remove(ctx, p); places = Masjid.places(ctx); removing = null }) { Text(tr("Remove"), color = JannahColors.Danger) } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text(tr("Cancel"), color = JannahColors.Muted) } }
        )
    }
}

/** The masjid's board: adhan and iqamah per prayer. Tap one to match it; every alarm re-times at once. */
@Composable
fun MasjidTimes() {
    val ctx = LocalContext.current
    var version by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<String?>(null) }
    val times = remember(version) {
        runCatching { SalahScheduler.todayTimes(ctx, Settings.lat(ctx), Settings.lon(ctx)) }.getOrDefault(emptyMap())
    }
    fun changed() {
        version++
        PrayerReminderScheduler.reschedule(ctx)
    }

    Group {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 2.dp)) {
            Spacer(Modifier.weight(1.1f))
            listOf(tr("Adhan"), tr("Iqamah")).forEach {
                Text(it, style = JannahType.caption, color = JannahColors.Muted, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
            }
        }
        (PrayerProfile.PRAYERS + PrayerProfile.JUMUAH).forEach { key ->
            val adhan = times[if (key == PrayerProfile.JUMUAH) "dhuhr" else key]
            val rule = remember(version) { PrayerProfile.iqamahRule(ctx, key) }
            Row(
                Modifier.fillMaxWidth().clickable { editing = key }.padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(prayerName(key), style = JannahType.body, color = JannahColors.Ink, maxLines = 1, modifier = Modifier.weight(1.1f))
                Text(adhan?.let { Fmt.time(ctx, it) } ?: "\u2013", style = JannahType.bodySmall, color = JannahColors.Muted,
                    textAlign = TextAlign.End, maxLines = 1, modifier = Modifier.weight(1f))
                Text(ruleText(ctx, rule, adhan), style = JannahType.bodySmall, color = JannahColors.Orange,
                    textAlign = TextAlign.End, maxLines = 1, modifier = Modifier.weight(1f))
            }
        }
    }
    MasjidCodeRows(onApplied = { changed() })

    editing?.let { key ->
        PrayerEditDialog(key = key, onSave = { editing = null; changed() }, onDismiss = { editing = null })
    }
}

private fun prayerName(key: String): String =
    if (key == PrayerProfile.JUMUAH) tr("Jumu'ah") else tr(com.jannahos.SalahTracker.label(key))

private fun clockOf(h: Int, m: Int): Long =
    Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m) }.timeInMillis

private fun ruleText(ctx: android.content.Context, rule: IqamahRule, adhan: Long?): String = when (rule) {
    is IqamahRule.AtTime -> Fmt.time(ctx, clockOf(rule.hour, rule.minute))
    is IqamahRule.After -> adhan?.let { Fmt.time(ctx, it + rule.minutes * 60_000L) } ?: tr("+{0} min", rule.minutes)
}

@Composable
private fun PrayerEditDialog(key: String, onSave: () -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var adj by remember { mutableIntStateOf(PrayerProfile.adjustment(ctx, key)) }
    var rule by remember { mutableStateOf(PrayerProfile.iqamahRule(ctx, key)) }
    fun pickTime() {
        val at = rule as? IqamahRule.AtTime
        TimePickerDialog(ctx, { _, h, m -> rule = IqamahRule.AtTime(h, m) },
            at?.hour ?: 13, at?.minute ?: 0, android.text.format.DateFormat.is24HourFormat(ctx)).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(prayerName(key), style = JannahType.title, color = JannahColors.Ink) },
        text = {
            Column {
                if (key != PrayerProfile.JUMUAH) {
                    Text(tr("Adhan"), style = JannahType.caption, color = JannahColors.Muted)
                    Spacer(Modifier.height(8.dp))
                    Stepper(tr("{0} min", (if (adj > 0) "+" else "") + adj), { adj = (adj - 1).coerceAtLeast(-30) }, { adj = (adj + 1).coerceAtMost(30) })
                    Spacer(Modifier.height(22.dp))
                }
                Text(tr("Iqamah"), style = JannahType.caption, color = JannahColors.Muted)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip(tr("After adhan"), rule is IqamahRule.After) { if (rule !is IqamahRule.After) rule = IqamahRule.After(15) }
                    Chip(tr("Fixed time"), rule is IqamahRule.AtTime) { pickTime() }
                }
                Spacer(Modifier.height(14.dp))
                when (val r = rule) {
                    is IqamahRule.After -> Stepper(tr("{0} min", r.minutes),
                        { rule = IqamahRule.After((r.minutes - 1).coerceAtLeast(1)) },
                        { rule = IqamahRule.After((r.minutes + 1).coerceAtMost(180)) })
                    is IqamahRule.AtTime -> Text(Fmt.time(ctx, clockOf(r.hour, r.minute)), style = JannahType.title, color = JannahColors.Ink,
                        modifier = Modifier.clickable { pickTime() }.padding(vertical = 6.dp))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (key != PrayerProfile.JUMUAH) PrayerProfile.setAdjustment(ctx, key, adj)
                PrayerProfile.setIqamahRule(ctx, key, rule)
                onSave()
            }) { Text(tr("Save"), color = JannahColors.Orange) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel"), color = JannahColors.Muted) } },
        containerColor = JannahColors.Card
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
        if (t == null) { message = tr("That code isn't from SIRAJ"); return }
        com.jannahos.siraj.prayer.MasjidCode.apply(ctx, t)
        onApplied()
        message = tr("Times updated")
    }

    Group {
    LinkRow(tr("Scan masjid code")) {
        val scanner = com.google.mlkit.vision.codescanner.GmsBarcodeScanning.getClient(ctx,
            com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions.Builder()
                .setBarcodeFormats(com.google.mlkit.vision.barcode.common.Barcode.FORMAT_QR_CODE).build())
        scanner.startScan()
            .addOnSuccessListener { b -> b.rawValue?.let { applyCode(it) } }
            .addOnFailureListener { message = tr("Can't scan here. Paste the code.") }
    }
    LinkRow(tr("Paste masjid code")) { pasting = true }
    LinkRow(tr("Share these times")) { showing = true }
    }
    message?.let {
        Text(it, style = JannahType.caption, color = JannahColors.OrangeDeep, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
    }

    if (showing) {
        val code = remember { com.jannahos.siraj.prayer.MasjidCode.encode(com.jannahos.siraj.prayer.MasjidCode.current(ctx)) }
        val qr = remember(code) { qrBitmap(code, 720) }
        AlertDialog(
            onDismissRequest = { showing = false },
            containerColor = JannahColors.Card,
            title = { Text(tr("Your masjid's times"), style = JannahType.title, color = JannahColors.Ink) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    if (qr != null) androidx.compose.foundation.Image(qr.asImageBitmap(), contentDescription = tr("Masjid code"),
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(android.content.Intent.EXTRA_TEXT, tr("My masjid's times for SIRAJ:") + "\n$code")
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
            containerColor = JannahColors.Card,
            title = { Text(tr("Paste masjid code"), style = JannahType.title, color = JannahColors.Ink) },
            text = {
                androidx.compose.material3.OutlinedTextField(value = text, onValueChange = { text = it },
                    placeholder = { Text("SIRAJ1|\u2026") }, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = { TextButton(onClick = { applyCode(Regex("SIRAJ1\\S+").find(text)?.value ?: text); pasting = false }) { Text(tr("Use")) } },
            dismissButton = { TextButton(onClick = { pasting = false }) { Text(tr("Cancel")) } }
        )
    }
}

/** A QR code as a bitmap (ZXing), dark on white so any phone camera reads it. */
private fun qrBitmap(text: String, size: Int): android.graphics.Bitmap? = runCatching {
    val matrix = com.google.zxing.qrcode.QRCodeWriter().encode(text, com.google.zxing.BarcodeFormat.QR_CODE, size, size,
        mapOf(com.google.zxing.EncodeHintType.MARGIN to 2))
    val pixels = IntArray(size * size) { i -> if (matrix.get(i % size, i / size)) android.graphics.Color.BLACK else android.graphics.Color.WHITE }
    android.graphics.Bitmap.createBitmap(pixels, size, size, android.graphics.Bitmap.Config.ARGB_8888)
}.getOrNull()
