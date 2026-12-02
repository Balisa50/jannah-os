package com.jannahos.siraj.notes

import org.junit.Assert.assertEquals
import org.junit.Test

class QuranTextTest {
    @Test
    fun stripsBismillahFromAyahOneExceptFatihah() {
        assertEquals("الٓمٓ", QuranText.clean("${QuranText.BISMILLAH} الٓمٓ", 2, 1))
        assertEquals(QuranText.BISMILLAH, QuranText.clean("﻿${QuranText.BISMILLAH}", 1, 1))
        // Only ayah 1 is touched.
        assertEquals("${QuranText.BISMILLAH} x", QuranText.clean("${QuranText.BISMILLAH} x", 27, 30))
    }
}
