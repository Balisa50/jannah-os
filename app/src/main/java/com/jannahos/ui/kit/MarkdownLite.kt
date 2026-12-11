package com.jannahos.ui.kit

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

/**
 * The little Markdown AI replies use: **bold**, "- " / "* " bullets and "#" headings.
 * Everything else stays plain text; nothing is ever turned into a link.
 */
object MarkdownLite {
    private val bold = Regex("\\*\\*(.+?)\\*\\*")

    fun render(text: String): AnnotatedString = buildAnnotatedString {
        text.lines().forEachIndexed { i, raw ->
            if (i > 0) append("\n")
            var line = raw
            val heading = Regex("^#{1,6}\\s+").find(line)
            when {
                heading != null -> {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(line.substring(heading.range.last + 1).replace("**", "")) }
                    return@forEachIndexed
                }
                Regex("^\\s*[-*]\\s+").containsMatchIn(line) -> line = "• " + line.replaceFirst(Regex("^\\s*[-*]\\s+"), "")
            }
            var last = 0
            bold.findAll(line).forEach { m ->
                append(line.substring(last, m.range.first))
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(m.groupValues[1]) }
                last = m.range.last + 1
            }
            append(line.substring(last))
        }
    }
}
