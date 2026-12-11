package com.jannahos.ui.kit

import org.junit.Assert.assertEquals
import org.junit.Test

class MarkdownLiteTest {
    @Test
    fun boldBulletsAndHeadingsLoseTheirMarkers() {
        val r = MarkdownLite.render("## Help\n- **Coding** - write snippets\n* plain\nIt is **really** good")
        assertEquals("Help\n• Coding - write snippets\n• plain\nIt is really good", r.text)
        assertEquals(3, r.spanStyles.size)
    }
}
