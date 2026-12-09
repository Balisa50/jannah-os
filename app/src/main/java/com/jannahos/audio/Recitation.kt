package com.jannahos.audio

import android.content.Context
import com.jannahos.siraj.notes.SurahCatalog

/**
 * Verse-by-verse recitation streamed from the Islamic Network audio CDN (alquran.cloud).
 * Its terms: free; recitations may be streamed "for personal and educational use";
 * recitations stay the copyright of their reciters; apps should cache audio.
 * SIRAJ caches every ayah it plays, so a surah heard once plays again offline.
 *
 * Each reciter's slug and bitrate was checked against the CDN (first, middle and last ayah)
 * on 2026-12-09; some exist only at 64 kbps.
 */
object Recitation {
    data class Reciter(val id: String, val name: String, val slug: String, val bitrate: Int)

    val reciters = listOf(
        Reciter("alafasy", "Mishary Alafasy", "ar.alafasy", 128),
        Reciter("husary", "Mahmoud Khalil al-Husary", "ar.husary", 128),
        Reciter("husary_mujawwad", "Al-Husary (Mujawwad)", "ar.husarymujawwad", 128),
        Reciter("minshawi", "Muhammad Siddiq al-Minshawi", "ar.minshawi", 128),
        Reciter("abdulbasit", "Abdul Basit (Murattal)", "ar.abdulbasitmurattal", 64),
        Reciter("sudais", "Abdur-Rahman as-Sudais", "ar.abdurrahmaansudais", 64),
        Reciter("shuraym", "Sa'ud ash-Shuraym", "ar.saoodshuraym", 64),
        Reciter("maher", "Maher al-Muaiqly", "ar.mahermuaiqly", 128),
        Reciter("hudhaify", "Ali al-Hudhaify", "ar.hudhaify", 128),
        Reciter("ayyoub", "Muhammad Ayyoub", "ar.muhammadayyoub", 128),
        Reciter("jibreel", "Muhammad Jibreel", "ar.muhammadjibreel", 128),
        Reciter("shaatree", "Abu Bakr ash-Shatri", "ar.shaatree", 128),
        Reciter("ajamy", "Ahmed al-Ajamy", "ar.ahmedajamy", 128),
        Reciter("basfar", "Abdullah Basfar", "ar.abdullahbasfar", 64),
        Reciter("abdulsamad", "Abdul Samad", "ar.abdulsamad", 64)
    )

    private const val PREFS = "siraj_recitation"

    fun current(c: Context): Reciter {
        val id = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("reciter", null)
        return reciters.firstOrNull { it.id == id } ?: reciters.first()
    }

    fun setCurrent(c: Context, r: Reciter) =
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("reciter", r.id).apply()

    /** Ayahs before each surah, so (surah, ayah) maps to the Quran-wide number 1..6236. */
    private val offsets: IntArray = IntArray(115).also { o ->
        var sum = 0
        for (s in SurahCatalog.all) { o[s.number] = sum; sum += s.ayahCount }
    }

    fun globalAyah(surah: Int, ayah: Int): Int {
        require(surah in 1..114) { "surah $surah" }
        require(ayah in 1..ayahCount(surah)) { "ayah $surah:$ayah" }
        return offsets[surah] + ayah
    }

    fun ayahCount(surah: Int): Int = SurahCatalog.byNumber(surah)?.ayahCount ?: 0

    fun url(r: Reciter, surah: Int, ayah: Int): String =
        "https://cdn.islamic.network/quran/audio/${r.bitrate}/${r.slug}/${globalAyah(surah, ayah)}.mp3"

    /** One entry in the play queue. [bismillah] is the recited basmala before a surah. */
    data class Item(val surah: Int, val ayah: Int, val bismillah: Boolean = false) {
        val mediaId: String get() = if (bismillah) "b:$surah" else "$surah:$ayah"
    }

    /**
     * Pure: what to play for [surah] from ayah [from] to [to].
     * The per-ayah recordings of ayah 1 do not include the basmala (checked: 112:1 is ~3 s,
     * the basmala alone ~9 s), so it is played first, as recited, when starting a surah
     * from its beginning; never for al-Fatihah (where it is ayah 1) or at-Tawbah.
     */
    fun queue(surah: Int, from: Int, to: Int = ayahCount(surah)): List<Item> {
        val count = ayahCount(surah)
        if (count == 0) return emptyList()
        val start = from.coerceIn(1, count)
        val end = to.coerceIn(start, count)
        val ayahs = (start..end).map { Item(surah, it) }
        return if (start == 1 && surah != 1 && surah != 9) listOf(Item(surah, 1, bismillah = true)) + ayahs else ayahs
    }

    /** The basmala audio is al-Fatihah 1:1. */
    fun urlFor(r: Reciter, item: Item): String = if (item.bismillah) url(r, 1, 1) else url(r, item.surah, item.ayah)
}
