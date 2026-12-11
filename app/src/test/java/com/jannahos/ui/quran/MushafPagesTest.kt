package com.jannahos.ui.quran

import org.junit.Assert.assertEquals
import org.junit.Test

class MushafPagesTest {
    @Test
    fun everyAyahIsOnExactlyOnePageInOrder() {
        val all = (1..MushafPages.PAGES).flatMap { MushafPages.ayahsOn(it) }
        assertEquals(6236, all.size)
        assertEquals(all.distinct().size, all.size)
        assertEquals(1 to 1, all.first())
        assertEquals(114 to 6, all.last())
    }

    @Test
    fun knownPagesOfTheMadaniMushaf() {
        assertEquals((1..7).map { 1 to it }, MushafPages.ayahsOn(1))
        assertEquals(2 to 1, MushafPages.ayahsOn(2).first())
        assertEquals(42, MushafPages.pageOf(2, 255))
        assertEquals(604, MushafPages.pageOf(112, 1))
        assertEquals(604, MushafPages.pageOf(114, 6))
        assertEquals(582, MushafPages.pageOf(78, 1))
    }
}
