package com.jannahos.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jannahos.QuranSearchEngine
import com.jannahos.ui.ScreenHeader
import com.jannahos.ui.pressClickable
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahSpacing
import com.jannahos.ui.theme.JannahType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

// Amiri Quran (SIL OFL). The KFGQPC Hafs font needs the King Fahd Complex's written approval to ship.
private val UthmanicHafs = com.jannahos.ui.quran.QuranTypography.AmiriQuran

@Composable
fun QuranSearchScreen(onBack: () -> Unit, onNavigateToPage: (Int) -> Unit) {
    BackHandler(onBack = onBack)
    val ctx = LocalContext.current
    val listState = rememberLazyListState()

    var query by remember { mutableStateOf("") }
    var searchMode by remember { mutableStateOf("quran") }
    var quranHits by remember { mutableStateOf<List<QuranSearchEngine.AyahResult>>(emptyList()) }
    var hadithHits by remember { mutableStateOf<List<QuranSearchEngine.HadithResult>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(query, searchMode) {
        val q = query.trim()
        if (q.length < 2) {
            quranHits = emptyList()
            hadithHits = emptyList()
            searchError = null
            loading = false
            searched = false
            return@LaunchedEffect
        }

        loading = true
        searchError = null
        delay(400)

        try {
            if (searchMode == "hadith") {
                val results = withContext(Dispatchers.IO) {
                    QuranSearchEngine.searchHadith(ctx, q)
                }
                hadithHits = results
                quranHits = emptyList()
            } else {
                val results = withContext(Dispatchers.IO) {
                    QuranSearchEngine.searchQuran(ctx, q)
                }
                quranHits = results
                hadithHits = emptyList()
            }
            searched = true
            loading = false
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            quranHits = emptyList()
            hadithHits = emptyList()
            searchError = "Search could not be completed. Try again in a moment."
            searched = true
            loading = false
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(JannahColors.Cream)) {
        ScreenHeader(title = "Search", eyebrow = "QURAN & HADITH", subtitle = "Find a passage or a reported narration", onBack = onBack)

        Column(Modifier.padding(horizontal = JannahSpacing.gutter)) {
            Spacer(Modifier.height(JannahSpacing.m))
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(if (searchMode == "quran") "Search Quran" else "Search Hadith", fontSize = 12.sp) },
                shape = RoundedCornerShape(12.dp)
            )
            Spacer(Modifier.height(JannahSpacing.s))
            Text("SEARCH IN", style = JannahType.eyebrow, color = JannahColors.Muted)
            Spacer(Modifier.height(JannahSpacing.s))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(50)).background(if (searchMode == "quran") JannahColors.Orange else JannahColors.Card).pressClickable { searchMode = "quran" }, contentAlignment = Alignment.Center) { Text("Quran", color = if (searchMode == "quran") JannahColors.OnOrange else JannahColors.Ink, fontWeight = FontWeight.Bold) }
                Box(Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(50)).background(if (searchMode == "hadith") JannahColors.Orange else JannahColors.Card).pressClickable { searchMode = "hadith" }, contentAlignment = Alignment.Center) { Text("Hadith", color = if (searchMode == "hadith") JannahColors.OnOrange else JannahColors.Ink, fontWeight = FontWeight.Bold) }
            }
            Spacer(Modifier.height(JannahSpacing.l))
        }

        LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(bottom = JannahSpacing.xxl)) {
            if (loading) {
                item { Text("Searching the local collection…", style = JannahType.bodySmall, color = JannahColors.Muted, modifier = Modifier.padding(JannahSpacing.gutter)) }
            } else if (searchError != null) {
                item {
                    Text(searchError!!, style = JannahType.bodySmall, color = JannahColors.Danger, modifier = Modifier.padding(JannahSpacing.gutter))
                }
            } else if (searched && quranHits.isEmpty() && hadithHits.isEmpty()) {
                item {
                    Column(Modifier.fillMaxWidth().padding(horizontal = JannahSpacing.gutter, vertical = JannahSpacing.xl), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No matches yet", fontFamily = com.jannahos.ui.theme.Barlow, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = JannahColors.Ink)
                        Spacer(Modifier.height(6.dp))
                        Text("Try a shorter phrase or a different spelling.", style = JannahType.bodySmall, color = JannahColors.Muted, textAlign = TextAlign.Center)
                    }
                }
            } else if (searchMode == "hadith" && hadithHits.isNotEmpty()) {
                items(hadithHits.size) { i ->
                    val h = hadithHits[i]
                    Column(Modifier.fillMaxWidth().padding(horizontal = JannahSpacing.gutter, vertical = JannahSpacing.m)) {
                        Text("${h.collection.uppercase()} · ${h.number}", style = JannahType.micro, color = JannahColors.OrangeDeep, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        if (h.arabic.isNotBlank()) {
                            Text(stripAllArabicMarks(h.arabic), fontFamily = UthmanicHafs, fontSize = 22.sp, color = JannahColors.Ink, textAlign = TextAlign.End, lineHeight = 36.sp, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(8.dp))
                        }
                        Text(
                            "BUNDLED HADITH EXCERPT · EDITION AND GRADING NOT VERIFIED",
                            style = JannahType.micro,
                            color = JannahColors.OrangeDeep,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(h.english, style = JannahType.bodySmall, color = JannahColors.Body, lineHeight = 22.sp)
                    }
                    Box(Modifier.fillMaxWidth().padding(horizontal = JannahSpacing.gutter).height(1.dp).background(JannahColors.Border))
                }
            } else if (searchMode == "quran" && quranHits.isNotEmpty()) {
                items(quranHits.size) { i ->
                    val a = quranHits[i]
                    Column(Modifier.fillMaxWidth().padding(horizontal = JannahSpacing.gutter, vertical = JannahSpacing.m)) {
                        Text("Surah ${a.surah} · Ayah ${a.ayah}", style = JannahType.micro, color = JannahColors.OrangeDeep, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Text(stripAllArabicMarks(a.arabic), fontFamily = UthmanicHafs, fontSize = 24.sp, color = JannahColors.Ink, textAlign = TextAlign.End, lineHeight = 40.sp, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "BUNDLED ENGLISH TRANSLATION · TRANSLATOR AND EDITION NOT IDENTIFIED",
                            style = JannahType.micro,
                            color = JannahColors.OrangeDeep,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(a.english, style = JannahType.bodySmall, color = JannahColors.Body, lineHeight = 22.sp)
                    }
                    Box(Modifier.fillMaxWidth().padding(horizontal = JannahSpacing.gutter).height(1.dp).background(JannahColors.Border))
                }
            }
        }
    }
}

// ULTIMATE DOT REMOVER: Keeps only standard Arabic letters and spaces
private fun stripAllArabicMarks(text: String): String {
    val pattern = Regex("[^\\u0621-\\u064A\\s]")
    return text.replace(pattern, "").replace(Regex("\\s+"), " ").trim()
}
