package com.jannahos.siraj.notes

import android.content.Context
import android.util.JsonReader
import android.util.JsonToken
import com.jannahos.QuranSearchEngine
import com.jannahos.QuranTextStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStreamReader
import java.util.zip.GZIPInputStream

/** One choice in the summon panel: what the user sees, and what gets written into the note. */
data class SummonResult(
    val reference: String,
    val preview: String,
    val arabicPreview: String?,
    val insertion: String
)

/** Resolves [SummonQuery] against the bundled offline Quran and hadith texts. */
object SummonResolver {
    private val hadithCache = HashMap<String, SummonResult>()

    suspend fun resolve(context: Context, query: SummonQuery): List<SummonResult> = withContext(Dispatchers.IO) {
        val ctx = context.applicationContext
        when (query) {
            is SummonQuery.QuranRef -> listOfNotNull(quranRef(ctx, query))
            is SummonQuery.QuranSearch -> QuranSearchEngine.searchQuran(ctx, query.text).take(12).mapNotNull {
                quranRef(ctx, SummonQuery.QuranRef(it.surah, it.ayah, it.ayah))
            }
            is SummonQuery.HadithRef -> listOfNotNull(hadithRef(ctx, query))
            is SummonQuery.HadithSearch -> com.jannahos.siraj.knowledge.HadeethEnc.search(ctx, query.text, 12).map {
                SummonResult(
                    reference = it.citation,
                    preview = it.english.trim(),
                    arabicPreview = it.arabic.trim().takeIf { a -> a.isNotEmpty() },
                    insertion = NoteFormat.cited(it.citation, it.english, it.arabic)
                )
            }
        }
    }

    private fun quranRef(ctx: Context, q: SummonQuery.QuranRef): SummonResult? {
        val surah = SurahCatalog.byNumber(q.surah) ?: return null
        val ayahs = (q.from..q.to).mapNotNull { n ->
            QuranTextStore.getAyah(ctx, q.surah, n)?.let { NoteFormat.Ayah(n, QuranText.clean(it.arabic, q.surah, n), it.english) }
        }
        if (ayahs.isEmpty()) return null
        val range = if (q.from == q.to) "${q.from}" else "${q.from}-${q.to}"
        return SummonResult(
            reference = "${surah.name} ${surah.number}:$range",
            preview = ayahs.joinToString(" ") { it.english.trim() },
            arabicPreview = ayahs.joinToString(" ") { "${it.arabic} ${NoteFormat.arabicNumber(it.number)}" },
            insertion = NoteFormat.quran(surah, ayahs)
        )
    }

    /** By reference the Arabic is given; SIRAJ has no licensed English keyed to collection numbers. */
    private fun hadithResult(collection: String, number: Int, arabic: String) = SummonResult(
        reference = "${HadithCollections.title(collection)} $number",
        preview = "Arabic text. For English, search by topic (translations from HadeethEnc.com).",
        arabicPreview = arabic.trim().takeIf { it.isNotEmpty() },
        insertion = NoteFormat.cited("${HadithCollections.title(collection)} $number", arabic)
    )

    /** Streams the compressed hadith file and stops at the first match. */
    private fun hadithRef(ctx: Context, q: SummonQuery.HadithRef): SummonResult? {
        val key = "${q.collection}:${q.number}"
        synchronized(hadithCache) { hadithCache[key]?.let { return it } }
        val found = runCatching {
            ctx.assets.open("hadiths_merged.bin").use { compressed ->
                GZIPInputStream(compressed).use { input ->
                    JsonReader(InputStreamReader(input, Charsets.UTF_8)).use { reader ->
                        reader.beginArray()
                        while (reader.hasNext()) {
                            var collection = ""
                            var number = 0
                            var arabic = ""
                            reader.beginObject()
                            while (reader.hasNext()) {
                                when (reader.nextName()) {
                                    "collection" -> collection = reader.stringOrEmpty()
                                    "number" -> number = reader.intOrZero()
                                    "arabic" -> arabic = reader.stringOrEmpty()
                                    else -> reader.skipValue()
                                }
                            }
                            reader.endObject()
                            if (collection == q.collection && number == q.number && arabic.isNotBlank()) {
                                return@runCatching hadithResult(collection, number, arabic)
                            }
                        }
                        null
                    }
                }
            }
        }.getOrNull()
        if (found != null) synchronized(hadithCache) { hadithCache[key] = found }
        return found
    }

    private fun JsonReader.stringOrEmpty(): String =
        if (peek() == JsonToken.NULL) { nextNull(); "" } else nextString()

    private fun JsonReader.intOrZero(): Int = when (peek()) {
        JsonToken.NULL -> { nextNull(); 0 }
        JsonToken.NUMBER -> runCatching { nextInt() }.getOrElse { 0 }
        else -> nextString().trim().toIntOrNull() ?: 0
    }
}
