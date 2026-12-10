package com.telchar.codex.ui.screens

import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.telchar.codex.data.Term
import com.telchar.codex.ui.LocalCodex
import com.telchar.codex.ui.Nav
import com.telchar.codex.ui.components.Eyebrow
import com.telchar.codex.ui.components.Header
import com.telchar.codex.ui.components.Plate
import com.telchar.codex.ui.components.ScreenBox
import com.telchar.codex.ui.components.TagRow
import com.telchar.codex.ui.theme.Forge

@Composable
fun GlossaryScreen(nav: Nav) {
    val codex = LocalCodex.current
    var q by rememberSaveable { mutableStateOf("") }
    val shown = codex.glossary.filter { q.isBlank() || it.term.contains(q, true) || it.definition.contains(q, true) }
    ScreenBox {
        LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
            item { Header("Glossary", "${codex.glossary.size} words of the bench", accent = Forge.Ember, onBack = { nav.back() }) }
            item {
                Plate(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), accent = Forge.Rose, onClick = { nav.flashcards() }) {
                    Text("Study these as flashcards ›", style = MaterialTheme.typography.titleSmall, color = Forge.Rose)
                }
            }
            item {
                OutlinedTextField(
                    q, { q = it }, placeholder = { Text("Find a word") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Forge.Ember, unfocusedBorderColor = Forge.Line, cursorColor = Forge.Ember),
                )
            }
            var letter = ' '
            shown.forEach { t ->
                val first = t.term.first().uppercaseChar()
                if (first != letter) { letter = first; item(key = "L$first") { Eyebrow(first.toString(), Forge.Ember, Modifier.padding(start = 20.dp, top = 16.dp, bottom = 6.dp)) } }
                item(key = t.term) { TermPlate(t, nav, Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) }
            }
        }
    }
}

@Composable
fun TermPlate(t: Term, nav: Nav, modifier: Modifier = Modifier) {
    val codex = LocalCodex.current
    val links = t.see.mapNotNull { codex.technique(it) }
    Plate(modifier, accent = Forge.Ember) {
        Text(t.term, style = MaterialTheme.typography.titleMedium, color = Forge.Text)
        Spacer(Modifier.height(2.dp))
        Text(t.definition, style = MaterialTheme.typography.bodyMedium, color = Forge.Muted)
        if (links.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            TagRow(links.map { it.title }, Forge.Mithril) { title -> links.firstOrNull { it.title == title }?.let { nav.technique(it.id) } }
        }
    }
}
