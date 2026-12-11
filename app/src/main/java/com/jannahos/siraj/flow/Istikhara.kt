package com.jannahos.siraj.flow

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import com.jannahos.NotificationAccess
import com.jannahos.R
import com.jannahos.siraj.layer.LayerSettings
import com.jannahos.siraj.layer.PrayerWindows
import com.jannahos.siraj.layer.ProtectedWindow
import com.jannahos.siraj.layer.ShieldReleaseReceiver
import com.jannahos.ui.quran.QuranTypography
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahTheme
import com.jannahos.ui.theme.JannahType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Istikhara from any text: select or share the matter you are deciding, and SIRAJ
 * places it on a later prayer, with the Prophet's teaching (Jabir, in al-Bukhari)
 * shown from the bundled collection, never retyped.
 */
object Istikhara {
    /** Bukhari, numbered as in SIRAJ's bundled hadith edition. */
    const val COLLECTION = "bukhari"
    const val NUMBER = 1166
    /** HadeethEnc's entry for Jabir's istikhara narration. */
    const val HADEETHENC_ID = 3293
    const val REMIND_ID = 41_020
    const val EXTRA_MATTER = "matter"

    /**
     * Pure: the next prayer after which two voluntary rak'ahs may be prayed. After Fajr and
     * after Asr are skipped because voluntary prayer is disliked then (Bukhari, Muslim).
     */
    fun nextSlot(windows: List<ProtectedWindow>, now: Long): ProtectedWindow? =
        windows.filter {
            it.kind == ProtectedWindow.Kind.SALAH && it.start > now &&
                it.prayer.lowercase() !in setOf("fajr", "asr")
        }.minByOrNull { it.start }

    data class Shown(val arabic: String, val english: String?, val reference: String)

    /**
     * HadeethEnc's entry for the istikhara narration (English, with its grade) when present;
     * otherwise the Arabic from the bundled Bukhari.
     */
    fun load(c: Context): Shown? {
        com.jannahos.siraj.knowledge.HadeethEnc.byId(c, HADEETHENC_ID)?.let {
            return Shown(it.arabic, it.english, it.citation)
        }
        return com.jannahos.HadithStore.load(c)
            .firstOrNull { it.collection == COLLECTION && it.number == NUMBER }
            ?.let { Shown(it.arabic, null, "Sahih al-Bukhari $NUMBER (Arabic; numbering of SIRAJ's bundled edition)") }
    }

    fun schedule(c: Context, matter: String): ProtectedWindow? {
        val now = System.currentTimeMillis()
        val slot = nextSlot(PrayerWindows.windowsAround(c, now), now) ?: return null
        val key = slot.prayer.lowercase().let { if (it == "jumu'ah") "dhuhr" else it }
        val iqamah = com.jannahos.siraj.prayer.PrayerProfile.iqamahAt(c, key, slot.start, com.jannahos.siraj.prayer.PrayerProfile.dayOf(slot.start))
        val at = iqamah + LayerSettings.config(c).afterPrayerMinutes * 60_000L
        val am = c.getSystemService(AlarmManager::class.java) ?: return null
        val pi = PendingIntent.getBroadcast(
            c, REMIND_ID,
            Intent(c, IstikharaReceiver::class.java).putExtra(EXTRA_MATTER, matter).putExtra("prayer", slot.prayer),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        return slot
    }
}

class IstikharaReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!NotificationAccess.canPost(context)) return
        val matter = intent.getStringExtra(Istikhara.EXTRA_MATTER).orEmpty()
        val prayer = intent.getStringExtra("prayer").orEmpty()
        ShieldReleaseReceiver.ensureChannel(context)
        val open = PendingIntent.getActivity(
            context, Istikhara.REMIND_ID,
            Intent(context, IstikharaActivity::class.java).putExtra(Istikhara.EXTRA_MATTER, matter)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val text = "After $prayer: two rak'ahs, then the du'a, naming “$matter”. Tap for the du'a."
        val n = NotificationCompat.Builder(context, ShieldReleaseReceiver.CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_prayer)
            .setColor(Color.parseColor("#1F9E73"))
            .setContentTitle("Istikhara")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setTimeoutAfter(3 * 60 * 60_000L)
            .setContentIntent(open)
            .build()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching { nm.notify(Istikhara.REMIND_ID, n) }
    }
}

/** Opened from the text-selection menu, the share sheet, or the reminder. */
class IstikharaActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val matter = (intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)
            ?: intent.getCharSequenceExtra(Intent.EXTRA_TEXT)
            ?: intent.getStringExtra(Istikhara.EXTRA_MATTER))?.toString()?.trim()?.take(200).orEmpty()
        val fromReminder = intent.hasExtra(Istikhara.EXTRA_MATTER)

        setContent {
            JannahTheme {
                var hadith by remember { mutableStateOf<Istikhara.Shown?>(null) }
                var loaded by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    hadith = withContext(Dispatchers.IO) { Istikhara.load(this@IstikharaActivity) }
                    loaded = true
                }
                Box(
                    Modifier.fillMaxSize().background(JannahColors.Ink.copy(alpha = 0.35f)).clickable { finish() },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                            .background(JannahColors.Surface).clickable(enabled = false) {}.padding(20.dp)
                    ) {
                        Text("ISTIKHARA", style = JannahType.eyebrow, color = JannahColors.OrangeDeep)
                        if (matter.isNotBlank()) {
                            Text("“$matter”", style = JannahType.body.copy(fontWeight = FontWeight.SemiBold),
                                color = JannahColors.Ink, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(Modifier.height(10.dp))
                        Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                            val h = hadith
                            when {
                                !loaded -> Text("Opening the hadith…", style = JannahType.body, color = JannahColors.Muted)
                                h == null -> Text("The hadith could not be loaded.", style = JannahType.body, color = JannahColors.Muted)
                                else -> {
                                    if (h.arabic.isNotBlank()) Text(h.arabic, style = QuranTypography.arabic(19.sp), modifier = Modifier.fillMaxWidth())
                                    Spacer(Modifier.height(8.dp))
                                    h.english?.let { Text(it, style = JannahType.caption, color = JannahColors.Body) }
                                    Spacer(Modifier.height(6.dp))
                                    Text(h.reference, style = JannahType.caption, color = JannahColors.Muted)
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!fromReminder && matter.isNotBlank()) {
                                Text("Remind me after the next prayer",
                                    style = JannahType.body.copy(fontWeight = FontWeight.SemiBold), color = JannahColors.Orange,
                                    modifier = Modifier.clickable {
                                        val slot = Istikhara.schedule(this@IstikharaActivity, matter)
                                        Toast.makeText(
                                            this@IstikharaActivity,
                                            slot?.let { "Placed after ${it.prayer}." } ?: "Set your city first so SIRAJ knows the prayer times.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                        finish()
                                    }.padding(vertical = 8.dp))
                                Spacer(Modifier.width(20.dp))
                            }
                            Text("Close", style = JannahType.body, color = JannahColors.Muted,
                                modifier = Modifier.clickable { finish() }.padding(vertical = 8.dp))
                        }
                    }
                }
            }
        }
    }
}
