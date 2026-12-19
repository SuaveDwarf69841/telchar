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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.telchar.codex.data.Glossary
import com.telchar.codex.data.Technique
import com.telchar.codex.data.Term
import com.telchar.codex.ui.LocalCodex
import com.telchar.codex.ui.Nav
import com.telchar.codex.ui.components.Eyebrow
import com.telchar.codex.ui.components.Header
import com.telchar.codex.ui.components.Plate
import com.telchar.codex.ui.components.ScreenBox
import com.telchar.codex.ui.components.TagRow
import com.telchar.codex.ui.theme.Forge

/** A term's definition and the guides that teach it. */
@Composable
fun TermPlate(term: Term, nav: Nav, accent: Color, modifier: Modifier = Modifier) {
    val codex = LocalCodex.current
    Plate(modifier, accent = accent) {
        Text(term.term, style = MaterialTheme.typography.titleMedium, color = Forge.Text)
        Spacer(Modifier.height(4.dp))
        Text(term.definition, style = MaterialTheme.typography.bodyMedium, color = Forge.Text.copy(alpha = 0.85f))
        val guides = term.see.mapNotNull(codex::technique)
        if (guides.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            TagRow(guides.map { it.title }, accent) { title -> guides.firstOrNull { it.title == title }?.let { nav.technique(it.id) } }
        }
    }
}

/** A word to open the Glossary already filtered to, set just before navigating there (the Hall's bench word uses it). */
object GlossarySeed {
    private var next = ""
    fun open(term: String, nav: Nav) { next = term; nav.glossary() }
    fun take(): String = next.also { next = "" }
}

/** Every bench word, A to Z, with a filter. */
@Composable
fun GlossaryScreen(nav: Nav) {
    val codex = LocalCodex.current
    var q by rememberSaveable { mutableStateOf(GlossarySeed.take()) }
    val shown = Glossary.search(q, codex.glossary)
    ScreenBox {
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            item { Header("Glossary", "${codex.glossary.size} bench words", accent = Forge.Silver, onBack = { nav.back() }) }
            item {
                OutlinedTextField(
                    value = q,
                    onValueChange = { q = it },
                    placeholder = { Text("Look up a word, e.g. girdle, pickle, sprue") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Forge.Silver, unfocusedBorderColor = Forge.Line, cursorColor = Forge.Silver),
                )
            }
            if (shown.isEmpty()) item { Text("No word matches \"$q\".", color = Forge.Muted, modifier = Modifier.padding(20.dp)) }
            var letter = ' '
            shown.forEach { term ->
                val first = Glossary.fold(term.term).first().uppercaseChar()
                if (q.isBlank() && first != letter) {
                    letter = first
                    val l = letter
                    item(key = "letter-$l") { Eyebrow(l.toString(), Forge.Silver, Modifier.padding(start = 20.dp, top = 14.dp, bottom = 4.dp)) }
                }
                item(key = term.term) { TermPlate(term, nav, Forge.Silver, Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) }
            }
        }
    }
}

/** On a guide: the bench words it uses, each opening its definition. */
@Composable
fun WordsInGuide(t: Technique, nav: Nav, color: Color, modifier: Modifier = Modifier) {
    val codex = LocalCodex.current
    val terms = remember(t.id) {
        Glossary.termsIn(Glossary.textOf(t), codex.glossary).filter { Glossary.fold(it.term) != Glossary.fold(t.title) }
    }
    if (terms.isEmpty()) return
    var open by rememberSaveable(t.id) { mutableStateOf<String?>(null) }
    Column(modifier.testTag("words")) {
        Eyebrow("Words in this guide · tap to define", Forge.Silver, Modifier.padding(start = 4.dp, bottom = 8.dp))
        TagRow(terms.map { it.term }, Forge.Silver) { open = if (open == it) null else it }
        terms.firstOrNull { it.term == open }?.let { TermPlate(it, nav, color, Modifier.padding(top = 10.dp)) }
    }
}
