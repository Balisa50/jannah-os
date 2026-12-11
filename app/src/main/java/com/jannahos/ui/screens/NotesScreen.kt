package com.jannahos.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jannahos.DiaryStore
import com.jannahos.siraj.notes.NoteBlocks
import com.jannahos.siraj.notes.SummonParser
import com.jannahos.siraj.notes.SummonQuery
import com.jannahos.siraj.notes.SummonResolver
import com.jannahos.siraj.notes.SummonResult
import com.jannahos.ui.quran.QuranTypography
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahType
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val NOTE_TAG = "note"

private sealed interface NotesMode {
    data object List : NotesMode
    data class Read(val entry: DiaryStore.Entry) : NotesMode
    data class Edit(val id: Long?, val initial: String) : NotesMode
}

/**
 * Smart Notes. Write freely and summon sources inline:
 * /q 2:255 · /q kahf · /q patience · /h bukhari 1 · /h intention · /n 13
 */
@Composable
fun NotesScreen(onBack: (() -> Unit)?) {
    val ctx = LocalContext.current
    val store = remember { runCatching { DiaryStore(ctx) }.getOrNull() }
    var mode by remember { mutableStateOf<NotesMode>(NotesMode.List) }
    var refresh by remember { mutableIntStateOf(0) }

    fun save(id: Long?, text: String): DiaryStore.Entry? {
        val s = store ?: return null
        val clean = text.trim()
        if (clean.isEmpty()) {
            if (id != null) s.delete(id)
            return null
        }
        val newId = if (id == null) s.add(clean, NOTE_TAG, null) else { s.updateText(id, clean); id }
        refresh++
        return s.recent(200, tag = NOTE_TAG).firstOrNull { it.id == newId }
    }

    when (val m = mode) {
        NotesMode.List -> {
            if (onBack != null) BackHandler { onBack() }
            NotesList(
                entries = remember(refresh) { runCatching { store?.recent(200, tag = NOTE_TAG).orEmpty() }.getOrDefault(emptyList()) },
                storeAvailable = store != null,
                onBack = onBack,
                onOpen = { mode = NotesMode.Read(it) },
                onNew = { mode = NotesMode.Edit(null, "") }
            )
        }
        is NotesMode.Read -> {
            BackHandler { mode = NotesMode.List }
            NoteReader(
                entry = m.entry,
                onBack = { mode = NotesMode.List },
                onEdit = { mode = NotesMode.Edit(m.entry.id, m.entry.text) },
                onDelete = {
                    store?.delete(m.entry.id)
                    refresh++
                    mode = NotesMode.List
                },
                onShare = {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, m.entry.text)
                    runCatching { ctx.startActivity(Intent.createChooser(send, "Share note")) }
                }
            )
        }
        is NotesMode.Edit -> {
            NoteEditor(
                initial = m.initial,
                onDone = { text ->
                    val saved = save(m.id, text)
                    mode = if (saved != null) NotesMode.Read(saved) else NotesMode.List
                }
            )
        }
    }
}

// ── List ────────────────────────────────────────────────────────────────────

@Composable
private fun NotesList(
    entries: List<DiaryStore.Entry>,
    storeAvailable: Boolean,
    onBack: (() -> Unit)?,
    onOpen: (DiaryStore.Entry) -> Unit,
    onNew: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val shown = remember(entries, query) {
        if (query.isBlank()) entries else entries.filter { it.text.contains(query.trim(), ignoreCase = true) }
    }
    val fmt = remember { SimpleDateFormat("d MMM", Locale.getDefault()) }

    Box(Modifier.fillMaxSize().background(JannahColors.Cream)) {
        Column(Modifier.fillMaxSize()) {
            TopRow(left = if (onBack != null) "←" else null, onLeft = { onBack?.invoke() }, title = "Notes")
            Box(
                Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(JannahColors.SurfaceAlt).padding(horizontal = 16.dp, vertical = 13.dp)
            ) {
                if (query.isEmpty()) Text("Search notes", style = JannahType.body, color = JannahColors.Faint)
                BasicTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    textStyle = JannahType.body.copy(color = JannahColors.Ink),
                    cursorBrush = SolidColor(JannahColors.Orange), modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.height(8.dp))
            if (!storeAvailable) {
                Text("Notes storage could not be opened on this device.", style = JannahType.bodySmall,
                    color = JannahColors.Danger, modifier = Modifier.padding(20.dp))
            }
            if (shown.isEmpty()) {
                Column(Modifier.padding(28.dp)) {
                    Text(if (query.isBlank()) "Your library starts here." else "Nothing matches.",
                        fontFamily = com.jannahos.ui.theme.Barlow, fontSize = 24.sp, color = JannahColors.Ink)
                    Spacer(Modifier.height(10.dp))
                    Text("Write, then summon sources without leaving the page:", style = JannahType.bodySmall, color = JannahColors.Muted)
                    Spacer(Modifier.height(12.dp))
                    listOf(
                        "/q 2:255" to "an ayah or range (2:255-257)",
                        "/q kahf" to "a surah by name",
                        "/q patience" to "search the Quran",
                        "/h bukhari 1" to "an exact hadith",
                        "/h intention" to "search 2,328 graded hadith in English",
                        "/n 13" to "Nawawi's Forty"
                    ).forEach { (cmd, what) ->
                        Row(Modifier.padding(vertical = 5.dp)) {
                            Text(cmd, style = JannahType.bodySmall.copy(fontFamily = FontFamily.Monospace), color = JannahColors.OrangeDeep,
                                modifier = Modifier.width(120.dp))
                            Text(what, style = JannahType.bodySmall, color = JannahColors.Muted)
                        }
                    }
                }
            }
            LazyColumn(Modifier.weight(1f)) {
                items(shown, key = { it.id }) { e ->
                    Column(Modifier.fillMaxWidth().clickable { onOpen(e) }.padding(horizontal = 24.dp, vertical = 16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(NoteBlocks.title(e.text), style = JannahType.body.copy(fontWeight = FontWeight.SemiBold),
                                color = JannahColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text(fmt.format(Date(e.ts)), style = JannahType.caption, color = JannahColors.Faint)
                        }
                        val sources = NoteBlocks.parse(e.text).filter { it !is NoteBlocks.Block.Text }
                        val snippet = e.text.lineSequence().drop(1).firstOrNull { it.isNotBlank() && !it.startsWith("—") }.orEmpty()
                        if (snippet.isNotBlank()) {
                            Text(snippet, style = JannahType.bodySmall, color = JannahColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (sources.isNotEmpty()) {
                            Text("${sources.size} source${if (sources.size == 1) "" else "s"}", style = JannahType.caption, color = JannahColors.Orange)
                        }
                    }
                    HorizontalDivider(color = JannahColors.Divider, modifier = Modifier.padding(horizontal = 24.dp))
                }
            }
        }
        Text(
            "+  New note",
            modifier = Modifier.align(Alignment.BottomEnd).padding(24.dp).clip(RoundedCornerShape(50))
                .background(JannahColors.Ink).clickable(onClick = onNew).padding(horizontal = 22.dp, vertical = 15.dp),
            style = JannahType.button, color = JannahColors.Cream
        )
    }
}

// ── Reader ──────────────────────────────────────────────────────────────────

@Composable
private fun NoteReader(
    entry: DiaryStore.Entry,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit
) {
    var confirmDelete by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(JannahColors.Cream)) {
        TopRow(left = "←", onLeft = onBack, title = "", actions = listOf("Share" to onShare, "Edit" to onEdit))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            NoteBlocks.parse(entry.text).forEach { block -> RenderBlock(block) }
            Spacer(Modifier.height(32.dp))
            Text(
                if (confirmDelete) "Tap again to delete" else "Delete note",
                style = JannahType.caption, color = JannahColors.Danger,
                modifier = Modifier.clickable { if (confirmDelete) onDelete() else confirmDelete = true }.padding(vertical = 8.dp)
            )
            Spacer(Modifier.height(48.dp))
        }
    }
}

@Composable
private fun RenderBlock(block: NoteBlocks.Block) {
    when (block) {
        is NoteBlocks.Block.Text -> if (block.text.isNotBlank()) {
            Text(block.text, style = JannahType.body.copy(fontSize = 17.sp, lineHeight = 27.sp), color = JannahColors.Body,
                modifier = Modifier.padding(vertical = 6.dp))
        }
        is NoteBlocks.Block.Quran -> SourceCard(accent = true) {
            Text(block.arabic, style = QuranTypography.arabic(24.sp), modifier = Modifier.fillMaxWidth())
            block.translation?.let {
                Spacer(Modifier.height(10.dp))
                Text(it, style = JannahType.bodySmall.copy(fontStyle = FontStyle.Italic, lineHeight = 22.sp), color = JannahColors.Body)
            }
            Spacer(Modifier.height(10.dp))
            Text(block.reference, style = JannahType.caption.copy(fontWeight = FontWeight.SemiBold), color = JannahColors.OrangeDeep)
        }
        is NoteBlocks.Block.Source -> SourceCard(accent = false) {
            block.arabic?.let {
                Text(it, style = QuranTypography.arabic(20.sp).copy(fontFamily = FontFamily.Default), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
            }
            Text(block.text, style = JannahType.bodySmall.copy(lineHeight = 22.sp), color = JannahColors.Body)
            Spacer(Modifier.height(10.dp))
            Text(block.reference, style = JannahType.caption.copy(fontWeight = FontWeight.SemiBold), color = JannahColors.OrangeDeep)
        }
    }
}

@Composable
private fun SourceCard(accent: Boolean, content: @Composable () -> Unit) {
    Row(Modifier.padding(vertical = 10.dp).fillMaxWidth().height(IntrinsicSize.Min)) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(if (accent) JannahColors.Orange else JannahColors.Border))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(topEnd = 14.dp, bottomEnd = 14.dp))
                .background(if (accent) JannahColors.OrangeSoft else JannahColors.Card).padding(16.dp)
        ) { content() }
    }
}

// ── Editor ──────────────────────────────────────────────────────────────────

@Composable
private fun NoteEditor(initial: String, onDone: (String) -> Unit) {
    val ctx = LocalContext.current
    var value by remember { mutableStateOf(TextFieldValue(initial, TextRange(initial.length))) }
    BackHandler { onDone(value.text) }

    val active = remember(value.text, value.selection) {
        if (value.selection.collapsed) SummonParser.active(value.text, value.selection.start) else null
    }
    var results by remember { mutableStateOf<List<SummonResult>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    LaunchedEffect(active?.query) {
        val q = active?.query
        results = emptyList()
        if (q == null) return@LaunchedEffect
        // Searches wait for a pause in typing; exact references resolve at once.
        if (q is SummonQuery.QuranSearch || q is SummonQuery.HadithSearch) delay(450)
        loading = true
        results = runCatching { SummonResolver.resolve(ctx, q) }.getOrDefault(emptyList())
        loading = false
    }

    fun insertAtCursor(snippet: String) {
        val t = value.text
        val start = value.selection.min
        val end = value.selection.max
        val next = t.substring(0, start) + snippet + t.substring(end)
        value = TextFieldValue(next, TextRange(start + snippet.length))
    }

    fun summon(result: SummonResult) {
        val a = active ?: return
        val t = value.text
        val before = t.substring(0, a.start)
        val after = t.substring(a.end)
        val lead = if (before.isEmpty() || before.endsWith("\n")) "" else "\n"
        val inserted = lead + result.insertion + "\n"
        value = TextFieldValue(before + inserted + after, TextRange(before.length + inserted.length))
    }

    Column(Modifier.fillMaxSize().background(JannahColors.Cream).imePadding()) {
        TopRow(left = "Done", onLeft = { onDone(value.text) }, title = "")
        BasicTextField(
            value = value,
            onValueChange = { value = it },
            textStyle = TextStyle(fontSize = 17.sp, lineHeight = 27.sp, color = JannahColors.Ink),
            cursorBrush = SolidColor(JannahColors.Orange),
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
            decorationBox = { inner ->
                if (value.text.isEmpty()) {
                    Text("Start writing. Type /q 2:255 or /h bukhari 1 to bring in a source.",
                        style = JannahType.body, color = JannahColors.Faint)
                }
                inner()
            }
        )

        if (active != null) {
            SummonPanel(
                hasQuery = active.query != null,
                loading = loading,
                results = results,
                onPick = { summon(it) }
            )
        }

        // Shortcut bar
        Row(
            Modifier.fillMaxWidth().background(JannahColors.Surface).horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "Quran" to "/q ", "Hadith" to "/h ", "Nawawi" to "/n ",
                "ﷺ" to " ﷺ ", "عز وجل" to " عز وجل ",
                "SWT" to " (SWT) ", "RA" to " (RA) "
            ).forEach { (label, snippet) ->
                Text(
                    label,
                    modifier = Modifier.clip(RoundedCornerShape(50)).border(1.dp, JannahColors.Border, RoundedCornerShape(50))
                        .clickable { insertAtCursor(if (snippet.startsWith("/") && value.selection.start > 0 &&
                            value.text.getOrNull(value.selection.start - 1)?.let { it != '\n' && it != ' ' } == true) " $snippet" else snippet) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    style = JannahType.caption, color = JannahColors.Ink
                )
            }
        }
    }
}

@Composable
private fun SummonPanel(hasQuery: Boolean, loading: Boolean, results: List<SummonResult>, onPick: (SummonResult) -> Unit) {
    Column(
        Modifier.fillMaxWidth().heightIn(max = 300.dp).background(JannahColors.Card)
            .border(1.dp, JannahColors.Border).verticalScroll(rememberScrollState())
    ) {
        when {
            !hasQuery -> Text("Keep typing: 2:255 · kahf · patience · bukhari 1 · intention",
                style = JannahType.caption, color = JannahColors.Muted, modifier = Modifier.padding(16.dp))
            loading && results.isEmpty() -> Text("Searching…", style = JannahType.caption, color = JannahColors.Muted,
                modifier = Modifier.padding(16.dp))
            results.isEmpty() -> Text("Nothing found.", style = JannahType.caption, color = JannahColors.Muted,
                modifier = Modifier.padding(16.dp))
            else -> results.forEach { r ->
                Column(Modifier.fillMaxWidth().clickable { onPick(r) }.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(r.reference, style = JannahType.caption.copy(fontWeight = FontWeight.SemiBold),
                            color = JannahColors.OrangeDeep, modifier = Modifier.weight(1f))
                        Text("Insert", style = JannahType.caption, color = JannahColors.Orange)
                    }
                    r.arabicPreview?.let {
                        Text(it, style = QuranTypography.arabic(18.sp), maxLines = 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                    }
                    Text(r.preview, style = JannahType.caption, color = JannahColors.Body, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                HorizontalDivider(color = JannahColors.Divider)
            }
        }
    }
}

// ── Shared top row ──────────────────────────────────────────────────────────

@Composable
private fun TopRow(left: String?, onLeft: () -> Unit, title: String, actions: List<Pair<String, () -> Unit>> = emptyList()) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (left != null) {
            Text(left, style = JannahType.button, color = JannahColors.Ink,
                modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onLeft).padding(horizontal = 12.dp, vertical = 8.dp))
        } else {
            Spacer(Modifier.width(12.dp))
        }
        Text(title, fontFamily = com.jannahos.ui.theme.Barlow, fontSize = 26.sp, color = JannahColors.Ink, modifier = Modifier.weight(1f).padding(start = 4.dp))
        actions.forEach { (label, action) ->
            Text(label, style = JannahType.button, color = JannahColors.OrangeDeep,
                modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = action).padding(horizontal = 12.dp, vertical = 8.dp))
        }
    }
}
