package com.jannahos.siraj.knowledge

import android.content.Context
import com.jannahos.QuranTextStore
import com.jannahos.siraj.ai.OpenAiCompatibleProvider
import com.jannahos.siraj.ai.SirajChatMessage
import com.jannahos.siraj.ai.SirajInferenceResult
import com.jannahos.siraj.notes.SurahCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

/**
 * Religious questions are answered only from SIRAJ's bundled sources: HadeethEnc's graded
 * English hadith and the Quran (Tanzil Arabic, Pickthall English). The sources are always
 * shown verbatim under the answer; the AI provider, if connected, may only summarise them.
 */
object GroundedAnswer {
    data class Source(val label: String, val text: String, val arabic: String?)

    private val STOP = setOf(
        "the", "and", "for", "with", "about", "what", "does", "did", "say", "says", "tell", "give", "get", "show",
        "please", "hello", "good", "day", "me", "find", "search", "is", "are", "was", "how", "why", "when", "who",
        "can", "you", "your", "there", "that", "this", "from", "islam", "islamic", "hadith", "hadeeth", "quran",
        "verse", "ayah", "prophet", "messenger", "allah", "some", "any", "one", "which", "have", "has", "an", "of"
    )

    /** Spellings people use (and speech recognisers produce) mapped to the sources' spelling. */
    private val SYNONYMS = mapOf(
        "jibril" to "gabriel", "jibreel" to "gabriel", "jibrail" to "gabriel", "jibrael" to "gabriel",
        "musa" to "moses", "isa" to "jesus", "ibrahim" to "abraham", "nuh" to "noah", "yusuf" to "joseph",
        "salah" to "prayer", "salat" to "prayer", "sawm" to "fasting", "siyam" to "fasting",
        "sadaqah" to "charity", "zakah" to "zakat", "jannah" to "paradise", "jahannam" to "hell",
        "dua" to "supplication", "du'a" to "supplication", "taqwa" to "fear", "sabr" to "patience",
        "niyyah" to "intention", "ihsan" to "excellence"
    )

    /** Pure: content words of a question, with common Islamic spellings normalised. */
    fun localKeywords(question: String): List<String> =
        question.lowercase().split(Regex("[^\\p{L}']+"))
            .filter { it.length >= 3 && it !in STOP }
            .flatMap { w -> listOfNotNull(w, SYNONYMS[w]) }
            .distinct()
            .take(6)

    /** Pure: how well a text matches the keywords (title hits count double). */
    fun score(keywords: List<String>, title: String, body: String): Int {
        val t = title.lowercase(); val b = body.lowercase()
        return keywords.sumOf { k -> when { t.contains(k) -> 2; b.contains(k) -> 1; else -> 0 }.toInt() }
    }

    /** Asks the provider for search words only (no religious content), falling back to local ones. */
    private suspend fun keywords(context: Context, question: String): List<String> {
        val local = localKeywords(question)
        val result = runCatching {
            OpenAiCompatibleProvider(context).complete(listOf(
                SirajChatMessage("system", "Return only a JSON array of 2 to 5 lowercase English search words for finding hadith " +
                    "or Quran verses about the user's question. Correct likely speech-recognition errors (\"hard gift\" means hadith). " +
                    "Use English names (Gabriel, Moses). No other text."),
                SirajChatMessage("user", question)
            ))
        }.getOrNull()
        val fromModel = (result as? SirajInferenceResult.Success)?.text?.let { text ->
            runCatching {
                val json = JSONArray(text.substring(text.indexOf('['), text.lastIndexOf(']') + 1))
                (0 until json.length()).map { json.getString(it).lowercase().trim() }.filter { it.length >= 3 && it !in STOP }
            }.getOrNull()
        }.orEmpty()
        return (fromModel + local).distinct().take(8)
    }

    suspend fun sources(context: Context, question: String): List<Source> = withContext(Dispatchers.IO) {
        val words = keywords(context, question)
        if (words.isEmpty()) return@withContext emptyList()
        val hadith = HadeethEnc.load(context)
            .map { it to score(words, it.title, it.english) }
            .filter { it.second >= 2 }
            .sortedByDescending { it.second }
            .take(3)
            .map { (e, _) -> Source(e.citation, e.english.trim(), e.arabic.trim().takeIf { it.isNotEmpty() }) }
        val quran = QuranTextStore.load(context)
            .map { it to score(words, "", it.english) }
            .filter { it.second >= 2 }
            .sortedByDescending { it.second }
            .take(2)
            .map { (a, _) ->
                val name = SurahCatalog.byNumber(a.surah)?.name ?: "Surah ${a.surah}"
                Source("Quran, $name ${a.surah}:${a.ayah} (Pickthall)", a.english.trim(), com.jannahos.siraj.notes.QuranText.clean(a.arabic, a.surah, a.ayah))
            }
        hadith + quran
    }

    /** The full reply: a summary from the sources (when a provider is connected) and the sources verbatim. */
    suspend fun answer(context: Context, question: String, providerConnected: Boolean): String {
        val found = sources(context, question)
        if (found.isEmpty()) {
            return "I couldn't find this in SIRAJ's sources (HadeethEnc's 2,328 graded hadith and the Quran). " +
                "Try other words, or ask someone of knowledge."
        }
        val numbered = found.mapIndexed { i, s -> "[${i + 1}] ${s.text}\n— ${s.label}" }.joinToString("\n\n")
        val summary = if (providerConnected) {
            val r = OpenAiCompatibleProvider(context).complete(listOf(
                SirajChatMessage("system", "You answer questions about Islam using ONLY the numbered sources given. " +
                    "Cite them like [1]. Do not add any hadith, verse, ruling, name or detail that is not in the sources. " +
                    "If the sources do not answer the question, say so plainly. Keep it short. You are not a mufti; " +
                    "for rulings, advise asking a qualified scholar."),
                SirajChatMessage("user", "Question: $question\n\nSources:\n$numbered")
            ))
            (r as? SirajInferenceResult.Success)?.text?.trim()
        } else null
        return buildString {
            if (!summary.isNullOrBlank()) append(summary).append("\n\n")
            append("**Sources**\n\n").append(numbered)
            append("\n\nHadith text and grades: HadeethEnc.com. Quran: Tanzil, Pickthall translation.")
        }
    }
}
