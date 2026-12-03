package com.apticks.app.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import com.apticks.app.domain.College
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

// Your college (DesignSystem/Components/CollegePicker.swift). Until you type
// it lists the colleges people play for; two letters or more search about
// 34,000 colleges in 224 countries, and a missing one can be added.
@Composable
fun CollegePicker(
    colleges: List<College>,
    selected: Int?,
    onSelect: (Int?) -> Unit,
    search: suspend (String) -> List<College>,
    add: suspend (String, String?, String) -> College,
    picked: (College) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<Pair<String, List<College>>?>(null) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val trimmed = query.trim()
    val searching = trimmed.length >= 2
    val shown = if (searching) results?.second.orEmpty() else colleges

    LaunchedEffect(trimmed) {
        if (trimmed.length < 2) return@LaunchedEffect
        // Waits for a pause in typing; a new keystroke cancels this one.
        delay(250)
        try {
            results = trimmed to search(trimmed)
            searchError = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            searchError = e.message
        }
    }

    fun choose(c: College, after: Long = 0) {
        onSelect(c.id)
        picked(c)
        scope.launch { if (after > 0) delay(after); onDismiss() }
    }

    IosSheet(onDismiss) {
        SheetBar("Your college", leading = "Close" to onDismiss)
        SearchBar(query, { query = it }, "Search colleges in any country")
        Spacer(Modifier.height(16.dp))
        LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            item {
                Column(Modifier.fillMaxWidth().background(IOS.groupedRow, rounded(10))) {
                    val rows = mutableListOf<@Composable () -> Unit>()
                    if (!searching) rows += { Text("No college", style = ui(17f, color = Theme.muted)) }
                    shown.forEach { c -> rows += { CollegeRow(c, c.id == selected) } }
                    val taps = mutableListOf<() -> Unit>()
                    if (!searching) taps += { onSelect(null); onDismiss() }
                    shown.forEach { c -> taps += { choose(c) } }
                    if (searching) {
                        if (results == null && searchError == null) {
                            rows += { Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(Modifier.size(18.dp), color = IOS.secondary, strokeWidth = 2.dp)
                                Text("Searching…", style = ui(17f, color = Theme.muted))
                            } }; taps += {}
                        }
                        searchError?.let { e -> rows += { Text(e, style = ui(17f, color = Theme.orange)) }; taps += {} }
                        if (results?.second?.isEmpty() == true) { rows += { Text("No college matches “$trimmed” yet.", style = ui(17f, color = Theme.muted)) }; taps += {} }
                        rows += { Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Add, null, tint = Theme.lime, modifier = Modifier.size(20.dp))
                            Text("Can't find it? Add your college", style = ui(15f, Semibold, Theme.lime))
                        } }
                        taps += { adding = true }
                    }
                    rows.forEachIndexed { i, row ->
                        Row(Modifier.fillMaxWidth().plainPress { taps.getOrNull(i)?.invoke() }.padding(horizontal = 16.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) { row() }
                        if (i < rows.size - 1) Spacer(Modifier.padding(start = 16.dp).fillMaxWidth().height(0.5.dp).background(IOS.separator))
                    }
                }
                Spacer(Modifier.height(40.dp))
            }
        }
    }

    if (adding) AddCollegeForm(trimmed, add, onDone = { c -> adding = false; choose(c, 350) }, onDismiss = { adding = false })
}

@Composable
private fun CollegeRow(c: College, on: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(c.flagEmoji, style = ui(22f))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(c.name, style = ui(17f), maxLines = 2)
            if (c.place.isNotEmpty()) Text(c.place, style = ui(12f, color = Theme.muted), maxLines = 1)
        }
        c.players?.takeIf { it > 0 }?.let { n ->
            Text("$n ${if (n == 1) "player" else "players"}", style = mono(11f, Theme.lime),
                modifier = Modifier.background(Theme.limeTint, CircleShape).padding(horizontal = 8.dp, vertical = 3.dp))
        }
        if (on) SymbolIcon(Sym.check, 17f, Theme.lime)
    }
}

// A college that isn't on the list: its name, city and country.
@Composable
private fun AddCollegeForm(name0: String, add: suspend (String, String?, String) -> College, onDone: (College) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(name0) }
    var city by remember { mutableStateOf("") }
    var country by remember { mutableStateOf(Locale.getDefault().country.ifEmpty { "IN" }) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var choosingCountry by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val clean = name.trim()
    // Every country, by name in the phone's language.
    val countries = remember {
        Locale.getISOCountries().map { it to Locale("", it).displayCountry }.filter { it.second.isNotEmpty() }.sortedBy { it.second }
    }
    IosSheet(onDismiss) {
        SheetBar("Add your college", leading = "Cancel" to onDismiss, trailing = Triple(if (saving) "Adding…" else "Add", {
            scope.launch {
                saving = true; error = null
                val place = city.trim()
                try { onDone(add(clean, place.ifEmpty { null }, country)) } catch (e: Exception) { error = e.message }
                saving = false
            }
        }, !saving && clean.length >= 3))
        Spacer(Modifier.height(20.dp))
        GroupedSection(rows = listOf(
            { FormField(name, { name = it }, "College name", Modifier.fillMaxWidth(), words = true) },
            { FormField(city, { city = it }, "City (optional)", Modifier.fillMaxWidth(), words = true) },
        ))
        Spacer(Modifier.height(35.dp))
        GroupedSection(rows = listOf({
            Text("Country", style = ui(17f), modifier = Modifier.weight(1f))
            Text("${College.flag(country) ?: ""} ${Locale("", country).displayCountry}", style = ui(17f, color = IOS.secondary))
            SymbolIcon(Sym.chevronRight, 13f, IOS.secondary.copy(alpha = 0.5f))
        }), onTap = listOf({ choosingCountry = true }))
        error?.let { e ->
            Spacer(Modifier.height(35.dp))
            GroupedSection(rows = listOf({ Text(e, style = ui(17f, color = Theme.orange)) }))
        }
    }
    if (choosingCountry) IosSheet({ choosingCountry = false }) {
        SheetBar("Country", leading = "Back" to { choosingCountry = false })
        LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            items(countries, key = { it.first }) { (code, label) ->
                Row(Modifier.fillMaxWidth().background(IOS.groupedRow).plainPress { country = code; choosingCountry = false }.padding(horizontal = 16.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${College.flag(code) ?: ""} $label", style = ui(17f), modifier = Modifier.weight(1f))
                    if (code == country) SymbolIcon(Sym.check, 17f, Theme.lime)
                }
            }
        }
    }
}
