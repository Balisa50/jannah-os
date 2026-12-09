package com.jannahos.siraj.notes

/**
 * Summon: type a short command anywhere in a note and SIRAJ brings the source in.
 *
 *   /q 2:255            Ayat al-Kursi
 *   /q 2:255-257        a range (max 20 ayahs)
 *   /q baqarah 255      by surah name
 *   /q kahf             the first ayahs of a surah
 *   /q patience         search the Quran (English and Arabic)
 *   /h bukhari 1        an exact hadith
 *   /h intentions       search 34k hadith
 *   /n 13               Nawawi's Forty, number 13
 *
 * Long forms also work: /quran, /hadith, /nawawi.
 * Everything is offline, from the bundled texts.
 */
sealed interface SummonQuery {
    data class QuranRef(val surah: Int, val from: Int, val to: Int) : SummonQuery
    data class QuranSearch(val text: String) : SummonQuery
    data class HadithRef(val collection: String, val number: Int) : SummonQuery
    data class HadithSearch(val text: String) : SummonQuery
}

/** A command being typed: [start, end) in the note text, plus what it asks for. */
data class ActiveSummon(val start: Int, val end: Int, val query: SummonQuery?)

object HadithCollections {
    data class Collection(val id: String, val title: String)

    val all = listOf(
        Collection("bukhari", "Sahih al-Bukhari"),
        Collection("muslim", "Sahih Muslim"),
        Collection("abudawud", "Sunan Abi Dawud"),
        Collection("tirmidhi", "Jami' at-Tirmidhi"),
        Collection("nasai", "Sunan an-Nasa'i"),
        Collection("ibnmajah", "Sunan Ibn Majah"),
        Collection("nawawi", "40 Hadith an-Nawawi")
    )

    private val aliases = mapOf(
        "bukhari" to "bukhari", "b" to "bukhari", "sahihbukhari" to "bukhari",
        "muslim" to "muslim", "m" to "muslim", "sahihmuslim" to "muslim",
        "abudawud" to "abudawud", "abudaud" to "abudawud", "dawud" to "abudawud", "ad" to "abudawud",
        "tirmidhi" to "tirmidhi", "tirmizi" to "tirmidhi", "t" to "tirmidhi",
        "nasai" to "nasai", "nisai" to "nasai", "n" to "nasai",
        "ibnmajah" to "ibnmajah", "majah" to "ibnmajah", "im" to "ibnmajah",
        "nawawi" to "nawawi", "40" to "nawawi", "arbain" to "nawawi"
    )

    fun resolve(name: String): String? = aliases[name.lowercase().filter { it.isLetterOrDigit() }]

    fun title(id: String): String = all.firstOrNull { it.id == id }?.title ?: id
}

object SummonParser {
    const val MAX_AYAHS = 20
    private const val SURAH_PREVIEW = 5

    private val quranPrefixes = listOf("/quran ", "/q ")
    private val hadithPrefixes = listOf("/hadith ", "/h ")
    private val nawawiPrefixes = listOf("/nawawi ", "/n ")

    /**
     * Finds a summon command on the current line ending at [cursor].
     * Returns null when the line is not a command.
     */
    fun active(text: String, cursor: Int): ActiveSummon? {
        if (cursor < 0 || cursor > text.length) return null
        val lineStart = if (cursor == 0) 0 else text.lastIndexOf('\n', cursor - 1) + 1
        val segment = text.substring(lineStart, cursor)
        val slash = segment.lastIndexOf('/')
        if (slash < 0) return null
        // The command must start the line or follow whitespace.
        if (slash > 0 && !segment[slash - 1].isWhitespace()) return null
        val command = segment.substring(slash)
        if (!command.startsWith("/")) return null
        val known = (quranPrefixes + hadithPrefixes + nawawiPrefixes).any { command.lowercase().startsWith(it) }
        if (!known) return null
        return ActiveSummon(lineStart + slash, cursor, parse(command))
    }

    /** Parses a full command such as "/q 2:255". Pure. */
    fun parse(command: String): SummonQuery? {
        val lower = command.lowercase()
        quranPrefixes.firstOrNull { lower.startsWith(it) }?.let { return parseQuran(command.substring(it.length)) }
        hadithPrefixes.firstOrNull { lower.startsWith(it) }?.let { return parseHadith(command.substring(it.length)) }
        nawawiPrefixes.firstOrNull { lower.startsWith(it) }?.let {
            val n = command.substring(it.length).trim().toIntOrNull() ?: return null
            return if (n in 1..42) SummonQuery.HadithRef("nawawi", n) else null
        }
        return null
    }

    private val ayahAliases = mapOf(
        "kursi" to Triple(2, 255, 255), "ayatulkursi" to Triple(2, 255, 255), "ayatalkursi" to Triple(2, 255, 255),
        "fatiha" to Triple(1, 1, 7), "fatihah" to Triple(1, 1, 7)
    )

    fun parseQuran(raw: String): SummonQuery? {
        val q = raw.trim()
        if (q.isEmpty()) return null
        ayahAliases[q.lowercase().filter { it.isLetterOrDigit() }]?.let { (s, a, b) -> return SummonQuery.QuranRef(s, a, b) }

        // 2:255, 2:255-257, 2.255, 2 255, 2 255-257
        Regex("""^(\d{1,3})\s*[:.\s]\s*(\d{1,3})(?:\s*-\s*(\d{1,3}))?$""").matchEntire(q)?.let { m ->
            return ref(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toIntOrNull())
        }
        // baqarah 255, al-baqarah 255-257, baqarah:255
        Regex("""^([a-zA-Z' -]+?)\s*[:\s]\s*(\d{1,3})(?:\s*-\s*(\d{1,3}))?$""").matchEntire(q)?.let { m ->
            val surah = SurahCatalog.find(m.groupValues[1]) ?: return null
            return ref(surah.number, m.groupValues[2].toInt(), m.groupValues[3].toIntOrNull())
        }
        // A surah on its own: its opening ayahs.
        val surahOnly = if (q.all { it.isDigit() }) SurahCatalog.byNumber(q.toInt()) else SurahCatalog.find(q)
        if (surahOnly != null && (q.all { it.isDigit() } || q.length >= 3)) {
            return SummonQuery.QuranRef(surahOnly.number, 1, minOf(surahOnly.ayahCount, SURAH_PREVIEW))
        }
        return if (q.length >= 3 && q.any { it.isLetter() }) SummonQuery.QuranSearch(q) else null
    }

    private fun ref(surahNumber: Int, from: Int, toOrNull: Int?): SummonQuery? {
        val surah = SurahCatalog.byNumber(surahNumber) ?: return null
        val to = toOrNull ?: from
        if (from < 1 || to < from || to > surah.ayahCount) return null
        if (to - from + 1 > MAX_AYAHS) return null
        return SummonQuery.QuranRef(surah.number, from, to)
    }

    fun parseHadith(raw: String): SummonQuery? {
        val q = raw.trim()
        if (q.isEmpty()) return null
        Regex("""^([a-zA-Z' -]+?)\s*[:#\s]\s*(\d{1,5})$""").matchEntire(q)?.let { m ->
            val collection = HadithCollections.resolve(m.groupValues[1])
            val n = m.groupValues[2].toInt()
            if (collection != null && n > 0) return SummonQuery.HadithRef(collection, n)
        }
        return if (q.length >= 3) SummonQuery.HadithSearch(q) else null
    }
}

/** How summoned sources are written into a note: readable anywhere, parseable by [NoteBlocks]. */
object NoteFormat {
    const val QURAN_OPEN = "﴿"   // ﴿  (rendered as the opening ornate bracket in Uthmani fonts)
    const val QURAN_CLOSE = "﴾"  // ﴾
    const val QUOTE_OPEN = "❝"   // ❝
    const val QUOTE_CLOSE = "❞"  // ❞
    const val REF = "— "         // "— "

    data class Ayah(val number: Int, val arabic: String, val english: String)

    fun quran(surah: Surah, ayahs: List<Ayah>, withTranslation: Boolean = true): String {
        val arabic = ayahs.joinToString(" ") { "${it.arabic.trim().removePrefix("﻿")} ${arabicNumber(it.number)}" }
        val sb = StringBuilder()
        sb.append(QURAN_OPEN).append(' ').append(arabic).append(' ').append(QURAN_CLOSE).append('\n')
        if (withTranslation) {
            val english = ayahs.joinToString(" ") { "(${it.number}) ${it.english.trim()}" }
            sb.append(QUOTE_OPEN).append(english).append(QUOTE_CLOSE).append('\n')
        }
        val range = if (ayahs.size == 1) "${ayahs.first().number}" else "${ayahs.first().number}-${ayahs.last().number}"
        sb.append(REF).append("${surah.name} ${surah.number}:$range")
        return sb.toString()
    }

    fun hadith(collection: String, number: Int, english: String, arabic: String? = null): String {
        val sb = StringBuilder()
        if (!arabic.isNullOrBlank()) sb.append(arabic.trim()).append('\n')
        sb.append(QUOTE_OPEN).append(english.trim()).append(QUOTE_CLOSE).append('\n')
        sb.append(REF).append("${HadithCollections.title(collection)} $number")
        return sb.toString()
    }

    /** A source block with its own reference line, e.g. HadeethEnc's attribution and grade. */
    fun cited(reference: String, text: String, arabic: String? = null): String {
        val sb = StringBuilder()
        if (!arabic.isNullOrBlank()) sb.append(arabic.trim()).append('\n')
        sb.append(QUOTE_OPEN).append(text.trim()).append(QUOTE_CLOSE).append('\n')
        sb.append(REF).append(reference)
        return sb.toString()
    }

    /** Eastern Arabic numerals for ayah markers: 255 -> ٢٥٥ */
    fun arabicNumber(n: Int): String = n.toString().map { '٠' + (it - '0') }.joinToString("")
}

/** Splits a note into plain text and source blocks for rich display. Pure. */
object NoteBlocks {
    sealed interface Block {
        data class Text(val text: String) : Block
        data class Quran(val arabic: String, val translation: String?, val reference: String) : Block
        data class Source(val arabic: String?, val text: String, val reference: String) : Block
    }

    fun parse(note: String): List<Block> {
        val lines = note.split('\n')
        val out = mutableListOf<Block>()
        val plain = StringBuilder()
        fun flush() {
            if (plain.isNotEmpty()) {
                out += Block.Text(plain.toString().trimEnd('\n'))
                plain.clear()
            }
        }
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()
            val startsBlock = trimmed.startsWith(NoteFormat.QURAN_OPEN) ||
                trimmed.startsWith(NoteFormat.QUOTE_OPEN) ||
                (hasArabic(trimmed) && lines.getOrNull(i + 1)?.trim()?.startsWith(NoteFormat.QUOTE_OPEN) == true)
            // A block is at most 3 lines, closed by its "— reference" line.
            val refAt = if (!startsBlock) null
                else (i + 1..minOf(i + 3, lines.lastIndex)).firstOrNull { lines[it].trim().startsWith(NoteFormat.REF) }
            if (refAt != null) {
                val body = lines.subList(i, refAt).map { it.trim() }
                val reference = lines[refAt].trim().removePrefix(NoteFormat.REF).trim()
                val quranLine = body.firstOrNull { it.startsWith(NoteFormat.QURAN_OPEN) }
                val quoteLine = body.firstOrNull { it.startsWith(NoteFormat.QUOTE_OPEN) }
                flush()
                if (quranLine != null) {
                    out += Block.Quran(
                        arabic = quranLine.removePrefix(NoteFormat.QURAN_OPEN).removeSuffix(NoteFormat.QURAN_CLOSE).trim(),
                        translation = quoteLine?.let { unquote(it) },
                        reference = reference
                    )
                } else {
                    val arabic = body.firstOrNull { !it.startsWith(NoteFormat.QUOTE_OPEN) && it.isNotBlank() }
                    out += Block.Source(arabic, quoteLine?.let { unquote(it) } ?: "", reference)
                }
                i = refAt + 1
                continue
            }
            plain.append(line).append('\n')
            i++
        }
        flush()
        return out
    }

    private fun hasArabic(s: String) = s.any { it in '؀'..'ۿ' }

    private fun unquote(s: String) = s.removePrefix(NoteFormat.QUOTE_OPEN).removeSuffix(NoteFormat.QUOTE_CLOSE).trim()

    /** First meaningful line, for the notes list. */
    fun title(note: String): String =
        note.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() && !it.startsWith("/") }
            ?.let { if (it.startsWith(NoteFormat.REF)) it.removePrefix(NoteFormat.REF) else it }
            ?.take(80) ?: "Untitled note"
}
