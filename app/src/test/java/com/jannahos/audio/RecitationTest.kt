package com.jannahos.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecitationTest {
    private val alafasy = Recitation.reciters.first { it.id == "alafasy" }

    @Test
    fun quranWideNumberingMatchesTheCdn() {
        assertEquals(1, Recitation.globalAyah(1, 1))
        assertEquals(8, Recitation.globalAyah(2, 1))
        assertEquals(262, Recitation.globalAyah(2, 255))
        assertEquals(6222, Recitation.globalAyah(112, 1))
        assertEquals(6236, Recitation.globalAyah(114, 6))
    }

    @Test
    fun urlsUseEachReciterSlugAndBitrate() {
        assertEquals("https://cdn.islamic.network/quran/audio/128/ar.alafasy/262.mp3", Recitation.url(alafasy, 2, 255))
        val sudais = Recitation.reciters.first { it.id == "sudais" }
        assertTrue(Recitation.url(sudais, 1, 1).contains("/64/ar.abdurrahmaansudais/"))
    }

    @Test
    fun bismillahIsRecitedBeforeASurahStartedFromTheTop() {
        val q = Recitation.queue(112, 1)
        assertTrue(q.first().bismillah)
        assertEquals(5, q.size)
        assertEquals("https://cdn.islamic.network/quran/audio/128/ar.alafasy/1.mp3", Recitation.urlFor(alafasy, q.first()))
    }

    @Test
    fun noSeparateBismillahForFatihahTawbahOrMidSurah() {
        assertFalse(Recitation.queue(1, 1).first().bismillah)
        assertEquals(7, Recitation.queue(1, 1).size)
        assertFalse(Recitation.queue(9, 1).first().bismillah)
        assertFalse(Recitation.queue(2, 255).first().bismillah)
        assertEquals(listOf(255, 256, 257), Recitation.queue(2, 255, 257).map { it.ayah })
    }

    @Test
    fun mediaIdsRoundTrip() {
        assertEquals(2 to 255, PlaybackBus.parse(Recitation.Item(2, 255).mediaId))
        assertEquals(112 to 0, PlaybackBus.parse(Recitation.Item(112, 1, bismillah = true).mediaId))
    }
}
