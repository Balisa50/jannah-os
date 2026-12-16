package com.jannahos.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.jannahos.Cities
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

private data class Place(val name: String, val detail: String, val country: String, val lat: Double, val lon: Double)

/** Every country A to Z; a tap shows its cities, biggest first. Search finds both, offline. Picking re-times every alert. */
@Composable
fun CityList(onPicked: () -> Unit) {
    val ctx = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    var query by rememberSaveable { mutableStateOf("") }
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    val all by produceState<Cities?>(null) { value = withContext(Dispatchers.IO) { Cities.load(ctx) } }
    val country = remember(all, chosen) { all?.countries?.firstOrNull { it.name == chosen } }
    var countries by remember { mutableStateOf<List<Cities.Country>>(emptyList()) }
    var places by remember { mutableStateOf<List<Place>>(emptyList()) }
    var nothing by remember { mutableStateOf(false) }
    val q = query.trim()
    // Each search or country starts at its top.
    val listState = remember(chosen, q) { LazyListState() }

    LaunchedEffect(all, country, q) {
        val data = all ?: return@LaunchedEffect
        nothing = false
        val found = withContext(Dispatchers.Default) {
            when {
                q.isNotEmpty() -> data.search(q, country).map { Place(it.city.name, listOf(it.city.region, it.country.name.takeIf { _ -> country == null }.orEmpty())
                    .filter { d -> d.isNotBlank() }.joinToString(", "), it.country.name, it.city.lat, it.city.lon) }
                country != null -> country.cities.map { Place(it.name, it.region, country.name, it.lat, it.lon) }
                else -> emptyList()
            }
        }
        countries = if (country != null) emptyList() else if (q.isEmpty()) data.countries else data.countriesMatching(q)
        places = found
        // A village too small for the list on the phone: ask online.
        if (q.length >= 3 && found.isEmpty() && countries.isEmpty()) {
            delay(400)
            places = withContext(Dispatchers.IO) { CitySearchApi.search(q) }
                .map { Place(it.name, listOf(it.admin1, it.country).filter { d -> d.isNotBlank() }.joinToString(", "), it.country, it.lat, it.lon) }
            nothing = places.isEmpty()
        }
    }

    BackHandler(enabled = chosen != null) { chosen = null; query = "" }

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
        Spacer(Modifier.height(10.dp))
        if (country != null) Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button) { chosen = null; query = "" }.padding(horizontal = 4.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("All countries"), tint = JannahColors.Orange, modifier = Modifier.size(20.dp))
            Text(country.name, style = JannahType.title, color = JannahColors.Ink, modifier = Modifier.padding(start = 12.dp))
        }
        if (nothing) Text(tr("No city found"), style = JannahType.bodySmall, color = JannahColors.Muted, modifier = Modifier.padding(start = 4.dp, bottom = 10.dp))
        LazyColumn(Modifier.weight(1f).fillMaxWidth().clip(Kit.Card), state = listState) {
            items(countries) { c ->
                Column(Modifier.background(JannahColors.Card)) { LinkRow(c.name) { keyboard?.hide(); chosen = c.name; query = "" } }
            }
            items(places) { p ->
                Column(Modifier.background(JannahColors.Card)) { LinkRow(p.name, p.detail, chevron = false) { pick(p) } }
            }
        }
    }
}
