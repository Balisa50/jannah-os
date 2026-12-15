package com.jannahos.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import com.jannahos.CitySearchApi
import com.jannahos.CityStore
import com.jannahos.PrayerReminderScheduler
import com.jannahos.Settings
import com.jannahos.tr
import com.jannahos.ui.kit.Kit
import com.jannahos.ui.kit.LinkRow
import com.jannahos.ui.kit.PageBar
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun CityPage(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(JannahColors.Cream)) {
        PageBar(tr("City"), onBack)
        CityList(onPicked = onBack)
    }
}

private data class Place(val name: String, val country: String, val region: String, val lat: Double, val lon: Double)

/** Search any city, or pick a common one. Picking saves it and re-times every alert. */
@Composable
fun CityList(onPicked: () -> Unit) {
    val ctx = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Place>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val common = remember { CityStore.suggestions.map { Place(it.name, it.country, "", it.lat, it.lon) } }

    LaunchedEffect(query) {
        message = null
        if (query.trim().length < 2) { results = emptyList(); loading = false; return@LaunchedEffect }
        delay(350)
        loading = true
        try {
            // The old results stay up while searching, so the list doesn't blink.
            results = withContext(Dispatchers.IO) { CitySearchApi.search(query.trim()) }
                .map { Place(it.name, it.country, it.admin1.orEmpty(), it.lat, it.lon) }
            if (results.isEmpty()) message = tr("No city found")
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            results = emptyList()
            message = tr("No connection. Pick a city below.")
        }
        loading = false
    }

    fun pick(p: Place) {
        keyboard?.hide()
        Settings.set(ctx, p.lat, p.lon, Settings.method(ctx))
        CityStore.set(ctx, p.name, p.country)
        PrayerReminderScheduler.reschedule(ctx)
        onPicked()
    }

    Column(Modifier.fillMaxSize().padding(horizontal = Kit.Gutter)) {
        OutlinedTextField(
            value = query, onValueChange = { query = it }, singleLine = true,
            placeholder = { Text(tr("Search"), style = JannahType.body, color = JannahColors.Faint) },
            textStyle = JannahType.body, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = JannahColors.Ink, unfocusedTextColor = JannahColors.Ink, cursorColor = JannahColors.Orange,
                focusedBorderColor = JannahColors.Orange, unfocusedBorderColor = JannahColors.Border)
        )
        // Always the same height, so results don't jump when the bar appears.
        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp).height(2.dp)) {
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp), color = JannahColors.Orange, trackColor = JannahColors.Border)
        }
        message?.let { Text(it, style = JannahType.bodySmall, color = JannahColors.Muted, modifier = Modifier.padding(start = 4.dp, bottom = 10.dp)) }
        val list = if (query.trim().length < 2 || message != null) common else results
        LazyColumn(Modifier.weight(1f).fillMaxWidth().clip(Kit.Card)) {
            items(list) { p ->
                Column(Modifier.background(JannahColors.Card)) {
                    LinkRow(p.name, listOf(p.region, p.country).filter { it.isNotBlank() }.joinToString(", "), chevron = false) { pick(p) }
                }
            }
        }
    }
}
