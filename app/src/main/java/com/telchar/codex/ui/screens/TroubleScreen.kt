package com.telchar.codex.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import kotlinx.coroutines.launch
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.telchar.codex.ui.LocalCodex
import com.telchar.codex.ui.Nav
import com.telchar.codex.ui.components.Bullet
import com.telchar.codex.ui.components.Eyebrow
import com.telchar.codex.ui.components.Header
import com.telchar.codex.ui.components.Plate
import com.telchar.codex.ui.components.ScreenBox
import com.telchar.codex.ui.components.Tag
import com.telchar.codex.ui.theme.Forge

/** "What went wrong?" Every problem, grouped by where it happens, with a filter. */
@Composable
fun TroubleshooterScreen(nav: Nav) {
    val codex = LocalCodex.current
    var q by rememberSaveable { mutableStateOf("") }
    var area by rememberSaveable { mutableStateOf<String?>(null) }
    val areas = codex.troubles.map { it.area }.distinct()
    val shown = codex.troubles.filter { (area == null || it.area == area) && it.matches(q) }

    ScreenBox {
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            item { Header("What went wrong?", "Troubleshooter · ${codex.troubles.size} problems", accent = Forge.Ember, onBack = { nav.back() }) }
            item {
                Text(
                    "Pick what you are looking at. Causes are listed most likely first, each with its fix.",
                    style = MaterialTheme.typography.bodyMedium, color = Forge.Muted,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }
            item {
                OutlinedTextField(
                    value = q,
                    onValueChange = { q = it },
                    placeholder = { Text("Describe it, e.g. pits, grey, loose, cracked") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Forge.Ember, unfocusedBorderColor = Forge.Line, cursorColor = Forge.Ember),
                )
            }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { Tag("All", if (area == null) Forge.Ember else Forge.Muted) { area = null } }
                    items(areas) { a -> Tag(a, if (area == a) Forge.Ember else Forge.Muted) { area = if (area == a) null else a } }
                }
            }
            if (shown.isEmpty()) {
                item { Text("Nothing matches. Try one word for what you see, like \"pits\" or \"crack\".", color = Forge.Muted, modifier = Modifier.padding(20.dp)) }
            }
            shown.groupBy { it.area }.forEach { (a, list) ->
                item { Eyebrow("$a · ${list.size}", Forge.Ember, Modifier.padding(start = 20.dp, top = 18.dp, bottom = 6.dp)) }
                items(list, key = { it.id }) { tr ->
                    Plate(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), accent = Forge.Ember, onClick = { nav.trouble(tr.id) }) {
                        Text(tr.symptom, style = MaterialTheme.typography.titleMedium, color = Forge.Text)
                        Spacer(Modifier.height(2.dp))
                        Text(tr.sign, style = MaterialTheme.typography.bodyMedium, color = Forge.Muted, maxLines = 2)
                    }
                }
            }
        }
    }
}

/** One problem: what it looks like, its causes in order with fixes, prevention and the guides to read. */
@Composable
fun TroubleScreen(nav: Nav, id: String) {
    val codex = LocalCodex.current
    val tr = codex.trouble(id) ?: return
    // Work through it: one cause at a time. "Still stuck" folds a cause and brings up the next;
    // "That fixed it" rings the anvil and counts the problem as beaten. Nothing is recorded as a failure.
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val prefs = androidx.compose.runtime.remember { ctx.getSharedPreferences("telchar_beaten", android.content.Context.MODE_PRIVATE) }
    val beatenBefore = androidx.compose.runtime.remember(id) { id in prefs.getStringSet("beaten", emptySet())!! }
    val folded = androidx.compose.runtime.remember(id) { androidx.compose.runtime.mutableStateListOf<Int>() }
    var won by rememberSaveable(id) { mutableStateOf(-1) }
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    ScreenBox {
        LazyColumn(state = list, contentPadding = PaddingValues(bottom = 32.dp)) {
            item { Header(tr.symptom, "Troubleshooter · ${tr.area}", accent = Forge.Ember, onBack = { nav.back() }) }
            item {
                Plate(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), accent = Forge.Silver) {
                    Eyebrow("What you see", Forge.Silver)
                    Spacer(Modifier.height(6.dp))
                    Text(tr.sign, style = MaterialTheme.typography.bodyLarge, color = Forge.Text)
                }
            }
            item {
                Eyebrow("Likely causes, most common first", Forge.Ember, Modifier.padding(start = 20.dp, top = 18.dp, bottom = 6.dp))
                if (beatenBefore) Text(
                    "◆ YOU'VE BEATEN THIS ONE BEFORE",
                    style = MaterialTheme.typography.labelSmall, color = Forge.Gold,
                    modifier = Modifier.padding(start = 20.dp, bottom = 6.dp),
                )
            }
            itemsIndexed(tr.causes) { i, c ->
                val isFolded = i in folded && won != i
                Plate(Modifier.padding(horizontal = 16.dp, vertical = 5.dp).alpha(if (isFolded) 0.45f else 1f), accent = if (won == i) Forge.Mithril else Forge.Ember) {
                    Row(verticalAlignment = Alignment.Top) {
                        Text("${i + 1}", style = MaterialTheme.typography.titleLarge, color = Forge.Ember, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.cause, style = MaterialTheme.typography.bodyLarge, color = Forge.Text)
                            Spacer(Modifier.height(8.dp))
                            Eyebrow("Fix", Forge.Mithril)
                            Spacer(Modifier.height(4.dp))
                            Text(c.fix, style = MaterialTheme.typography.bodyMedium, color = Forge.Text.copy(alpha = 0.85f))
                            when {
                                won == i -> {
                                    Spacer(Modifier.height(10.dp))
                                    Text("◆ BEATEN. NICE WORK AT THE BENCH.", style = MaterialTheme.typography.labelMedium, color = Forge.Mithril, fontWeight = FontWeight.Bold)
                                }
                                !isFolded && won < 0 -> {
                                    Spacer(Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Tag("That fixed it", Forge.Mithril) {
                                            won = i
                                            com.telchar.codex.ui.components.Anvil.tink(5, big = true)
                                            if (com.telchar.codex.ui.components.BenchFeelPrefs.buzz) haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                            val set = prefs.getStringSet("beaten", emptySet())!!.toMutableSet()
                                            if (set.add(id)) prefs.edit().putStringSet("beaten", set).apply()
                                        }
                                        if (i < tr.causes.lastIndex) Tag("Still stuck › next", Forge.Muted) {
                                            folded += i
                                            com.telchar.codex.ui.components.Anvil.tink(1)
                                            // header, what you see and the causes eyebrow come first
                                            scope.launch { list.animateScrollToItem(3 + i + 1) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (tr.prevent.isNotEmpty()) {
                item {
                    Plate(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), accent = Forge.Mithril) {
                        Eyebrow("Next time", Forge.Mithril)
                        Spacer(Modifier.height(6.dp))
                        tr.prevent.forEach { Bullet(it, Forge.Mithril) }
                    }
                }
            }
            val guides = tr.see.mapNotNull(codex::technique)
            if (guides.isNotEmpty()) {
                item { Eyebrow("Guides that teach the cure", Forge.Silver, Modifier.padding(start = 20.dp, top = 12.dp, bottom = 6.dp)) }
                items(guides, key = { it.id }) { TechniqueRow(it, nav, Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) }
            }
        }
    }
}
