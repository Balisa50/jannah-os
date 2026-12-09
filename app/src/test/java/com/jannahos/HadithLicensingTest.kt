package com.jannahos

import com.jannahos.siraj.knowledge.HadeethEnc
import com.jannahos.siraj.notes.NoteBlocks
import com.jannahos.siraj.notes.NoteFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Hadith English ships only from HadeethEnc.com, whose terms require the text unmodified and
 * credited. The seven-collection file carries Arabic only.
 */
class HadithLicensingTest {
    private fun data(name: String) =
        File("../data/$name").takeIf { it.exists() } ?: File("data/$name")

    @Test
    fun collectionsFileCarriesNoEnglish() {
        val text = data("hadiths_merged.json").readText(Charsets.UTF_8)
        assertFalse("copyrighted English must not ship", text.contains("\"english\""))
        assertTrue(text.contains("\"arabic\""))
    }

    @Test
    fun hadeethEncSetIsCompleteAndGraded() {
        // Plain-text checks: org.json is only a stub in local unit tests.
        val text = data("hadeethenc_en.json").readText(Charsets.UTF_8)
        val count = Regex("\"hadeeth\":").findAll(text).count()
        assertTrue("expected the full English set, got $count", count > 2000)
        assertEquals(count, Regex("\"hadeeth_ar\":").findAll(text).count())
        assertFalse("an entry has no English", Regex("\"hadeeth\":\\s*(\"\"|null)").containsMatchIn(text))
        assertFalse("an entry has no Arabic", Regex("\"hadeeth_ar\":\\s*(\"\"|null)").containsMatchIn(text))
    }

    private val sample = HadeethEnc.Entry(
        id = 2962, title = "The first cases to be settled among people on the Day of Judgement will be the cases of blood (homicide)",
        english = "The first cases to be settled among people on the Day of Judgement will be the cases of blood (homicide).",
        attribution = "Agreed upon", grade = "Authentic", arabic = "", attributionAr = "", gradeAr = ""
    )

    @Test
    fun citationNamesAttributionGradeAndSource() {
        assertEquals("Agreed upon · Authentic · HadeethEnc.com #2962", sample.citation)
    }

    @Test
    fun searchNeedsEveryWordAndPrefersTitles() {
        assertTrue(HadeethEnc.score("judgement blood", sample) > 0)
        assertEquals(0, HadeethEnc.score("judgement prayer", sample))
        assertEquals(40, HadeethEnc.score("cases blood", sample))
    }

    @Test
    fun citedBlocksRoundTripInNotes() {
        val block = NoteFormat.cited(sample.citation, sample.english)
        val parsed = NoteBlocks.parse("before\n$block\nafter")
        val source = parsed[1] as NoteBlocks.Block.Source
        assertEquals(sample.citation, source.reference)
        assertEquals(sample.english, source.text)
    }
}
