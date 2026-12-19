package com.telchar.codex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.telchar.codex.data.Attempt
import com.telchar.codex.data.Practice
import com.telchar.codex.data.Technique
import com.telchar.codex.ui.LocalCodex
import com.telchar.codex.ui.LocalPractice
import com.telchar.codex.ui.LocalProgress
import com.telchar.codex.ui.Nav
import com.telchar.codex.ui.components.Eyebrow
import com.telchar.codex.ui.components.Header
import com.telchar.codex.ui.components.Plate
import com.telchar.codex.ui.components.ScreenBox
import com.telchar.codex.ui.components.SmallPlate
import com.telchar.codex.ui.components.Tag
import com.telchar.codex.ui.theme.Forge

private fun day(ms: Long) = java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale.UK).format(java.util.Date(ms))

private fun gradeColor(g: Float) = when {
    g >= 1f -> Forge.Mithril
    g >= 0.5f -> Forge.Gold
    else -> Forge.Ember
}

/** A tickable row: a box that fills when chosen, and its text. */
@Composable
private fun TickRow(text: String, on: Boolean, color: Color, tag: String, onClick: () -> Unit) {
    Row(
        Modifier
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .fillMaxWidth()
            .border(1.dp, color.copy(alpha = if (on) 0.8f else 0.3f), SmallPlate)
            .background(color.copy(alpha = if (on) 0.12f else 0.03f), SmallPlate)
            .testTag(tag)
            .toggleable(value = on, role = androidx.compose.ui.semantics.Role.Checkbox, onValueChange = { onClick() })
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(20.dp).border(1.dp, color, SmallPlate).background(if (on) color else Color.Transparent, SmallPlate), contentAlignment = Alignment.Center) {
            if (on) Text("✓", style = MaterialTheme.typography.labelMedium, color = Forge.Void, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Forge.Text)
    }
}

@Composable
private fun GradeBar(g: Float, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(4.dp).background(Forge.Line)) {
        Box(Modifier.fillMaxWidth(g.coerceIn(0f, 1f)).height(4.dp).background(gradeColor(g)))
    }
}

/** Log an attempt at one technique, graded against its self-checks, and see the attempts before it. */
@Composable
fun PracticeScreen(nav: Nav, id: String) {
    val codex = LocalCodex.current
    val store = LocalPractice.current
    val progress = LocalProgress.current
    val mastered by progress.mastered
    val all by store.attempts
    val t = codex.technique(id) ?: return
    val history = all.filter { it.techniqueId == t.id }

    var exercise by rememberSaveable(id) { mutableIntStateOf(if (t.practice.isEmpty()) -1 else 0) }
    var passed by remember(id) { mutableStateOf(setOf<Int>()) }
    var minutes by rememberSaveable(id) { mutableIntStateOf(30) }
    var note by rememberSaveable(id) { mutableStateOf("") }
    var saved by remember(id) { mutableStateOf<Attempt?>(null) }
    val color = codex.discipline(t.discipline)?.accent?.let(::Color) ?: Forge.Mithril

    ScreenBox {
        LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
            item { Header(t.title, "Practice log · ${history.size} attempt${if (history.size == 1) "" else "s"}", accent = color, onBack = { nav.back() }) }
            val last = saved
            if (last != null) {
                item { SavedPlate(nav, t, last, history.filter { it.id != last.id }, t.id in mastered) { progress.toggleMastered(t.id) } }
            } else {
                item { Eyebrow("What did you make?", color, Modifier.padding(start = 20.dp, top = 8.dp, bottom = 6.dp)) }
                t.practice.forEachIndexed { i, ex ->
                    item(key = "ex$i") { TickRow(ex, exercise == i, color, "exercise-$i") { exercise = i } }
                }
                item(key = "free") { TickRow("Free practice or my own piece", exercise == -1, color, "exercise-free") { exercise = -1 } }
                if (t.checks.isNotEmpty()) {
                    item { Eyebrow("Which checks does it pass? Be honest", Forge.Silver, Modifier.padding(start = 20.dp, top = 18.dp, bottom = 6.dp)) }
                    t.checks.forEachIndexed { i, c ->
                        item(key = "ck$i") { TickRow(c, i in passed, Forge.Mithril, "check-$i") { passed = if (i in passed) passed - i else passed + i } }
                    }
                }
                item {
                    Eyebrow("Time at the bench", Forge.Silver, Modifier.padding(start = 20.dp, top = 18.dp, bottom = 6.dp))
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(15, 30, 60, 90, 120, 180)) { m -> Tag(if (m < 60) "$m min" else "${m / 60f}".removeSuffix(".0") + " h", if (minutes == m) color else Forge.Muted) { minutes = m } }
                    }
                }
                item {
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        placeholder = { Text("What went well, what to change next time") },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = color, unfocusedBorderColor = Forge.Line, cursorColor = color),
                    )
                }
                item {
                    val preview = Practice.grade(Attempt(0, t.id, exercise, passed, minutes, note), t)
                    Plate(Modifier.padding(horizontal = 16.dp).testTag("log-attempt"), accent = gradeColor(preview), onClick = {
                        val a = Attempt(System.currentTimeMillis(), t.id, exercise, passed, minutes, note.trim())
                        store.log(a); saved = a
                    }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Log this attempt", style = MaterialTheme.typography.titleMedium, color = Forge.Text)
                                Text(
                                    if (t.checks.isEmpty()) "No self-checks on this guide yet" else "${passed.size} of ${t.checks.size} checks · ${Practice.verdict(preview)}",
                                    style = MaterialTheme.typography.labelMedium, color = Forge.Muted,
                                )
                            }
                            Text("Save ›", style = MaterialTheme.typography.labelLarge, color = gradeColor(preview))
                        }
                    }
                }
            }
            if (history.isNotEmpty()) {
                item { Eyebrow("Your attempts", Forge.Silver, Modifier.padding(start = 20.dp, top = 22.dp, bottom = 6.dp)) }
                items(history, key = { it.id }) { a -> AttemptRow(a, t, Modifier.padding(horizontal = 16.dp, vertical = 5.dp), onDelete = { store.delete(a.id) }) }
            }
        }
    }
}

@Composable
private fun SavedPlate(nav: Nav, t: Technique, a: Attempt, earlier: List<Attempt>, isMastered: Boolean, master: () -> Unit) {
    val g = Practice.grade(a, t)
    // Compare only with your own past attempts: a personal best or a step up is the reward, never a ranking.
    val best = earlier.maxOfOrNull { Practice.grade(it, t) }
    val gain = earlier.firstOrNull()?.let { prev -> a.passed.count { it in t.checks.indices } - prev.passed.count { it in t.checks.indices } } ?: 0
    val note = when {
        earlier.isEmpty() -> "First attempt logged. Everything from here is progress."
        best != null && g > best -> "Your best yet on this guide."
        gain > 0 -> "$gain more check${if (gain == 1) "" else "s"} than last time."
        else -> "Logged. Each attempt teaches your hands something."
    }
    androidx.compose.runtime.LaunchedEffect(a.id) {
        com.telchar.codex.ui.components.Anvil.tink(if (g >= 1f) 5 else 2 + (g * 3).toInt(), big = g >= 1f || (best != null && g > best))
    }
    Plate(Modifier.padding(16.dp), accent = gradeColor(g)) {
        Eyebrow("Logged", color = gradeColor(g))
        Spacer(Modifier.height(6.dp))
        Text(Practice.verdict(g), style = MaterialTheme.typography.headlineSmall, color = Forge.Text)
        Spacer(Modifier.height(2.dp))
        Text(note.uppercase(), style = MaterialTheme.typography.labelMedium, color = if (best != null && g > best || gain > 0) Forge.Gold else Forge.Muted)
        Spacer(Modifier.height(6.dp))
        val missed = t.checks.indices.filter { it !in a.passed }.map { t.checks[it] }
        if (missed.isEmpty()) {
            Text("Every check passed. That is the standard a workshop would sign off.", style = MaterialTheme.typography.bodyMedium, color = Forge.Muted)
            if (!isMastered) {
                Spacer(Modifier.height(10.dp))
                Text("Mark as mastered ›", style = MaterialTheme.typography.labelLarge, color = Forge.Mithril, modifier = Modifier.clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = master).padding(vertical = 12.dp))
            }
        } else {
            Text("Aim for these next time:", style = MaterialTheme.typography.bodyMedium, color = Forge.Muted)
            missed.forEach { Text("▸ $it", style = MaterialTheme.typography.bodyMedium, color = Forge.Ember, modifier = Modifier.padding(top = 4.dp)) }
            if (t.pitfalls.isNotEmpty() || LocalCodex.current.troublesFor(t.id).isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text("Read the guide's common failures ›", style = MaterialTheme.typography.labelLarge, color = Forge.Ember, modifier = Modifier.clickable(role = androidx.compose.ui.semantics.Role.Button) { nav.technique(t.id) }.padding(vertical = 12.dp))
            }
        }
    }
}

@Composable
private fun AttemptRow(a: Attempt, t: Technique, modifier: Modifier = Modifier, onOpen: (() -> Unit)? = null, onDelete: (() -> Unit)? = null) {
    val g = Practice.grade(a, t)
    Plate(modifier, accent = gradeColor(g), onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${day(a.id)} · ${a.minutes} min" + if (onOpen != null) " · ${t.title}" else "", style = MaterialTheme.typography.labelMedium, color = Forge.Muted)
                Text(t.practice.getOrNull(a.exercise) ?: "Free practice", style = MaterialTheme.typography.bodyMedium, color = Forge.Text, maxLines = 2)
            }
            Spacer(Modifier.width(10.dp))
            Text(Practice.verdict(g), style = MaterialTheme.typography.labelLarge, color = gradeColor(g))
        }
        Spacer(Modifier.height(8.dp))
        GradeBar(g)
        if (a.note.isNotBlank()) Text(a.note, style = MaterialTheme.typography.bodyMedium, color = Forge.Body, modifier = Modifier.padding(top = 8.dp))
        if (onDelete != null) {
            // two taps to delete: a logged attempt can't be brought back, so one stray tap mustn't lose it
            var armed by remember(a.id) { mutableStateOf(false) }
            Text(
                if (armed) "Tap again to delete" else "Delete",
                style = MaterialTheme.typography.labelMedium,
                color = if (armed) Forge.Rose else Forge.Faint,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = if (armed) "Delete this attempt" else "Ask to delete") {
                        if (armed) onDelete() else armed = true
                    }
                    .padding(vertical = 12.dp, horizontal = 2.dp),
            )
            if (armed) androidx.compose.runtime.LaunchedEffect(a.id) { kotlinx.coroutines.delay(4000); armed = false }
        }
    }
}

/** Everything you have logged, newest first, with totals. */
@Composable
fun PracticeLogScreen(nav: Nav) {
    val codex = LocalCodex.current
    val all by LocalPractice.current.attempts
    val list = all.mapNotNull { a -> codex.technique(a.techniqueId)?.let { a to it } }
    val provenCount = list.map { it.second }.distinctBy { it.id }.count { Practice.proven(all, it) }
    val hours = list.sumOf { it.first.minutes } / 60f
    ScreenBox {
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            item { Header("Practice log", "Your bench record", accent = Forge.Mithril, onBack = { nav.back() }) }
            item {
                Plate(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), accent = Forge.Mithril) {
                    Text("${list.size} attempts · ${"%.1f".format(hours)} h at the bench", style = MaterialTheme.typography.titleMedium, color = Forge.Text)
                    Text("$provenCount technique${if (provenCount == 1) "" else "s"} bench-proven", style = MaterialTheme.typography.labelMedium, color = Forge.Muted)
                }
            }
            if (list.isEmpty()) item {
                Text(
                    "Nothing logged yet. Open any guide, try one of its practice exercises, then tap \"Log a practice attempt\" and grade your piece against its self-checks.",
                    style = MaterialTheme.typography.bodyMedium, color = Forge.Muted, modifier = Modifier.padding(20.dp),
                )
            }
            items(list, key = { it.first.id }) { (a, t) -> AttemptRow(a, t, Modifier.padding(horizontal = 16.dp, vertical = 5.dp), onOpen = { nav.practice(t.id) }) }
        }
    }
}

/** On a guide: a way into its practice log, with the best grade so far. */
@Composable
fun PracticeEntry(nav: Nav, t: Technique, color: Color, modifier: Modifier = Modifier) {
    val all by LocalPractice.current.attempts
    val mine = all.filter { it.techniqueId == t.id }
    val best = mine.maxOfOrNull { Practice.grade(it, t) }
    Plate(modifier.testTag("practice"), accent = color, onClick = { nav.practice(t.id) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Log a practice attempt", style = MaterialTheme.typography.titleMedium, color = Forge.Text)
                Text(
                    if (best == null) "Grade your piece against the checks above" else "${mine.size} logged · best: ${Practice.verdict(best)}",
                    style = MaterialTheme.typography.labelMedium, color = Forge.Muted,
                )
            }
            Text("Log ›", style = MaterialTheme.typography.labelLarge, color = color)
        }
    }
}
