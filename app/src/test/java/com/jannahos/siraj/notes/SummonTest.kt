package com.jannahos.siraj.notes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SummonTest {
    @Test
    fun catalogIsComplete() {
        assertEquals(114, SurahCatalog.all.size)
        assertEquals(6236, SurahCatalog.all.sumOf { it.ayahCount })
        assertEquals(286, SurahCatalog.byNumber(2)!!.ayahCount)
    }

    @Test
    fun findsSurahsByManySpellings() {
        assertEquals(2, SurahCatalog.find("al-baqarah")?.number)
        assertEquals(2, SurahCatalog.find("Baqara")?.number)
        assertEquals(36, SurahCatalog.find("yaseen")?.number)
        assertEquals(18, SurahCatalog.find("kahf")?.number)
        assertEquals(112, SurahCatalog.find("112")?.number)
    }

    @Test
    fun parsesQuranReferences() {
        assertEquals(SummonQuery.QuranRef(2, 255, 255), SummonParser.parse("/q 2:255"))
        assertEquals(SummonQuery.QuranRef(2, 255, 257), SummonParser.parse("/q 2:255-257"))
        assertEquals(SummonQuery.QuranRef(2, 255, 255), SummonParser.parse("/quran baqarah 255"))
        assertEquals(SummonQuery.QuranRef(2, 255, 255), SummonParser.parse("/q kursi"))
        assertEquals(SummonQuery.QuranRef(18, 1, 5), SummonParser.parse("/q kahf"))
        assertEquals(SummonQuery.QuranRef(112, 1, 4), SummonParser.parse("/q 112"))
        assertEquals(SummonQuery.QuranSearch("patience"), SummonParser.parse("/q patience"))
    }

    @Test
    fun rejectsImpossibleAyahs() {
        assertNull(SummonParser.parse("/q 1:8"))
        assertNull(SummonParser.parse("/q 115:1"))
        assertNull(SummonParser.parse("/q 2:1-40")) // over the 20-ayah limit
    }

    @Test
    fun parsesHadithCommands() {
        assertEquals(SummonQuery.HadithRef("bukhari", 1), SummonParser.parse("/h bukhari 1"))
        assertEquals(SummonQuery.HadithRef("abudawud", 4031), SummonParser.parse("/hadith abu dawud 4031"))
        assertEquals(SummonQuery.HadithRef("nawawi", 13), SummonParser.parse("/n 13"))
        assertEquals(SummonQuery.HadithSearch("intentions"), SummonParser.parse("/h intentions"))
        assertNull(SummonParser.parse("/n 99"))
    }

    @Test
    fun detectsCommandAtCursorOnly() {
        val text = "My notes on patience\nsee /q 2:153"
        val active = SummonParser.active(text, text.length)!!
        assertEquals(text.indexOf("/q"), active.start)
        assertEquals(SummonQuery.QuranRef(2, 153, 153), active.query)

        assertNull(SummonParser.active("a url http://x/q 1", 18))
        assertNull(SummonParser.active("plain line", 10))
        assertNull(SummonParser.active("/q 2:255\nnext line", 18))
    }

    @Test
    fun formatsAndParsesBlocksRoundTrip() {
        val surah = SurahCatalog.byNumber(112)!!
        val block = NoteFormat.quran(surah, listOf(NoteFormat.Ayah(1, "قُلْ هُوَ ٱللَّهُ أَحَدٌ", "Say, He is Allah, One")))
        assertTrue(block.endsWith("Al-Ikhlas 112:1"))
        assertTrue(block.contains("١"))

        val hadith = NoteFormat.hadith("bukhari", 1, "Actions are by intentions.")
        val note = "Reflection\n$block\nmiddle text\n$hadith\nend"
        val blocks = NoteBlocks.parse(note)
        assertEquals(5, blocks.size)
        assertEquals(NoteBlocks.Block.Text("Reflection"), blocks[0])
        val quran = blocks[1] as NoteBlocks.Block.Quran
        assertEquals("Al-Ikhlas 112:1", quran.reference)
        assertEquals("(1) Say, He is Allah, One", quran.translation)
        val source = blocks[3] as NoteBlocks.Block.Source
        assertEquals("Sahih al-Bukhari 1", source.reference)
        assertEquals("Actions are by intentions.", source.text)
        assertEquals(NoteBlocks.Block.Text("end"), blocks[4])
    }

    @Test
    fun titleSkipsCommandsAndEmptyLines() {
        assertEquals("Tafsir notes", NoteBlocks.title("\n/q 2:255\nTafsir notes\nmore"))
        assertEquals("Untitled note", NoteBlocks.title(""))
    }
}
