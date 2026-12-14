package com.editordocs.app.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.editordocs.app.core.SearchOptions
import com.editordocs.app.core.TextMatch
import com.editordocs.app.core.TextSearch
import com.editordocs.app.ui.Tip

/**
 * Bara „Caută și înlocuiește”, sub bara de sus a editorului.
 * Rezultatele se evidențiază în document (galben; cel curent portocaliu).
 */
@Composable
fun FindReplaceBar(controller: EditorController, onClose: () -> Unit, onMessage: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var replacement by rememberSaveable { mutableStateOf("") }
    var showReplace by rememberSaveable { mutableStateOf(false) }
    var matchCase by rememberSaveable { mutableStateOf(false) }
    var ignoreDiacritics by rememberSaveable { mutableStateOf(false) }
    var wholeWord by rememberSaveable { mutableStateOf(false) }
    val options = SearchOptions(matchCase, ignoreDiacritics, wholeWord)

    val rev = controller.revision
    val doc = controller.doc
    val matches = remember(query, options, rev) { TextSearch.find(doc, query, options) }
    var current by remember { mutableIntStateOf(0) }
    // După o înlocuire: continuăm cu prima potrivire de după locul înlocuit.
    var resumeAfter by remember { mutableStateOf<Pair<Int, Int>?>(null) } // (paragraf, poziție)

    fun show(i: Int) {
        if (matches.isEmpty()) return
        val before = matches.getOrNull(current)?.p
        current = Math.floorMod(i, matches.size)
        // În același paragraf ajunge să aducem rezultatul în ecran (o face paragraful însuși).
        if (matches[current].p !== before) controller.scrollTarget = matches[current].p
    }

    LaunchedEffect(matches) {
        val r = resumeAfter
        if (r != null) {
            resumeAfter = null
            val i = matches.indexOfFirst { it.order > r.first || (it.order == r.first && it.start >= r.second) }
            current = if (i >= 0) i else 0
            if (matches.isNotEmpty()) controller.scrollTarget = matches[current].p
        } else if (current >= matches.size) {
            current = 0
        }
    }
    // Când se schimbă ce cauți, sărim la primul rezultat.
    LaunchedEffect(query, options) {
        current = 0
        if (matches.isNotEmpty()) controller.scrollTarget = matches[0].p
    }
    // Evidențierea în document.
    LaunchedEffect(matches, current) {
        controller.searchHits = if (matches.isEmpty()) null else SearchHits(matches, current.coerceIn(0, matches.size - 1))
    }
    DisposableEffect(Unit) {
        // Paragraful în lucru se închide, ca rezultatele să fie la zi.
        controller.finishEditing()
        onDispose { controller.searchHits = null }
    }

    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    fun replaceCurrent() {
        val m: TextMatch = matches.getOrNull(current) ?: return
        resumeAfter = m.order to (m.start + replacement.length)
        controller.replace(listOf(m), replacement)
    }

    fun replaceAll() {
        if (matches.isEmpty()) return
        val n = controller.replace(matches, replacement)
        onMessage(
            when (n) {
                0 -> "Nu am putut înlocui nimic."
                1 -> "Am înlocuit o apariție. Poți anula cu ↶."
                else -> "Am înlocuit $n apariții. Poți anula toate odată cu ↶."
            }
        )
    }

    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it.replace("\n", "") },
                singleLine = true,
                placeholder = { Text("Caută în document") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        Text(
                            if (matches.isEmpty()) "0" else "${current + 1}/${matches.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (matches.isEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 12.dp),
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { show(current + 1) }),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focus),
            )
            Tip("Rezultatul anterior") {
                IconButton(onClick = { show(current - 1) }, enabled = matches.isNotEmpty()) {
                    Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Rezultatul anterior")
                }
            }
            Tip("Rezultatul următor") {
                IconButton(onClick = { show(current + 1) }, enabled = matches.isNotEmpty()) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Rezultatul următor")
                }
            }
            Tip("Închide căutarea") {
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = "Închide căutarea")
                }
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Tip("Înlocuiește (arată)") {
                FilterChip(
                    selected = showReplace,
                    onClick = { showReplace = !showReplace },
                    label = { Text("Înlocuiește") },
                    leadingIcon = { Icon(Icons.Filled.FindReplace, contentDescription = null) },
                )
            }
            Tip("Aa") { FilterChip(selected = matchCase, onClick = { matchCase = !matchCase }, label = { Text("Aa") }) }
            Tip("ă = a") { FilterChip(selected = ignoreDiacritics, onClick = { ignoreDiacritics = !ignoreDiacritics }, label = { Text("ă = a") }) }
            Tip("Cuvânt întreg") { FilterChip(selected = wholeWord, onClick = { wholeWord = !wholeWord }, label = { Text("Cuvânt întreg") }) }
        }
        if (showReplace) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = replacement,
                    onValueChange = { replacement = it.replace("\n", "") },
                    singleLine = true,
                    placeholder = { Text("Înlocuiește cu") },
                    modifier = Modifier.weight(1f),
                )
                Tip("Înlocuiește rezultatul") {
                    TextButton(onClick = { replaceCurrent() }, enabled = matches.isNotEmpty()) { Text("Înlocuiește") }
                }
                Tip("Înlocuiește tot") {
                    TextButton(onClick = { replaceAll() }, enabled = matches.isNotEmpty()) { Text("Toate") }
                }
            }
        }
    }
    HorizontalDivider()
}
