package com.jannahos.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jannahos.DndHelper
import com.jannahos.LockState
import com.jannahos.MushafImageStore
import com.jannahos.QuranCache
import com.jannahos.QuranReadingLock
import com.jannahos.QuranStore
import com.jannahos.ui.pressClickable
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahSpacing
import com.jannahos.ui.theme.JannahType
import kotlinx.coroutines.delay
import java.util.Calendar

@Composable
fun QuranLockScreen(onRelease: () -> Unit) {
    BackHandler { /* Force them to read */ }
    val ctx = LocalContext.current
    
    LaunchedEffect(Unit) {
        LockState.isLockActive = true
        DndHelper.enableDnd(ctx)
    }
    DisposableEffect(Unit) {
        onDispose { DndHelper.disableDnd(ctx) }
    }

    val savedRemaining = QuranReadingLock.getSavedRemainingMs(ctx)
    val savedSurah = QuranReadingLock.getLastSelectedSurah(ctx)
    
    var selectedSurah by remember { mutableStateOf<Int?>(if (savedRemaining < QuranReadingLock.DEFAULT_MS) savedSurah else null) }

    if (selectedSurah == null) {
        SurahPickerScreen(onPicked = { 
            selectedSurah = it
            QuranReadingLock.setLastSelectedSurah(ctx, it)
        })
    } else {
        ReadingLockSession(
            surah = selectedSurah!!, 
            onRelease = { 
                LockState.release(ctx)
                QuranReadingLock.markDoneToday(ctx)
                onRelease() 
            }
        )
    }
}

@Composable
private fun SurahPickerScreen(onPicked: (Int) -> Unit) {
    Column(Modifier.fillMaxSize().background(JannahColors.Cream)) {
        // THIN BANNER
        Box(Modifier.fillMaxWidth().background(JannahColors.Orange).windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = JannahSpacing.gutter, vertical = 16.dp)) {
            Text("Choose a Surah to read", color = JannahColors.OnOrange, style = JannahType.title, fontWeight = FontWeight.Bold)
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(QuranCache.SURAHS.size) { index ->
                val surah = QuranCache.SURAHS[index]
                Row(
                    Modifier.fillMaxWidth().pressClickable { onPicked(surah.first) }.padding(horizontal = JannahSpacing.gutter, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${surah.first}", color = JannahColors.OrangeDeep, fontSize = 14.sp, modifier = Modifier.width(32.dp))
                    Text(surah.second, fontFamily = com.jannahos.ui.theme.Barlow, fontSize = 18.sp, color = JannahColors.Ink)
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(JannahColors.Border))
            }
        }
    }
}

@Composable
private fun ReadingLockSession(surah: Int, onRelease: () -> Unit) {
    val ctx = LocalContext.current
    
    if (!LockState.isEnforcing()) {
        LockState.arm(ctx, QuranReadingLock.getSavedRemainingMs(ctx))
    }

    val pagerState = rememberPagerState(
        initialPage = (QuranStore.firstPageOfSurah(surah) - 1).coerceIn(0, 603),
        pageCount = { 604 }
    )

    var remaining by remember { mutableLongStateOf(LockState.remainingMs()) }
    var tapCount by remember { mutableIntStateOf(0) }
    
    LaunchedEffect(Unit) {
        while (remaining > 0L) {
            delay(250)
            remaining = LockState.remainingMs()
        }
    }

    val mm = (remaining / 60_000L).toInt()
    val ss = ((remaining / 1000L) % 60).toInt()
    val timeText = String.format(java.util.Locale.US, "%02d:%02d", mm, ss)

    val now = Calendar.getInstance()
    val midnight = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
    }
    val timeUntilMidnight = midnight.timeInMillis - now.timeInMillis
    val canSnooze = timeUntilMidnight > 15 * 60 * 1000L

    BackHandler(enabled = remaining > 0L) { }

    Box(Modifier.fillMaxSize().background(Color(0xFFFFFCF3))) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize(), pageSpacing = 0.dp) { pageIndex ->
            val pageNum = pageIndex + 1
            val bitmap = remember(pageNum) { MushafImageStore.loadBitmap(ctx, pageNum) }
            if (bitmap != null) {
                androidx.compose.foundation.Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Page $pageNum",
                    modifier = Modifier.fillMaxWidth(),
                    contentScale = ContentScale.FillWidth
                )
            }
        }

        Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().background(JannahColors.Orange).padding(horizontal = JannahSpacing.gutter, vertical = 12.dp).windowInsetsPadding(WindowInsets.statusBars)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (remaining <= 0L) "UNLOCKED" else "READING LOCK", style = JannahType.eyebrow, color = JannahColors.OnOrange.copy(alpha = 0.75f), modifier = Modifier.weight(1f))
                
                if (remaining > 0L && canSnooze) {
                    Box(
                        Modifier.clip(RoundedCornerShape(50)).background(JannahColors.OnOrange.copy(alpha = 0.15f)).pressClickable {
                            com.jannahos.QuranLockScheduler.scheduleSnooze(ctx, 15)
                            com.jannahos.QuranReadingLock.setActiveToday(ctx, false)
                            LockState.release(ctx)
                            onRelease()
                        }.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("Snooze 15m", style = JannahType.micro, color = JannahColors.OnOrange, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(8.dp))
                }
                
                Text(timeText, fontFamily = com.jannahos.ui.theme.Barlow, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = JannahColors.OnOrange, modifier = Modifier.pressClickable {
                    tapCount++
                    if (tapCount >= 5) {
                        LockState.release(ctx)
                        onRelease()
                    }
                })
            }
        }

        if (remaining <= 0L) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).windowInsetsPadding(WindowInsets.navigationBars).padding(JannahSpacing.gutter),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(JannahSpacing.pillRadius)).background(JannahColors.Orange).pressClickable { 
                        LockState.release(ctx)
                        onRelease() 
                    },
                    contentAlignment = Alignment.Center
                ) {
                    Text("Exit to Jannah", style = JannahType.button, color = JannahColors.OnOrange, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            }
        }
    }
}
