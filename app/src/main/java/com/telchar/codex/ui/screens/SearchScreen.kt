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
    // Recent searches: the last 6 that found something, kept in their own prefs. Keep in step with searchHome() in web/fx.js.
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val recentPrefs = remember { ctx.getSharedPreferences("telchar_search", android.content.Context.MODE_PRIVATE) }
    var recent by remember { mutableStateOf(recentPrefs.getString("recent", "")!!.split('|').filter { it.isNotBlank() }) }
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
    val words = if (terms.isEmpty()) emptyList() else com.telchar.codex.data.Glossary.search(q, codex.glossary).take(5)
    val eras = codex.eras.filter { hit(it.name, it.summary, it.region, it.hallmarks.joinToString(), it.iconic.joinToString()) }
    val fixes = codex.fixes.filter { hit(it.group, it.symptom, it.why, it.fix) }

    val found = techs.size + eras.size + fixes.size
    LaunchedEffect(q) {
        val v = q.trim().lowercase()
        if (v.length < 3) return@LaunchedEffect
        kotlinx.coroutines.delay(1500)
        if (found == 0) return@LaunchedEffect
        recent = (listOf(v) + recent.filter { it != v }).take(6)
        recentPrefs.edit().putString("recent", recent.joinToString("|")).apply()
    }
    ScreenBox {
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            item { Header("Search the Codex", "Techniques, words and ages", onBack = { nav.back() }) }
            item {
                OutlinedTextField(
                    value = q,
                    onValueChange = { q = it },
                    placeholder = { Text("e.g. bezel, granulation, solder") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).focusRequester(focus),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Forge.Mithril,
                        unfocusedBorderColor = Forge.Line,
                        cursorColor = Forge.Mithril,
                    ),
                )
            }
            // Search home: an empty box is a dead end, so offer starting points and a surprise. Keep in step with searchHome() in web/fx.js.
            if (terms.isEmpty()) item {
                androidx.compose.foundation.layout.Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    if (recent.isNotEmpty()) {
                        Text("RECENT", style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                        androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 6.dp))
                        com.telchar.codex.ui.components.TagRow(recent.map { "↺ $it" }) { q = it.removePrefix("↺ ") }
                        androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 16.dp))
                    }
                    Text("TRY", style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                    androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 6.dp))
                    com.telchar.codex.ui.components.TagRow(listOf("bezel", "granulation", "hard solder", "firescale", "annealing", "prong setting", "enamel", "lost wax", "chain", "polishing")) { q = it }
                    androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 20.dp))
                    Plate(accent = Forge.Ember, onClick = { codex.techniques.randomOrNull()?.let { nav.technique(it.id) } }) {
                        Text("Surprise me", style = MaterialTheme.typography.titleLarge, color = Forge.Text)
                        Text("Open a random guide. Something new to learn today.", style = MaterialTheme.typography.bodyMedium, color = Forge.Muted)
                    }
                }
            }
            if (fixes.isNotEmpty()) item { Eyebrow("Fix it · ${fixes.size}", Forge.Rose, Modifier.padding(start = 20.dp, top = 20.dp, bottom = 6.dp)) }
            items(fixes, key = { "f" + it.symptom }) { f ->
                Plate(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), accent = Forge.Rose, onClick = { nav.fix() }) {
                    Text(f.group.uppercase(), style = MaterialTheme.typography.labelSmall, color = Forge.Rose)
                    Text(f.symptom, style = MaterialTheme.typography.titleMedium, color = Forge.Text)
                    Text(f.fix, style = MaterialTheme.typography.bodySmall, color = Forge.Muted, maxLines = 2)
                }
            }
            if (terms.isNotEmpty() && techs.isEmpty() && eras.isEmpty() && fixes.isEmpty() && words.isEmpty()) {
                item { Text("Nothing in the codex matches \"$q\".", color = Forge.Muted, modifier = Modifier.padding(20.dp)) }
            }
            if (words.isNotEmpty()) item { Eyebrow("Glossary · ${words.size}", Forge.Silver, Modifier.padding(start = 20.dp, top = 20.dp, bottom = 6.dp)) }
            items(words, key = { "g" + it.term }) { TermPlate(it, nav, Forge.Silver, Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) }
            if (techs.isNotEmpty()) item { Eyebrow("Techniques · ${techs.size}", Forge.Mithril, Modifier.padding(start = 20.dp, top = 20.dp, bottom = 6.dp)) }
            items(techs, key = { "t" + it.id }) { TechniqueRow(it, nav, Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) }
            if (eras.isNotEmpty()) item { Eyebrow("Ages · ${eras.size}", Forge.Gold, Modifier.padding(start = 20.dp, top = 20.dp, bottom = 6.dp)) }
            items(eras, key = { "e" + it.id }) { e ->
                Plate(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), accent = Forge.Gold, onClick = { nav.era(e.id) }) {
                    Text(e.period, style = MaterialTheme.typography.labelSmall, color = Forge.Gold)
                    Text(e.name, style = MaterialTheme.typography.titleMedium, color = Forge.Text)
                }
            }
        }
    }
}
