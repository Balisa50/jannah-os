package com.jannahos.siraj.notes

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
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
import com.jannahos.ui.quran.QuranTypography
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahTheme
import com.jannahos.ui.theme.JannahType

/**
 * Summon from ANY app. Select "2:255", "kahf 10", "bukhari 1" or "patience" in
 * WhatsApp, Gmail, Docs… and choose SIRAJ in the text-selection menu.
 * In an editable field the selection is replaced with the source and its
 * reference; elsewhere it is copied. SIRAJ itself never opens.
 */
class SummonTextActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val selected = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString().orEmpty()
        val readOnly = intent.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false)
        val query = SummonText.toQuery(selected)
        if (query == null) {
            Toast.makeText(this, "Select a reference like 2:255, kahf 10 or bukhari 1", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        setContent {
            JannahTheme {
                var results by remember { mutableStateOf<List<SummonResult>?>(null) }
                LaunchedEffect(query) {
                    results = runCatching { SummonResolver.resolve(this@SummonTextActivity, query) }.getOrDefault(emptyList())
                    val r = results.orEmpty()
                    // An exact reference with one answer is inserted straight away.
                    if (r.size == 1 && (query is SummonQuery.QuranRef || query is SummonQuery.HadithRef)) deliver(r.first(), readOnly)
                }
                Box(
                    Modifier.fillMaxSize().background(JannahColors.Ink.copy(alpha = 0.35f)).clickable { finish() },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                            .background(JannahColors.Surface).clickable(enabled = false) {}.padding(vertical = 16.dp)
                    ) {
                        Text("SIRAJ · “$selected”", style = JannahType.eyebrow, color = JannahColors.OrangeDeep,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 20.dp))
                        Spacer(Modifier.height(8.dp))
                        val r = results
                        when {
                            r == null -> Text("Finding…", style = JannahType.body, color = JannahColors.Muted, modifier = Modifier.padding(20.dp))
                            r.isEmpty() -> Text("Nothing found for that.", style = JannahType.body, color = JannahColors.Muted, modifier = Modifier.padding(20.dp))
                            else -> Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                                r.forEach { item ->
                                    Column(Modifier.fillMaxWidth().clickable { deliver(item, readOnly) }.padding(horizontal = 20.dp, vertical = 12.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(item.reference, style = JannahType.caption.copy(fontWeight = FontWeight.SemiBold),
                                                color = JannahColors.OrangeDeep, modifier = Modifier.weight(1f))
                                            Text(if (readOnly) "Copy" else "Insert", style = JannahType.caption, color = JannahColors.Orange)
                                        }
                                        item.arabicPreview?.let {
                                            Text(it, style = QuranTypography.arabic(18.sp), maxLines = 2, overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.fillMaxWidth())
                                        }
                                        Text(item.preview, style = JannahType.caption, color = JannahColors.Body, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                    HorizontalDivider(color = JannahColors.Divider)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun deliver(result: SummonResult, readOnly: Boolean) {
        if (readOnly) {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText(result.reference, result.insertion))
            Toast.makeText(this, "${result.reference} copied", Toast.LENGTH_SHORT).show()
            setResult(RESULT_CANCELED)
        } else {
            setResult(RESULT_OK, Intent().putExtra(Intent.EXTRA_PROCESS_TEXT, result.insertion))
        }
        finish()
    }
}

/** Pure: turns a bare selection into a summon query. */
object SummonText {
    fun toQuery(selection: String): SummonQuery? {
        val s = selection.trim().take(200)
        if (s.isEmpty()) return null
        if (s.startsWith("/")) return SummonParser.parse(s)
        // "bukhari 1", "muslim 2564", "nawawi 13"
        SummonParser.parseHadith(s)?.let { if (it is SummonQuery.HadithRef) return it }
        // "2:255", "kahf 10", "yaseen", "patience"
        SummonParser.parseQuran(s)?.let { return it }
        return null
    }
}
