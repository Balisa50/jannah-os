package com.jannahos.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jannahos.KhatmStore
import com.jannahos.MushafImageStore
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
 * The page-image mushaf (604 Madani pages), read like a real mushaf:
 * swipes right-to-left, always the whole Quran, opens on the page asked for,
 * shows the surah and juz of every page, and jumps to any surah from the header.
 * When [portionEnd] is set (Quran plan), today's portion ends on that page.
 */
@Composable
fun MushafPageScreen(startPage: Int, portionEnd: Int? = null, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var packReady by remember { mutableStateOf(com.jannahos.MushafPack.isReady(ctx)) }
    if (!packReady) {
        MushafDownload(onReady = { packReady = true }, onBack = onBack)
        return
    }
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState(initialPage = (startPage.coerceIn(1, MushafIndex.PAGES) - 1)) { MushafIndex.PAGES }
    val page = pager.currentPage + 1
    var picker by remember { mutableStateOf(false) }
    var portionDone by remember { mutableStateOf(false) }

    BackHandler { if (picker) picker = false else onBack() }

    LaunchedEffect(page) {
        ctx.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).edit().putInt("last_page", page).apply()
        if (portionEnd != null && page == portionEnd) portionDone = true
    }

    Box(Modifier.fillMaxSize().background(Color(0xFFFFFCF5))) {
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
                val bitmap = remember(p) { MushafImageStore.loadBitmap(ctx, p) }
                if (bitmap != null) {
                    Image(bitmap.asImageBitmap(), contentDescription = "Page $p, ${MushafIndex.label(p)}",
                        modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Page $p could not be loaded.", style = JannahType.body, color = JannahColors.Muted)
                    }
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

/** Shown until the on-demand Mushaf pages are on the phone (about 80 MB, once). */
@Composable
private fun MushafDownload(onReady: () -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var state by remember { mutableStateOf<com.jannahos.MushafPack.State>(com.jannahos.MushafPack.State.NotDownloaded) }
    var attempt by remember { mutableStateOf(0) }
    val confirmLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult()
    ) { }
    BackHandler { onBack() }

    androidx.compose.runtime.DisposableEffect(attempt) {
        val stop = if (attempt > 0) com.jannahos.MushafPack.download(ctx) { s ->
            state = s
            if (s == com.jannahos.MushafPack.State.Ready) onReady()
        } else ({})
        onDispose { stop() }
    }
    LaunchedEffect(state) {
        if (state == com.jannahos.MushafPack.State.NeedsConfirmation) com.jannahos.MushafPack.confirm(ctx, confirmLauncher)
    }

    Column(
        Modifier.fillMaxSize().background(JannahColors.Cream).windowInsetsPadding(WindowInsets.statusBars).padding(24.dp)
    ) {
        Text("←", style = JannahType.title, color = JannahColors.Ink,
            modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onBack).padding(vertical = 8.dp))
        Spacer(Modifier.height(24.dp))
        Text("The Mushaf", style = JannahType.title.copy(fontSize = 32.sp), color = JannahColors.Ink)
        Spacer(Modifier.height(8.dp))
        Text(
            "The 604 Madani pages download once (about 80 MB), then work offline. " +
                "The Quran reader is already on your phone and needs nothing.",
            style = JannahType.body, color = JannahColors.Body
        )
        Spacer(Modifier.height(28.dp))
        val s = state
        when (s) {
            is com.jannahos.MushafPack.State.Downloading -> {
                val pct = if (s.total > 0) (s.downloaded * 100 / s.total).toInt() else 0
                Text("Downloading · $pct%", style = JannahType.body.copy(fontWeight = FontWeight.SemiBold), color = JannahColors.OrangeDeep)
                Spacer(Modifier.height(10.dp))
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { pct / 100f },
                    modifier = Modifier.fillMaxWidth(),
                    color = JannahColors.Orange,
                    trackColor = JannahColors.Border
                )
            }
            com.jannahos.MushafPack.State.WaitingForWifi ->
                Text("Waiting for Wi-Fi. Play will continue the download when you connect.", style = JannahType.body, color = JannahColors.Muted)
            is com.jannahos.MushafPack.State.Failed -> {
                Text(s.reason, style = JannahType.body, color = JannahColors.Danger)
                Spacer(Modifier.height(16.dp))
                DownloadButton("Try again") { state = com.jannahos.MushafPack.State.NotDownloaded; attempt++ }
            }
            else -> DownloadButton(if (attempt > 0) "Starting…" else "Download the Mushaf") { if (attempt == 0) attempt = 1 }
        }
    }
}

@Composable
private fun DownloadButton(label: String, onClick: () -> Unit) {
    Text(
        label, style = JannahType.button, color = JannahColors.OnOrange, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(JannahColors.Orange)
            .clickable(onClick = onClick).padding(vertical = 16.dp)
    )
}

