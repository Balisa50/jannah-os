package com.jannahos.siraj.knowledge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GroundedAnswerTest {
    @Test
    fun keywordsDropFillerAndMapIslamicSpellings() {
        val k = GroundedAnswer.localKeywords("hello good day please get me the hadith about jibril")
        assertTrue("jibril" in k)
        assertTrue("gabriel" in k)
        assertFalse("hello" in k)
        assertFalse("hadith" in k)
    }

    @Test
    fun titleMatchesCountDouble() {
        assertEquals(3, GroundedAnswer.score(listOf("gabriel", "faith"), "Gabriel came", "about faith"))
        assertEquals(0, GroundedAnswer.score(listOf("moses"), "Gabriel came", "about faith"))
    }
}
