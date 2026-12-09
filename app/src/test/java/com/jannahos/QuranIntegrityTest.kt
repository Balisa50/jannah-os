package com.jannahos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/**
 * Tanzil's terms allow redistribution only of the verbatim text, so any change to the
 * bundled Quran files fails the build. Checksums are of the files as committed
 * (2026-12-09), with line endings normalised so Windows and CI agree.
 */
class QuranIntegrityTest {
    private fun asset(name: String) =
        File("src/main/assets/$name").takeIf { it.exists() } ?: File("app/src/main/assets/$name")

    private fun sha256OfText(file: File): String {
        val normalised = file.readText(Charsets.UTF_8).replace("\r\n", "\n").toByteArray(Charsets.UTF_8)
        return MessageDigest.getInstance("SHA-256").digest(normalised).joinToString("") { "%02x".format(it) }
    }

    @Test
    fun tanzilUthmaniFileIsUnchanged() {
        assertEquals(
            "92bec96789c71f378556e4c7d5663b053b8409551f848897498332c33333c064",
            sha256OfText(asset("quran_uthmani.json"))
        )
    }

    @Test
    fun readerQuranFileIsUnchanged() {
        assertEquals(
            "55f95c89c0f380af3e0ca123efe5f7e19ccf252d94c78c99f9655326dd767c13",
            sha256OfText(asset("quran_merged.json"))
        )
    }

    @Test
    fun readerHasEveryAyahAndPublicDomainEnglish() {
        val text = asset("quran_merged.json").readText(Charsets.UTF_8)
        assertEquals(6236, Regex("\"surah\"").findAll(text).count())
        assertTrue("English must be Pickthall (public domain)", text.contains("In the name of Allah, the Beneficent, the Merciful."))
        assertTrue("Saheeh International (copyrighted) must not ship", !text.contains("the Entirely Merciful"))
    }
}
