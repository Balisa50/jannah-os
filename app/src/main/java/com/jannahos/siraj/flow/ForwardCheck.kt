package com.jannahos.siraj.flow

import android.os.Bundle
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import com.jannahos.HadithStore
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahTheme
import com.jannahos.ui.theme.JannahType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Check before you forward: select or share a forwarded "hadith" and SIRAJ looks for it,
 * offline, in the collections it carries. It reports where it was found and how that
 * collection is regarded; it never calls a text false, only "not found here".
 */
object ForwardCheck {
    /** One place the message was found: a HadeethEnc entry (English, graded) or a collection (Arabic). */
    data class Match(
        val reference: String,
        val verdict: String,
        val text: String,
        val shared: Double
    )

    val COLLECTIONS = linkedMapOf(
        "bukhari" to "Sahih al-Bukhari",
        "muslim" to "Sahih Muslim",
        "abudawud" to "Sunan Abi Dawud",
        "tirmidhi" to "Jami' at-Tirmidhi",
        "nasai" to "Sunan an-Nasa'i",
        "ibnmajah" to "Sunan Ibn Majah",
        "nawawi" to "An-Nawawi's Forty"
    )

    /** Filler words ignored so wording differences in "the/a/is" don't break a run. */
    private val FILL = setOf(
        "the", "a", "an", "of", "to", "and", "is", "are", "was", "in", "on", "at", "by", "for", "be", "it",
        "his", "her", "he", "she", "they", "we", "you", "your", "i", "that", "this", "with", "as", "or", "but",
        "not", "no", "so", "do", "does", "did", "has", "have", "had", "who", "whom", "which", "what", "will",
        "shall", "would", "than", "then", "there", "their", "them", "him", "one", "ones"
    )
    private val SPLIT = Regex("[^\\p{L}\\p{M}\\u0640]+")
    private val ARABIC = Regex("[\u0600-\u06FF]")
    const val RUN = 4

    /** Words in order, filler removed; Arabic normalised (no harakat, unified alif/ya/ta marbuta). */
    fun sequence(text: String): List<String> =
        text.lowercase().split(SPLIT)
            .map { if (ARABIC.containsMatchIn(it)) com.jannahos.ArabicTextNormalizer.normalize(it) else it }
            .filter { it.isNotBlank() && it !in FILL }

    /** Runs of [RUN] consecutive words. */
    fun runs(text: String): Set<List<String>> = sequence(text).windowed(RUN).toSet()

    /**
     * Pure: the share of the message's word runs found, in order, in a hadith text.
     * Matching whole runs rather than loose words is what keeps a fabricated chain message
     * (tested against real forwards) from "matching" an unrelated authentic narration.
     */
    fun shared(message: Set<List<String>>, hadithText: String): Double {
        if (message.isEmpty()) return 0.0
        val h = runs(hadithText)
        return message.count { it in h }.toDouble() / message.size
    }

    fun isMatch(share: Double) = share >= 0.5

    /** Enough wording to look for: at least one run. */
    fun checkable(message: String) = runs(message).isNotEmpty()

    fun verdict(collection: String): String = when (collection) {
        "bukhari", "muslim" -> "In one of the two Sahih collections, which scholars accept as authentic."
        "nawawi" -> "In an-Nawawi's Forty, which names the original source of each hadith."
        else -> "Sunan collections hold hadith of different strengths; check this one's grade before forwarding."
    }

    /** HadeethEnc states its own grading; SIRAJ shows it as theirs. */
    fun gradedVerdict(e: com.jannahos.siraj.knowledge.HadeethEnc.Entry): String =
        "Graded \u201C${e.grade}\u201D by ${com.jannahos.siraj.knowledge.HadeethEnc.SOURCE}" +
            (if (e.attribution.isNotBlank()) "; ${e.attribution.replaceFirstChar { it.lowercase() }}." else ".")

    fun check(
        translated: List<com.jannahos.siraj.knowledge.HadeethEnc.Entry>,
        arabicCollections: List<HadithStore.Hadith>,
        message: String
    ): List<Match> {
        val m = runs(message)
        if (m.isEmpty()) return emptyList()
        val fromTranslated = translated.asSequence().map {
            Match(it.citation, gradedVerdict(it), it.english, maxOf(shared(m, it.english), shared(m, it.arabic)))
        }
        val fromArabic = arabicCollections.asSequence().map {
            Match("${COLLECTIONS[it.collection] ?: it.collection} ${it.number}", verdict(it.collection), it.arabic, shared(m, it.arabic))
        }
        return (fromTranslated + fromArabic)
            .filter { isMatch(it.shared) }
            .sortedByDescending { it.shared }
            .take(3)
            .toList()
    }
}

class ForwardCheckActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val message = (intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)
            ?: intent.getCharSequenceExtra(Intent.EXTRA_TEXT))?.toString()?.trim()?.take(1500).orEmpty()

        setContent {
            JannahTheme {
                var matches by remember { mutableStateOf<List<ForwardCheck.Match>?>(null) }
                LaunchedEffect(Unit) {
                    matches = withContext(Dispatchers.Default) {
                        ForwardCheck.check(
                            com.jannahos.siraj.knowledge.HadeethEnc.load(this@ForwardCheckActivity),
                            HadithStore.load(this@ForwardCheckActivity),
                            message
                        )
                    }
                }
                Box(
                    Modifier.fillMaxSize().background(JannahColors.Ink.copy(alpha = 0.35f)).clickable { finish() },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                            .background(JannahColors.Surface).clickable(enabled = false) {}.padding(20.dp)
                    ) {
                        Text("CHECK BEFORE YOU FORWARD", style = JannahType.eyebrow, color = JannahColors.OrangeDeep)
                        Text(message, style = JannahType.caption, color = JannahColors.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(12.dp))
                        val r = matches
                        Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
                            when {
                                !ForwardCheck.checkable(message) ->
                                    Text("Select the whole message so there is enough wording to look for.",
                                        style = JannahType.body, color = JannahColors.Body)
                                r == null -> Text("Looking through the collections…", style = JannahType.body, color = JannahColors.Muted)
                                r.isEmpty() -> {
                                    Text("Not found in the collections SIRAJ carries.",
                                        style = JannahType.body.copy(fontWeight = FontWeight.SemiBold), color = JannahColors.Ink)
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        "Searched: ${ForwardCheck.COLLECTIONS.values.joinToString(", ")} (Arabic), and " +
                                            "${com.jannahos.siraj.knowledge.HadeethEnc.SOURCE} (English). " +
                                            "That does not prove it is false; it may be worded differently or come from another book. " +
                                            "Ask someone of knowledge before you forward it.",
                                        style = JannahType.caption, color = JannahColors.Body
                                    )
                                }
                                else -> r.forEach { m ->
                                    Text(m.reference, style = JannahType.body.copy(fontWeight = FontWeight.SemiBold),
                                        color = JannahColors.Orange)
                                    Text(
                                        if (m.shared >= 0.85) "Shares almost all of the message's wording."
                                        else "Shares much of the wording; compare carefully, forwards often change words.",
                                        style = JannahType.caption, color = JannahColors.Muted
                                    )
                                    Text(m.verdict, style = JannahType.caption, color = JannahColors.Body)
                                    Spacer(Modifier.height(4.dp))
                                    Text(m.text, style = JannahType.caption, color = JannahColors.Body,
                                        maxLines = 6, overflow = TextOverflow.Ellipsis)
                                    HorizontalDivider(color = JannahColors.Divider, modifier = Modifier.padding(vertical = 10.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
