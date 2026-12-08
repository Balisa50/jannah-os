package com.jannahos.ui.quran

import com.jannahos.QuranStore
import com.jannahos.siraj.notes.Surah
import com.jannahos.siraj.notes.SurahCatalog

/**
 * What is on each page of the 604-page Madani mushaf (the bundled page images).
 * Pure and unit-tested, so the page reader always knows its surah and juz.
 */
object MushafIndex {
    const val PAGES = 604

    /** First page of each juz in the 604-page Madani mushaf. */
    private val juzStart = intArrayOf(
        1, 22, 42, 62, 82, 102, 121, 142, 162, 182, 201, 222, 242, 262, 282,
        302, 322, 342, 362, 382, 402, 422, 442, 462, 482, 502, 522, 542, 562, 582
    )

    fun juzOf(page: Int): Int {
        val p = page.coerceIn(1, PAGES)
        return juzStart.indexOfLast { it <= p } + 1
    }

    fun firstPage(surah: Int): Int = QuranStore.firstPageOfSurah(surah.coerceIn(1, 114))

    /** Every surah that has ayahs on [page], in order. */
    fun surahsOn(page: Int): List<Surah> {
        val p = page.coerceIn(1, PAGES)
        return SurahCatalog.all.filter { s ->
            val start = firstPage(s.number)
            val nextStart = if (s.number == 114) PAGES + 1 else firstPage(s.number + 1)
            // A surah runs from its first page up to the page where the next one starts
            // (the next surah usually begins part-way down that page).
            // On a boundary page both surahs are listed; without per-ayah page data we never
            // claim a page holds only one when it might hold two.
            start <= p && p <= maxOf(start, nextStart)
        }
    }

    /** Short header label: "Al-Kahf" or "Al-Falaq · An-Nas". */
    fun label(page: Int): String {
        val s = surahsOn(page)
        return when {
            s.isEmpty() -> "Page $page"
            s.size == 1 -> s.first().name
            else -> "${s.first().name} · ${s.last().name}"
        }
    }

    fun arabicLabel(page: Int): String = surahsOn(page).firstOrNull()?.arabicName.orEmpty()
}
