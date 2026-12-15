package com.jannahos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Every on-screen string has Arabic, and the Arabic keeps the same {0}, {1} placeholders. */
class ArabicTextTest {
    private fun unescape(s: String): String = Regex("""\\(u[0-9a-fA-F]{4}|.)""").replace(s) { m ->
        val e = m.groupValues[1]
        when {
            e.startsWith("u") -> e.substring(1).toInt(16).toChar().toString()
            e == "n" -> "\n"
            else -> e
        }
    }

    private val notText = setOf("SIRAJ1|fajr=a:20|...")

    @Test
    fun everyStringOnScreenHasArabic() {
        val src = File("src/main/java")
        assertTrue("run from the app module", src.isDirectory)
        val keys = src.walk().filter { it.extension == "kt" }.flatMap { f ->
            Regex("""\btr\("((?:[^"\\]|\\.)*)"""").findAll(f.readText()).map { unescape(it.groupValues[1]) }
        }.toSet() - notText
        val missing = keys.filter { it !in ArabicText.map }
        assertEquals("Strings without Arabic: $missing", emptyList<String>(), missing)
    }

    @Test
    fun placeholdersMatch() {
        val ph = Regex("""\{\d+\}""")
        ArabicText.map.forEach { (en, ar) ->
            assertEquals("placeholders differ for \"$en\"", ph.findAll(en).map { it.value }.toSet(), ph.findAll(ar).map { it.value }.toSet())
        }
    }

    @Test
    fun fillPutsArgumentsInPlace() {
        assertEquals("Asr in 10 min", fill("{0} in {1} min", "Asr", 10))
        assertEquals("الصلاة القادمة · العصر", fill("الصلاة القادمة · {0}", "العصر"))
    }
}
