package com.jannahos.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jannahos.KhatmStore
import com.jannahos.QuranReaderPrefs
import com.jannahos.siraj.notes.SurahCatalog
import com.jannahos.ui.quran.QuranTypography
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahType

@Composable
fun QuranTabScreen(
    onOpenSurah: (surah: Int, ayah: Int) -> Unit = { _, _ -> },
    onNavigateToSearch: () -> Unit = {},
    onNavigateToPlan: () -> Unit = {},
    onOpenMushaf: () -> Unit = {}
) {
    val ctx = LocalContext.current
    val lastSurah = remember { QuranReaderPrefs.lastSurah(ctx) }
    val lastAyah = remember { QuranReaderPrefs.lastAyah(ctx) }
    val completedDays = remember { runCatching { KhatmStore.getCompleted(ctx) }.getOrDefault(0) }
    var filter by remember { mutableStateOf("") }
    val surahs = remember(filter) {
        val f = filter.trim().lowercase()
        if (f.isEmpty()) SurahCatalog.all
        else SurahCatalog.all.filter { it.name.lowercase().contains(f) || it.number.toString() == f || it.arabicName.contains(filter.trim()) }
    }

    LazyColumn(Modifier.fillMaxSize().background(JannahColors.Cream)) {
        item {
            Column(Modifier.padding(horizontal = 24.dp).padding(top = 28.dp, bottom = 8.dp)) {
                Text("القرآن الكريم", style = QuranTypography.arabic(30.sp).copy(textAlign = TextAlign.Start, color = JannahColors.OrangeDeep))
                Text("Quran", fontFamily = com.jannahos.ui.theme.Barlow, fontSize = 40.sp, color = JannahColors.Ink)
            }
        }

        val continueSurah = SurahCatalog.byNumber(lastSurah)
        if (continueSurah != null) {
            item {
                Column(
                    Modifier.padding(horizontal = 20.dp, vertical = 10.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp))
                        .background(JannahColors.Ink).clickable { onOpenSurah(continueSurah.number, lastAyah.coerceAtLeast(1)) }
                        .padding(22.dp)
                ) {
                    Text("CONTINUE READING", style = JannahType.eyebrow, color = JannahColors.Orange)
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(continueSurah.name, fontFamily = com.jannahos.ui.theme.Barlow, fontSize = 26.sp, color = JannahColors.Cream)
                            Text("Ayah ${lastAyah.coerceAtLeast(1)} of ${continueSurah.ayahCount}", style = JannahType.caption, color = JannahColors.Faint)
                        }
                        Text(continueSurah.arabicName, style = QuranTypography.arabic(28.sp).copy(color = JannahColors.Cream, textAlign = TextAlign.End))
                    }
                }
            }
        }

        item {
            Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickAction("Search", Modifier.weight(1f), onNavigateToSearch)
                QuickAction("Mushaf", Modifier.weight(1f), onOpenMushaf)
                QuickAction(if (completedDays == 0) "Plan" else "Plan · $completedDays", Modifier.weight(1f), onNavigateToPlan)
            }
        }

        item {
            Box(
                Modifier.padding(horizontal = 20.dp, vertical = 10.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(JannahColors.SurfaceAlt).padding(horizontal = 16.dp, vertical = 13.dp)
            ) {
                if (filter.isEmpty()) Text("Find a surah", style = JannahType.body, color = JannahColors.Faint)
                BasicTextField(filter, { filter = it }, singleLine = true, textStyle = JannahType.body.copy(color = JannahColors.Ink),
                    cursorBrush = SolidColor(JannahColors.Orange), modifier = Modifier.fillMaxWidth())
            }
        }

        items(surahs, key = { it.number }) { s ->
            Row(
                Modifier.fillMaxWidth().clickable { onOpenSurah(s.number, 1) }.padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, JannahColors.Border, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center) {
                    Text("${s.number}", style = JannahType.caption.copy(fontWeight = FontWeight.SemiBold), color = JannahColors.Muted)
                }
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(s.name, style = JannahType.body.copy(fontWeight = FontWeight.SemiBold), color = JannahColors.Ink)
                    Text("${s.ayahCount} ayahs", style = JannahType.caption, color = JannahColors.Faint)
                }
                Text(s.arabicName, style = QuranTypography.arabic(22.sp).copy(textAlign = TextAlign.End))
            }
            HorizontalDivider(color = JannahColors.Divider, modifier = Modifier.padding(horizontal = 24.dp))
        }
        item { Spacer(Modifier.height(40.dp)) }
    }
}

@Composable
private fun QuickAction(label: String, modifier: Modifier, onClick: () -> Unit) {
    Text(label, modifier = modifier.clip(RoundedCornerShape(50)).border(1.dp, JannahColors.Border, RoundedCornerShape(50))
        .clickable(onClick = onClick).padding(vertical = 13.dp),
        style = JannahType.button, color = JannahColors.Ink, textAlign = TextAlign.Center)
}
