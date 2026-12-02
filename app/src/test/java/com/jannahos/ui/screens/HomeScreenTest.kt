package com.jannahos.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeScreenTest {
    @Test
    fun untilTextReadsNaturally() {
        val m = 60_000L
        assertEquals("now", untilText(30_000L, 0L))
        assertEquals("12 min", untilText(12 * m, 0L))
        assertEquals("1h 05m", untilText(65 * m, 0L))
        assertEquals("now", untilText(0L, 5 * m))
    }
}
