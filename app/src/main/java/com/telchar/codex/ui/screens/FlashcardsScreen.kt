package com.telchar.codex.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.telchar.codex.data.Leitner
import com.telchar.codex.ui.LocalCodex
import com.telchar.codex.ui.LocalJournal
import com.telchar.codex.ui.Nav
import com.telchar.codex.ui.components.Eyebrow
import com.telchar.codex.ui.components.Header
import com.telchar.codex.ui.components.Plate
import com.telchar.codex.ui.components.ScreenBox
import com.telchar.codex.ui.theme.Forge
import com.telchar.codex.ui.theme.Mono
import java.time.LocalDate

private const val SESSION = 15
private val BOX_NAMES = listOf("New", "1 day", "3 days", "1 week", "2 weeks", "Known")

/** Glossary flashcards: see a word, recall its meaning, turn the card, say whether you knew it. */
@Composable
fun FlashcardsScreen(nav: Nav) {
    val codex = LocalCodex.current
    val journal = LocalJournal.current
    val cards by journal.cards
    val keys = remember(codex) { codex.glossary.map { it.term } }
    var reverse by rememberSaveable { mutableStateOf(false) }
    var round by rememberSaveable { mutableIntStateOf(0) }
    // the session list is fixed when a round starts, so grading a card does not reshuffle the rest
    val deck = remember(round) { Leitner.session(keys, journal.cards.value, LocalDate.now().toEpochDay(), SESSION) }
    var index by rememberSaveable(round) { mutableIntStateOf(0) }
    var shown by rememberSaveable(round, index) { mutableStateOf(false) }
    var knew by rememberSaveable(round) { mutableIntStateOf(0) }
    val boxes = Leitner.boxes(keys, cards)

    ScreenBox {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
            Header("Flashcards", "Words of the bench", accent = Forge.Ember, onBack = { nav.back() })
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BOX_NAMES.forEachIndexed { i, n ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${boxes[i]}", style = MaterialTheme.typography.titleMedium.copy(fontFamily = Mono), color = if (i == Leitner.TOP) Forge.Gold else Forge.Text)
                            Text(n, style = MaterialTheme.typography.labelSmall, color = Forge.Muted, maxLines = 1)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ScopeChip("Word → meaning", !reverse, Forge.Ember) { reverse = false }
                    ScopeChip("Meaning → word", reverse, Forge.Ember) { reverse = true }
                }
                if (deck.isEmpty()) {
                    Plate(accent = Forge.Gold) {
                        Eyebrow("All caught up", Forge.Gold)
                        Spacer(Modifier.height(6.dp))
                        Text("Nothing is due today. Cards you know come back in a few days; come back tomorrow.", color = Forge.Text)
                    }
                } else if (index >= deck.size) {
                    Plate(accent = Forge.Gold) {
                        Eyebrow("Session done", Forge.Gold)
                        Spacer(Modifier.height(6.dp))
                        Text("$knew / ${deck.size} known", style = MaterialTheme.typography.displaySmall.copy(fontFamily = Mono), color = Forge.Gold)
                        Text("Missed words come back tomorrow. Known ones wait longer each time.", style = MaterialTheme.typography.bodyMedium, color = Forge.Text)
                    }
                    Plate(accent = Forge.Ember, onClick = { round++ }) { Text("Another session ›", style = MaterialTheme.typography.titleMedium, color = Forge.Ember) }
                } else {
                    val term = codex.glossary.first { it.term == deck[index] }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${index + 1} / ${deck.size}", style = MaterialTheme.typography.labelLarge.copy(fontFamily = Mono), color = Forge.Ember)
                        Spacer(Modifier.width(10.dp))
                        LinearProgressIndicator(progress = { index / deck.size.toFloat() }, modifier = Modifier.weight(1f).height(3.dp), color = Forge.Ember, trackColor = Forge.Line, drawStopIndicator = {})
                    }
                    Plate(Modifier.fillMaxWidth().heightIn(min = 220.dp).testTag("flashcard"), accent = Forge.Ember, onClick = { shown = true }) {
                        Eyebrow(if (cards[term.term] == null) "New word" else BOX_NAMES[cards[term.term]!!.box.coerceIn(0, Leitner.TOP)], Forge.Muted)
                        Spacer(Modifier.height(18.dp))
                        Text(
                            if (reverse) term.definition else term.term,
                            style = if (reverse) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.headlineMedium,
                            color = Forge.Text, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(18.dp))
                        if (shown) {
                            Text(
                                if (reverse) term.term else term.definition,
                                style = if (reverse) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.bodyLarge,
                                color = Forge.Ember, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            Text("Tap to turn the card", style = MaterialTheme.typography.labelMedium, color = Forge.Faint, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                        }
                    }
                    if (shown) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Plate(Modifier.weight(1f), accent = Forge.Rose, onClick = { journal.gradeCard(term.term, false); index++ }) {
                                Text("Again", color = Forge.Rose, style = MaterialTheme.typography.titleMedium)
                                Text("back tomorrow", color = Forge.Muted, style = MaterialTheme.typography.labelSmall)
                            }
                            Plate(Modifier.weight(1f), accent = Forge.Mithril, onClick = { journal.gradeCard(term.term, true); knew++; index++ }) {
                                val next = Leitner.GAP[((cards[term.term]?.box ?: 0) + 1).coerceAtMost(Leitner.TOP)]
                                Text("Knew it", color = Forge.Mithril, style = MaterialTheme.typography.titleMedium)
                                Text("back in $next day${if (next == 1) "" else "s"}", color = Forge.Muted, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        term.see.firstNotNullOfOrNull { codex.technique(it) }?.let { t ->
                            Text("Read: ${t.title} ›", style = MaterialTheme.typography.labelLarge, color = Forge.Mithril,
                                modifier = Modifier.padding(4.dp).clickable { nav.technique(t.id) })
                        }
                    }
                }
            }
        }
    }
}
