package com.telchar.codex.ui.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import com.telchar.codex.ui.LocalCodex
import com.telchar.codex.ui.Nav
import com.telchar.codex.ui.components.Eyebrow
import com.telchar.codex.ui.components.Header
import com.telchar.codex.ui.components.Plate
import com.telchar.codex.ui.components.ScreenBox
import com.telchar.codex.ui.theme.Forge

@Composable
fun SearchScreen(nav: Nav) {
    val codex = LocalCodex.current
    var q by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    val terms = q.lowercase().split(" ").filter { it.isNotBlank() }
    fun hit(vararg fields: String): Boolean {
        if (terms.isEmpty()) return false
        val hay = fields.joinToString(" ").lowercase()
        return terms.all { it in hay }
    }
    val techs = codex.techniques.filter {
        hit(it.title, it.summary, it.tools.joinToString(), it.materials.joinToString(), it.steps.joinToString { s -> s.title + " " + s.detail }, it.specs.joinToString { s -> s.key + " " + s.value })
    }.sortedByDescending { if (hit(it.title)) 1 else 0 }
    val eras = codex.eras.filter { hit(it.name, it.summary, it.region, it.hallmarks.joinToString(), it.iconic.joinToString()) }
    val tables = codex.tables.filter { hit(it.title, it.note, it.rows.flatten().joinToString()) }
    val words = codex.glossary.filter { hit(it.term, it.definition) }.sortedByDescending { if (hit(it.term)) 1 else 0 }

    ScreenBox {
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            item { Header("Search the Codex", "Techniques · words · ages · tables", onBack = { nav.back() }) }
            item {
                OutlinedTextField(
                    value = q,
                    onValueChange = { q = it },
                    placeholder = { Text("e.g. bezel, granulation, 18k solder") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).focusRequester(focus),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Forge.Mithril,
                        unfocusedBorderColor = Forge.Line,
                        cursorColor = Forge.Mithril,
                    ),
                )
            }
            if (terms.isNotEmpty() && techs.isEmpty() && eras.isEmpty() && tables.isEmpty() && words.isEmpty()) {
                item { Text("Nothing in the codex matches \"$q\".", color = Forge.Muted, modifier = Modifier.padding(20.dp)) }
            }
            if (words.isNotEmpty()) item { Eyebrow("Glossary · ${words.size}", Forge.Ember, Modifier.padding(start = 20.dp, top = 20.dp, bottom = 6.dp)) }
            items(words.take(6), key = { "g" + it.term }) { w -> TermPlate(w, nav, Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) }
            if (techs.isNotEmpty()) item { Eyebrow("Techniques · ${techs.size}", Forge.Mithril, Modifier.padding(start = 20.dp, top = 20.dp, bottom = 6.dp)) }
            items(techs, key = { "t" + it.id }) { TechniqueRow(it, nav, Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) }
            if (eras.isNotEmpty()) item { Eyebrow("Ages · ${eras.size}", Forge.Gold, Modifier.padding(start = 20.dp, top = 20.dp, bottom = 6.dp)) }
            items(eras, key = { "e" + it.id }) { e ->
                Plate(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), accent = Forge.Gold, onClick = { nav.era(e.id) }) {
                    Text(e.period, style = MaterialTheme.typography.labelSmall, color = Forge.Gold)
                    Text(e.name, style = MaterialTheme.typography.titleMedium, color = Forge.Text)
                }
            }
            if (tables.isNotEmpty()) item { Eyebrow("Tables · ${tables.size}", Forge.Silver, Modifier.padding(start = 20.dp, top = 20.dp, bottom = 6.dp)) }
            items(tables, key = { "b" + it.id }) { t ->
                Plate(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), accent = Forge.Silver, onClick = { nav.table(t.id) }) {
                    Text(t.title, style = MaterialTheme.typography.titleMedium, color = Forge.Text)
                    Spacer(Modifier.height(2.dp))
                    Text(t.group, style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                }
            }
        }
    }
}
