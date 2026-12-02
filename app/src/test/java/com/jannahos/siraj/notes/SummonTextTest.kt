package com.jannahos.siraj.notes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SummonTextTest {
    @Test
    fun bareSelectionsBecomeQueries() {
        assertEquals(SummonQuery.QuranRef(2, 255, 255), SummonText.toQuery("2:255"))
        assertEquals(SummonQuery.QuranRef(18, 10, 10), SummonText.toQuery(" kahf 10 "))
        assertEquals(SummonQuery.HadithRef("bukhari", 1), SummonText.toQuery("bukhari 1"))
        assertEquals(SummonQuery.HadithRef("nawawi", 13), SummonText.toQuery("/n 13"))
        assertEquals(SummonQuery.QuranSearch("patience"), SummonText.toQuery("patience"))
        assertNull(SummonText.toQuery("  "))
    }
}
