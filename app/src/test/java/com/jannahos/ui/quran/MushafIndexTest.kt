package com.jannahos.ui.quran

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MushafIndexTest {
    @Test
    fun juzBoundaries() {
        assertEquals(1, MushafIndex.juzOf(1))
        assertEquals(1, MushafIndex.juzOf(21))
        assertEquals(2, MushafIndex.juzOf(22))
        assertEquals(15, MushafIndex.juzOf(293))
        assertEquals(30, MushafIndex.juzOf(604))
    }

    @Test
    fun knowsTheSurahOnAPage() {
        assertEquals(18, MushafIndex.surahsOn(293).last().number)  // Al-Kahf begins on 293
        assertEquals("Al-Fatihah", MushafIndex.label(1))
        assertEquals(listOf(4), MushafIndex.surahsOn(100).map { it.number })  // An-Nisa, pages 77-106
        assertTrue(MushafIndex.surahsOn(604).map { it.number }.containsAll(listOf(112, 113, 114)))
    }
}
