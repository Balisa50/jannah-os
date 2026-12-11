package com.jannahos.ui.quran

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.CompositionLocalProvider
import com.jannahos.QuranTextStore
import com.jannahos.siraj.notes.NoteFormat
import com.jannahos.siraj.notes.QuranText
import com.jannahos.siraj.notes.SurahCatalog
import com.jannahos.ui.theme.JannahColors

/**
 * One mushaf page drawn from the bundled Tanzil text (not a picture): the same ayahs the
 * printed Madani page carries, with surah headers and the basmala, every ayah tappable.
 * [recitingId] ("surah:ayah") is highlighted while it is being recited.
 */
@Composable
fun MushafTextPage(
    page: Int,
    text: Map<Pair<Int, Int>, QuranTextStore.Ayah>,
    recitingId: String?,
    fontSize: Int,
    onAyahTap: (surah: Int, ayah: Int) -> Unit
) {
    val ayahs = MushafPages.ayahsOn(page)
    // Split the page into runs of one surah, so a new surah gets its header.
    val runs = ayahs.fold(mutableListOf<MutableList<Pair<Int, Int>>>()) { acc, a ->
        if (acc.isEmpty() || acc.last().first().first != a.first) acc.add(mutableListOf(a)) else acc.last().add(a)
        acc
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            runs.forEach { run ->
                val surah = run.first().first
                if (run.first().second == 1) {
                    SurahBanner(surah)
                    if (surah != 1 && surah != 9) {
                        Text(QuranText.BISMILLAH, style = QuranTypography.arabic((fontSize - 2).sp).copy(textAlign = TextAlign.Center),
                            modifier = Modifier.fillMaxWidth())
                    }
                }
                val annotated = buildAnnotatedString {
                    run.forEach { (s, a) ->
                        val ayah = text[s to a] ?: return@forEach
                        val id = "$s:$a"
                        val start = length
                        val words = QuranText.clean(ayah.arabic, s, a)
                        if (id == recitingId) {
                            withStyle(SpanStyle(background = JannahColors.OrangeSoft)) { append(words) }
                        } else append(words)
                        append(" ")
                        withStyle(SpanStyle(color = JannahColors.Orange)) { append("۝" + NoteFormat.arabicNumber(a)) }
                        append(" ")
                        addStringAnnotation("ayah", id, start, length)
                    }
                }
                ClickableText(
                    text = annotated,
                    style = QuranTypography.arabic(fontSize.sp).copy(color = JannahColors.Ink, textAlign = TextAlign.Justify),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { offset ->
                        annotated.getStringAnnotations("ayah", offset, offset).firstOrNull()?.item?.split(':')?.let { (s, a) ->
                            onAyahTap(s.toInt(), a.toInt())
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun SurahBanner(surah: Int) {
    val s = SurahCatalog.byNumber(surah) ?: return
    Box(
        Modifier.fillMaxWidth().border(1.dp, JannahColors.Orange.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text("سورة ${s.arabicName}", style = QuranTypography.arabic(24.sp).copy(color = JannahColors.Orange, textAlign = TextAlign.Center))
    }
}
