package com.jannahos.siraj.knowledge

import android.content.Context
import android.util.JsonReader
import android.util.JsonToken
import java.io.InputStreamReader
import java.util.zip.GZIPInputStream

/**
 * English hadith from HadeethEnc.com (Encyclopedia of Translated Prophetic Hadiths), the only
 * hadith English SIRAJ ships. Its terms allow republishing when the text is unmodified, the
 * publisher and version are credited, and no inappropriate ads are shown; SIRAJ has no ads.
 * Each entry carries HadeethEnc's own grade and attribution (e.g. "Agreed upon", "Authentic").
 */
object HadeethEnc {
    const val SOURCE = "HadeethEnc.com"
    /** The API has no version field; the retrieval date is the version SIRAJ states. */
    const val VERSION = "API v1, retrieved 2026-12-09"
    const val ASSET = "hadeethenc_en.bin"

    data class Entry(
        val id: Int,
        val title: String,
        val english: String,
        val attribution: String,
        val grade: String,
        val arabic: String,
        val attributionAr: String,
        val gradeAr: String
    ) {
        /** "Agreed upon · Authentic · HadeethEnc #2962" */
        val citation: String get() = listOf(attribution, grade, "$SOURCE #$id").filter { it.isNotBlank() }.joinToString(" · ")
    }

    @Volatile private var cache: List<Entry>? = null

    fun load(ctx: Context): List<Entry> {
        cache?.let { return it }
        val list = ArrayList<Entry>(4000)
        runCatching {
            ctx.applicationContext.assets.open(ASSET).use { compressed ->
                GZIPInputStream(compressed).use { input ->
                    JsonReader(InputStreamReader(input, Charsets.UTF_8)).use { r ->
                        r.beginArray()
                        while (r.hasNext()) {
                            val m = HashMap<String, String>()
                            r.beginObject()
                            while (r.hasNext()) {
                                val name = r.nextName()
                                if (r.peek() == JsonToken.NULL) { r.nextNull(); continue }
                                if (r.peek() == JsonToken.STRING || r.peek() == JsonToken.NUMBER) m[name] = r.nextString() else r.skipValue()
                            }
                            r.endObject()
                            val id = m["id"]?.toIntOrNull() ?: continue
                            list += Entry(
                                id, m["title"].orEmpty(), m["hadeeth"].orEmpty(), m["attribution"].orEmpty(),
                                m["grade"].orEmpty(), m["hadeeth_ar"].orEmpty(), m["attribution_ar"].orEmpty(), m["grade_ar"].orEmpty()
                            )
                        }
                        r.endArray()
                    }
                }
            }
        }.onFailure { android.util.Log.e("HadeethEnc", "Could not read bundled HadeethEnc data", it) }
        cache = list
        return list
    }

    fun byId(ctx: Context, id: Int): Entry? = load(ctx).firstOrNull { it.id == id }

    /** Pure scoring: every query word must appear; title hits count double. */
    fun score(query: String, e: Entry): Int {
        val words = query.lowercase().split(Regex("\\s+")).filter { it.length >= 2 }
        if (words.isEmpty()) return 0
        val title = e.title.lowercase()
        val body = e.english.lowercase()
        val arabic = com.jannahos.ArabicTextNormalizer.normalize(e.arabic)
        var score = 0
        for (w in words) {
            val wa = com.jannahos.ArabicTextNormalizer.normalize(w)
            val hit = when {
                title.contains(w) -> 20
                body.contains(w) -> 10
                wa.isNotBlank() && arabic.contains(wa) -> 10
                else -> return 0
            }
            score += hit
        }
        return score
    }

    fun search(ctx: Context, query: String, limit: Int = 30): List<Entry> {
        if (query.isBlank()) return emptyList()
        return load(ctx).asSequence()
            .map { it to score(query, it) }
            .filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<Entry, Int>> { it.second }.thenBy { it.first.english.length })
            .take(limit).map { it.first }.toList()
    }
}
