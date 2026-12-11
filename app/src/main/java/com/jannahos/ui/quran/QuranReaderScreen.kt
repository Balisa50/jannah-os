package com.jannahos.ui.quran

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jannahos.DiaryStore
import com.jannahos.QuranReaderPrefs
import com.jannahos.QuranStore
import com.jannahos.QuranTextStore
import com.jannahos.siraj.notes.NoteFormat
import com.jannahos.siraj.notes.QuranText
import com.jannahos.siraj.notes.SurahCatalog
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val PARAGRAPH = 8
private val Paper = com.jannahos.ui.theme.JannahColors.Cream

/**
 * Text Quran reader on the bundled Tanzil Uthmani text, set in Amiri Quran.
 * Two layouts: flowing Arabic with ayah markers, or ayah-by-ayah with translation.
 * Tap an ayah to copy it, share it or send it to a new note. The scanned Mushaf
 * pages remain one tap away for page-faithful reading.
 */
@Composable
fun QuranReaderScreen(surahNumber: Int, startAyah: Int, onBack: () -> Unit, onOpenMushaf: (Int) -> Unit) {
    val ctx = LocalContext.current
    val surah = SurahCatalog.byNumber(surahNumber) ?: SurahCatalog.all.first()
    var ayahs by remember(surah.number) { mutableStateOf<List<QuranTextStore.Ayah>>(emptyList()) }
    var withTranslation by remember { mutableStateOf(QuranReaderPrefs.showTranslation(ctx)) }
    var fontSize by remember { mutableIntStateOf(QuranReaderPrefs.fontSize(ctx).coerceIn(20, 44)) }
    var selected by remember { mutableStateOf<QuranTextStore.Ayah?>(null) }
    var toast by remember { mutableStateOf<String?>(null) }
    var pickingReciter by remember { mutableStateOf(false) }
    val playback by com.jannahos.audio.PlaybackBus.state.collectAsState()
    val playingHere = playback.active && playback.surah == surah.number
    BackHandler { if (selected != null) selected = null else if (pickingReciter) pickingReciter = false else onBack() }

    LaunchedEffect(surah.number) {
        ayahs = withContext(Dispatchers.IO) {
            QuranTextStore.load(ctx).filter { it.surah == surah.number }
        }
    }
    LaunchedEffect(toast) { if (toast != null) { kotlinx.coroutines.delay(1800); toast = null } }

    val listState = rememberLazyListState()
    // Jump to the requested ayah once loaded.
    LaunchedEffect(ayahs, withTranslation) {
        if (ayahs.isEmpty() || startAyah <= 1) return@LaunchedEffect
        val index = if (withTranslation) startAyah - 1 else (startAyah - 1) / PARAGRAPH
        listState.scrollToItem((index + 1).coerceAtLeast(0))
    }
    // Follow the recitation: keep the ayah being recited on screen.
    LaunchedEffect(playback.ayah, playingHere, withTranslation) {
        if (!playingHere || playback.ayah <= 0 || ayahs.isEmpty()) return@LaunchedEffect
        val index = if (withTranslation) playback.ayah else (playback.ayah - 1) / PARAGRAPH + 1
        val visible = listState.layoutInfo.visibleItemsInfo.map { it.index }
        if (index !in visible.dropLast(1)) listState.animateScrollToItem(index)
    }
    // Remember where the reader is.
    LaunchedEffect(listState, withTranslation, ayahs) {
        snapshotFlow { listState.firstVisibleItemIndex }.collect { item ->
            if (ayahs.isEmpty()) return@collect
            val ayah = if (withTranslation) item.coerceAtLeast(1) else ((item - 1).coerceAtLeast(0) * PARAGRAPH + 1)
            QuranReaderPrefs.setLastSurah(ctx, surah.number)
            QuranReaderPrefs.setLastAyah(ctx, ayah.coerceIn(1, surah.ayahCount))
        }
    }

    Box(Modifier.fillMaxSize().background(Paper)) {
        Column(Modifier.fillMaxSize()) {
            ReaderBar(
                title = surah.name,
                withTranslation = withTranslation,
                onBack = onBack,
                onToggle = {
                    withTranslation = !withTranslation
                    QuranReaderPrefs.setShowTranslation(ctx, withTranslation)
                },
                onSmaller = { fontSize = (fontSize - 2).coerceAtLeast(20); QuranReaderPrefs.setFontSize(ctx, fontSize) },
                onLarger = { fontSize = (fontSize + 2).coerceAtMost(44); QuranReaderPrefs.setFontSize(ctx, fontSize) },
                onMushaf = { onOpenMushaf(QuranStore.firstPageOfSurah(surah.number)) }
            )
            LazyColumn(state = listState, modifier = Modifier.weight(1f)) {
                item { SurahHeader(surah.number) { com.jannahos.audio.QuranPlaybackService.play(ctx, surah.number, 1) } }
                if (withTranslation) {
                    itemsIndexed(ayahs, key = { _, a -> "t${a.ayah}" }) { _, a ->
                        AyahRow(a, fontSize, reciting = a.ayah == (if (playingHere) playback.ayah else 0)) { selected = a }
                        HorizontalDivider(color = JannahColors.Divider, modifier = Modifier.padding(horizontal = 24.dp))
                    }
                } else {
                    val paragraphs = ayahs.chunked(PARAGRAPH)
                    itemsIndexed(paragraphs, key = { i, _ -> "p$i" }) { _, group ->
                        FlowingParagraph(group, fontSize, recitingAyah = if (playingHere) playback.ayah else 0)
                    }
                }
                item { Spacer(Modifier.height(80.dp)) }
            }
        }

        selected?.let { a ->
            AyahActions(
                surahName = surah.name,
                ayah = a,
                onDismiss = { selected = null },
                onPlay = {
                    com.jannahos.audio.QuranPlaybackService.play(ctx, surah.number, a.ayah)
                    selected = null
                },
                onCopy = {
                    copy(ctx, block(surah.number, a))
                    toast = "Copied"
                    selected = null
                },
                onShare = {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, block(surah.number, a))
                    runCatching { ctx.startActivity(Intent.createChooser(send, "Share ayah")) }
                    selected = null
                },
                onNote = {
                    val ok = runCatching { DiaryStore(ctx).add(block(surah.number, a) + "\n", "note", null) }.isSuccess
                    toast = if (ok) "Added to a new note" else "Could not save the note"
                    selected = null
                }
            )
        }

        if (playback.active || playback.error != null) {
            PlayerBar(
                state = playback,
                modifier = Modifier.align(Alignment.BottomCenter),
                onReciter = { pickingReciter = true }
            )
        }
        if (pickingReciter) {
            ReciterPicker(onDismiss = { pickingReciter = false }) { r ->
                com.jannahos.audio.Recitation.setCurrent(ctx, r)
                pickingReciter = false
                // Restart from the ayah being recited, in the new voice.
                if (playback.active) com.jannahos.audio.QuranPlaybackService.play(ctx, playback.surah, playback.ayah.coerceAtLeast(1))
            }
        }

        toast?.let {
            Text(it, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp, start = 32.dp, end = 32.dp).clip(RoundedCornerShape(50))
                .background(JannahColors.Ink).padding(horizontal = 18.dp, vertical = 10.dp),
                style = JannahType.caption, color = JannahColors.Cream)
        }
    }
}

private fun block(surahNumber: Int, a: QuranTextStore.Ayah): String {
    val surah = SurahCatalog.byNumber(surahNumber)!!
    return NoteFormat.quran(surah, listOf(NoteFormat.Ayah(a.ayah, QuranText.clean(a.arabic, a.surah, a.ayah), a.english)))
}

private fun copy(ctx: Context, text: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Quran", text))
}

@Composable
private fun ReaderBar(
    title: String,
    withTranslation: Boolean,
    onBack: () -> Unit,
    onToggle: () -> Unit,
    onSmaller: () -> Unit,
    onLarger: () -> Unit,
    onMushaf: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().background(Paper).padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BarButton("←", onBack)
        Text(title, fontFamily = com.jannahos.ui.theme.Barlow, fontSize = 19.sp, color = JannahColors.Ink, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 4.dp))
        BarButton("A−", onSmaller)
        BarButton("A+", onLarger)
        BarButton(if (withTranslation) "Arabic" else "Translation", onToggle)
        BarButton("Mushaf", onMushaf)
    }
}

@Composable
private fun BarButton(label: String, onClick: () -> Unit) {
    Text(label, style = JannahType.caption.copy(fontWeight = FontWeight.SemiBold), color = JannahColors.OrangeDeep,
        modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 8.dp))
}

@Composable
private fun SurahHeader(number: Int, onListen: () -> Unit) {
    val surah = SurahCatalog.byNumber(number)!!
    Column(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.padding(horizontal = 24.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .border(1.dp, JannahColors.Orange.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                .padding(vertical = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("سورة ${surah.arabicName}", style = QuranTypography.arabic(30.sp).copy(textAlign = TextAlign.Center))
                Text("${surah.number} · ${surah.name} · ${surah.ayahCount} ayahs", style = JannahType.caption, color = JannahColors.Muted)
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(JannahColors.Orange).clickable(onClick = onListen)
                        .padding(horizontal = 18.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    androidx.compose.foundation.Canvas(Modifier.size(10.dp)) {
                        drawPath(androidx.compose.ui.graphics.Path().apply {
                            moveTo(0f, 0f); lineTo(size.width, size.height / 2); lineTo(0f, size.height); close()
                        }, JannahColors.OnOrange)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("Listen to this surah", style = JannahType.caption.copy(fontWeight = FontWeight.SemiBold), color = JannahColors.OnOrange)
                }
            }
        }
        // Bismillah opens every surah except al-Fatihah (where it is ayah 1) and at-Tawbah.
        if (number != 1 && number != 9) {
            Spacer(Modifier.height(18.dp))
            Text(QuranText.BISMILLAH,
                style = QuranTypography.arabic(26.sp).copy(textAlign = TextAlign.Center), modifier = Modifier.fillMaxWidth())
        }
    }
}

/** Arabic ayah end sign with the number inside; Amiri Quran draws the ornament. */
private fun marker(n: Int) = "۝" + NoteFormat.arabicNumber(n)

private fun cleanArabic(s: String, surah: Int, ayah: Int): String = QuranText.clean(s, surah, ayah)

@Composable
private fun FlowingParagraph(group: List<QuranTextStore.Ayah>, fontSize: Int, recitingAyah: Int) {
    val text = buildAnnotatedString {
        group.forEach { a ->
            if (a.ayah == recitingAyah) {
                withStyle(SpanStyle(background = JannahColors.Orange.copy(alpha = 0.22f))) { append(cleanArabic(a.arabic, a.surah, a.ayah)) }
            } else append(cleanArabic(a.arabic, a.surah, a.ayah))
            append(" ")
            withStyle(SpanStyle(color = JannahColors.Orange)) { append(marker(a.ayah)) }
            append(" ")
        }
    }
    Text(text, style = QuranTypography.arabic(fontSize.sp), modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 4.dp))
}

@Composable
private fun AyahRow(a: QuranTextStore.Ayah, fontSize: Int, reciting: Boolean, onTap: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(if (reciting) JannahColors.Orange.copy(alpha = 0.12f) else androidx.compose.ui.graphics.Color.Transparent)
        .clickable(onClick = onTap).padding(horizontal = 24.dp, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(30.dp).clip(CircleShape).background(JannahColors.OrangeSoft), contentAlignment = Alignment.Center) {
                Text("${a.ayah}", style = JannahType.micro.copy(fontWeight = FontWeight.Bold), color = JannahColors.OrangeDeep)
            }
            Spacer(Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Text(cleanArabic(a.arabic, a.surah, a.ayah) + " " + marker(a.ayah), style = QuranTypography.arabic(fontSize.sp), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        Text(a.english, style = JannahType.body.copy(lineHeight = 25.sp), color = JannahColors.Body)
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun AyahActions(
    surahName: String,
    ayah: QuranTextStore.Ayah,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onNote: () -> Unit
) {
    Box(Modifier.fillMaxSize().background(JannahColors.Ink.copy(alpha = 0.35f)).clickable(onClick = onDismiss), contentAlignment = Alignment.BottomCenter) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(JannahColors.Surface)
                .clickable(enabled = false) {}.padding(24.dp)
        ) {
            Text("$surahName ${ayah.surah}:${ayah.ayah}", style = JannahType.eyebrow, color = JannahColors.OrangeDeep)
            Spacer(Modifier.height(14.dp))
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf("\u25B6 Play from here" to onPlay, "Add to note" to onNote, "Copy" to onCopy, "Share" to onShare).forEach { (label, action) ->
                    Text(label, style = JannahType.button, color = JannahColors.Ink,
                        modifier = Modifier.clip(RoundedCornerShape(50)).border(1.dp, JannahColors.Border, RoundedCornerShape(50))
                            .clickable(onClick = action).padding(horizontal = 16.dp, vertical = 12.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
internal fun PlayerBar(state: com.jannahos.audio.PlaybackBus.State, modifier: Modifier, onReciter: () -> Unit) {
    val ctx = LocalContext.current
    val svc = com.jannahos.audio.QuranPlaybackService
    val name = SurahCatalog.byNumber(state.surah)?.name.orEmpty()
    Column(
        modifier.fillMaxWidth().padding(12.dp).clip(RoundedCornerShape(22.dp)).background(JannahColors.Surface)
            .border(1.dp, JannahColors.Border, RoundedCornerShape(22.dp)).padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        state.error != null -> state.error
                        state.ayah == 0 && state.playing -> "$name \u00B7 Bismillah"
                        state.ayah == 0 -> "$name \u00B7 Loading\u2026"
                        else -> "$name \u00B7 Ayah ${state.ayah}"
                    },
                    style = JannahType.body.copy(fontWeight = FontWeight.SemiBold), color = JannahColors.Ink, maxLines = 1
                )
                Text(com.jannahos.audio.Recitation.current(ctx).name + "  \u2304", style = JannahType.caption, color = JannahColors.OrangeDeep,
                    modifier = Modifier.clickable(onClick = onReciter))
            }
            TransportButton(Transport.PREVIOUS) { svc.previous(ctx) }
            TransportButton(if (state.playing) Transport.PAUSE else Transport.PLAY) { svc.toggle(ctx) }
            TransportButton(Transport.NEXT) { svc.next(ctx) }
            Text("\u21BB 1", style = JannahType.caption.copy(fontWeight = FontWeight.SemiBold),
                color = if (state.repeatAyah) JannahColors.OnOrange else JannahColors.OrangeDeep,
                modifier = Modifier.clip(RoundedCornerShape(50))
                    .background(if (state.repeatAyah) JannahColors.Orange else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable { svc.repeat(ctx) }.padding(horizontal = 10.dp, vertical = 8.dp))
            BarButton("\u2715") { svc.stop(ctx) }
        }
    }
}

@Composable
internal fun ReciterPicker(onDismiss: () -> Unit, onPick: (com.jannahos.audio.Recitation.Reciter) -> Unit) {
    val ctx = LocalContext.current
    val current = com.jannahos.audio.Recitation.current(ctx)
    Box(Modifier.fillMaxSize().background(JannahColors.Ink.copy(alpha = 0.35f)).clickable(onClick = onDismiss), contentAlignment = Alignment.BottomCenter) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(JannahColors.Surface)
                .clickable(enabled = false) {}.padding(vertical = 18.dp)
        ) {
            Text("RECITER", style = JannahType.eyebrow, color = JannahColors.OrangeDeep, modifier = Modifier.padding(horizontal = 24.dp))
            Text("Streamed verse by verse from the Islamic Network audio CDN; ayahs you have heard play offline.",
                style = JannahType.caption, color = JannahColors.Muted, modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp))
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                com.jannahos.audio.Recitation.reciters.forEach { r ->
                    Text(r.name, style = JannahType.body.copy(fontWeight = if (r.id == current.id) FontWeight.SemiBold else FontWeight.Normal),
                        color = if (r.id == current.id) JannahColors.Orange else JannahColors.Ink,
                        modifier = Modifier.fillMaxWidth().clickable { onPick(r) }.padding(horizontal = 24.dp, vertical = 13.dp))
                }
            }
        }
    }
}

private enum class Transport { PLAY, PAUSE, PREVIOUS, NEXT }

/** Drawn, not typed: media glyphs like pause render as colour emoji on many phones. */
@Composable
private fun TransportButton(kind: Transport, onClick: () -> Unit) {
    val color = JannahColors.OrangeDeep
    androidx.compose.foundation.Canvas(
        Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onClick).padding(10.dp).size(16.dp)
    ) {
        val w = size.width
        val h = size.height
        fun triangle(left: Float, right: Float, pointRight: Boolean) {
            val path = androidx.compose.ui.graphics.Path().apply {
                if (pointRight) { moveTo(left, 0f); lineTo(right, h / 2); lineTo(left, h) }
                else { moveTo(right, 0f); lineTo(left, h / 2); lineTo(right, h) }
                close()
            }
            drawPath(path, color)
        }
        fun bar(x: Float, width: Float) = drawRect(
            color,
            topLeft = androidx.compose.ui.geometry.Offset(x, 0f),
            size = androidx.compose.ui.geometry.Size(width, h)
        )
        val edge = w * 0.16f
        when (kind) {
            Transport.PLAY -> triangle(w * 0.15f, w * 0.95f, pointRight = true)
            Transport.PAUSE -> { bar(w * 0.18f, w * 0.22f); bar(w * 0.60f, w * 0.22f) }
            Transport.PREVIOUS -> { bar(0f, edge); triangle(edge, w, pointRight = false) }
            Transport.NEXT -> { triangle(0f, w - edge, pointRight = true); bar(w - edge, edge) }
        }
    }
}
