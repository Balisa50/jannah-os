package com.jannahos.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jannahos.KhatmStore
import com.jannahos.siraj.notes.SurahCatalog
import com.jannahos.ui.quran.MushafIndex
import com.jannahos.ui.quran.QuranTypography
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahType
import kotlinx.coroutines.launch

private const val PREFS = "siraj_mushaf"

fun lastMushafPage(context: android.content.Context): Int =
    context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).getInt("last_page", 1).coerceIn(1, MushafIndex.PAGES)

/**
 * The mushaf (604 Madani pages) drawn from the Quran text, read like a real mushaf:
 * swipes right-to-left, always the whole Quran, opens on the page asked for,
 * shows the surah and juz of every page, and jumps to any surah from the header.
 * When [portionEnd] is set (Quran plan), today's portion ends on that page.
 */
@Composable
fun MushafPageScreen(startPage: Int, portionEnd: Int? = null, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf<Map<Pair<Int, Int>, com.jannahos.QuranTextStore.Ayah>>(emptyMap()) }
    LaunchedEffect(Unit) {
        text = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.jannahos.QuranTextStore.load(ctx).associateBy { it.surah to it.ayah }
        }
    }
    val playback by com.jannahos.audio.PlaybackBus.state.collectAsState()
    var tapped by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var pickingReciter by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(toast) { if (toast != null) { kotlinx.coroutines.delay(1600); toast = null } }
    val pager = rememberPagerState(initialPage = (startPage.coerceIn(1, MushafIndex.PAGES) - 1)) { MushafIndex.PAGES }
    val page = pager.currentPage + 1
    var picker by remember { mutableStateOf(false) }
    var portionDone by remember { mutableStateOf(false) }

    BackHandler { if (tapped != null) tapped = null else if (pickingReciter) pickingReciter = false else if (picker) picker = false else onBack() }

    // Follow the recitation onto the page it is on.
    LaunchedEffect(playback.surah, playback.ayah) {
        if (playback.active && playback.ayah > 0) {
            val target = com.jannahos.ui.quran.MushafPages.pageOf(playback.surah, playback.ayah) - 1
            if (target != pager.currentPage) pager.animateScrollToPage(target)
        }
    }

    LaunchedEffect(page) {
        ctx.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).edit().putInt("last_page", page).apply()
        if (portionEnd != null && page == portionEnd) portionDone = true
    }

    Box(Modifier.fillMaxSize().background(JannahColors.Cream)) {
        Column(Modifier.fillMaxSize()) {
            // Header: where you are. Tap to jump to any surah.
            Row(
                Modifier.fillMaxWidth().background(JannahColors.Cream).windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("←", style = JannahType.title, color = JannahColors.Ink,
                    modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onBack).padding(horizontal = 12.dp, vertical = 6.dp))
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { picker = true }.padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(MushafIndex.label(page) + "  ▾", style = JannahType.body.copy(fontWeight = FontWeight.SemiBold), color = JannahColors.Ink)
                    Text("Juz ${MushafIndex.juzOf(page)} · Page $page of ${MushafIndex.PAGES}", style = JannahType.caption, color = JannahColors.Muted)
                }
                Text(MushafIndex.arabicLabel(page), style = QuranTypography.arabic(24.sp).copy(color = JannahColors.OrangeDeep, textAlign = TextAlign.End),
                    modifier = Modifier.padding(end = 12.dp))
            }

            // Right-to-left like a printed mushaf: the next page is to the left.
            HorizontalPager(
                state = pager,
                reverseLayout = true,
                beyondViewportPageCount = 1,
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) { index ->
                val p = index + 1
                if (text.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Opening the mushaf\u2026", style = JannahType.body, color = JannahColors.Muted)
                    }
                } else {
                    com.jannahos.ui.quran.MushafTextPage(
                        page = p,
                        text = text,
                        recitingId = if (playback.active && playback.ayah > 0) "${playback.surah}:${playback.ayah}" else null,
                        fontSize = 24,
                        onAyahTap = { s, a -> tapped = s to a }
                    )
                }
            }

            if (portionEnd != null) {
                Text(
                    if (page >= portionEnd) "Today's portion is complete" else "Today's portion ends on page $portionEnd",
                    style = JannahType.caption, color = JannahColors.Muted, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().background(JannahColors.Cream)
                        .windowInsetsPadding(WindowInsets.navigationBars).padding(vertical = 8.dp)
                )
            }
        }

        if (playback.active || playback.error != null) {
            com.jannahos.ui.quran.PlayerBar(
                state = playback,
                modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBars),
                onReciter = { pickingReciter = true }
            )
        }
        if (pickingReciter) {
            com.jannahos.ui.quran.ReciterPicker(onDismiss = { pickingReciter = false }) { r ->
                com.jannahos.audio.Recitation.setCurrent(ctx, r)
                pickingReciter = false
                if (playback.active) com.jannahos.audio.QuranPlaybackService.play(ctx, playback.surah, playback.ayah.coerceAtLeast(1))
            }
        }
        tapped?.let { (s, a) ->
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).clickable { tapped = null }, contentAlignment = Alignment.BottomCenter) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(JannahColors.Surface)
                        .clickable(enabled = false) {}.windowInsetsPadding(WindowInsets.navigationBars).padding(22.dp)
                ) {
                    Text("${SurahCatalog.byNumber(s)?.name.orEmpty()} $s:$a", style = JannahType.eyebrow, color = JannahColors.OrangeDeep)
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Play from here", style = JannahType.button, color = JannahColors.OnOrange,
                            modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(JannahColors.Orange)
                                .clickable { com.jannahos.audio.QuranPlaybackService.play(ctx, s, a); tapped = null }
                                .padding(horizontal = 16.dp, vertical = 12.dp))
                        Text("Copy", style = JannahType.button, color = JannahColors.Ink,
                            modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(JannahColors.Card)
                                .clickable {
                                    val ayah = text[s to a]
                                    val surah = SurahCatalog.byNumber(s)
                                    if (ayah != null && surah != null) {
                                        val block = com.jannahos.siraj.notes.NoteFormat.quran(surah, listOf(
                                            com.jannahos.siraj.notes.NoteFormat.Ayah(a, com.jannahos.siraj.notes.QuranText.clean(ayah.arabic, s, a), ayah.english)))
                                        val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                        cm.setPrimaryClip(android.content.ClipData.newPlainText("Quran", block))
                                        toast = "Copied"
                                    }
                                    tapped = null
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp))
                    }
                }
            }
        }
        toast?.let {
            Text(it, style = JannahType.caption, color = JannahColors.Cream,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 110.dp).clip(RoundedCornerShape(50))
                    .background(JannahColors.Ink).padding(horizontal = 18.dp, vertical = 10.dp))
        }

        if (picker) {
            Column(
                Modifier.fillMaxSize().background(JannahColors.Cream).windowInsetsPadding(WindowInsets.statusBars)
            ) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("←", style = JannahType.title, color = JannahColors.Ink,
                        modifier = Modifier.clip(RoundedCornerShape(50)).clickable { picker = false }.padding(horizontal = 12.dp, vertical = 6.dp))
                    Text("Go to surah", style = JannahType.title, color = JannahColors.Ink)
                }
                LazyColumn(Modifier.weight(1f)) {
                    items(SurahCatalog.all, key = { it.number }) { s ->
                        val first = MushafIndex.firstPage(s.number)
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                picker = false
                                scope.launch { pager.scrollToPage(first - 1) }
                            }.padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("${s.number}. ${s.name}", style = JannahType.body, color = JannahColors.Ink)
                                Text("Page $first · Juz ${MushafIndex.juzOf(first)}", style = JannahType.caption, color = JannahColors.Muted)
                            }
                            Text(s.arabicName, style = QuranTypography.arabic(22.sp).copy(textAlign = TextAlign.End))
                        }
                        HorizontalDivider(color = JannahColors.Divider, modifier = Modifier.padding(horizontal = 20.dp))
                    }
                }
            }
        }

        if (portionDone) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable { }, contentAlignment = Alignment.BottomCenter) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(JannahColors.Surface)
                        .windowInsetsPadding(WindowInsets.navigationBars).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Today's portion is complete.", style = JannahType.title, color = JannahColors.Ink)
                    Spacer(Modifier.height(20.dp))
                    Text("Done for today", style = JannahType.button, color = JannahColors.OnOrange, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(JannahColors.Orange)
                            .clickable { KhatmStore.markDayCompleted(ctx); onBack() }.padding(vertical = 16.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("Keep reading", style = JannahType.bodySmall, color = JannahColors.Ink,
                        modifier = Modifier.clip(RoundedCornerShape(50)).clickable { portionDone = false }.padding(12.dp))
                }
            }
        }
    }
}
