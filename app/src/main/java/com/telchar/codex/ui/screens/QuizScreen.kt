package com.telchar.codex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.telchar.codex.data.Question
import com.telchar.codex.data.Quiz
import com.telchar.codex.ui.LocalCodex
import com.telchar.codex.ui.LocalJournal
import com.telchar.codex.ui.LocalProgress
import com.telchar.codex.ui.Nav
import com.telchar.codex.ui.components.Eyebrow
import com.telchar.codex.ui.components.Header
import com.telchar.codex.ui.components.PlateShape
import com.telchar.codex.ui.components.Plate
import com.telchar.codex.ui.components.ScreenBox
import com.telchar.codex.ui.components.SmallPlate
import com.telchar.codex.ui.theme.Forge
import com.telchar.codex.ui.theme.Mono

private const val ROUND = 10

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuizScreen(nav: Nav) {
    val codex = LocalCodex.current
    val journal = LocalJournal.current
    val progress = LocalProgress.current
    val best by journal.quizBest
    var scope by rememberSaveable { mutableStateOf("all") }
    var seed by rememberSaveable { mutableStateOf(System.nanoTime()) }
    val pool = remember(scope) {
        when (scope) {
            "all" -> codex.techniques
            "marked" -> (progress.marked.value + progress.mastered.value).mapNotNull { codex.technique(it) }
            else -> codex.techniquesFor(scope)
        }
    }
    val questions: List<Question> = remember(scope, seed) { Quiz.round(pool, codex.techniques, codex.eras, ROUND, seed, withAges = scope == "all") }
    var index by rememberSaveable(scope, seed) { mutableIntStateOf(0) }
    var picked by rememberSaveable(scope, seed) { mutableIntStateOf(-1) }
    var score by rememberSaveable(scope, seed) { mutableIntStateOf(0) }
    var saved by rememberSaveable(scope, seed) { mutableStateOf(false) }
    fun again() { seed = System.nanoTime() }

    ScreenBox {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
            Header("Bench Trials", "Practice quiz", accent = Forge.Mithril, onBack = { nav.back() })
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ScopeChip("Everything", scope == "all") { scope = "all" }
                    ScopeChip("My techniques", scope == "marked") { scope = "marked" }
                    codex.disciplines.forEach { d -> ScopeChip(d.name, scope == d.id, Color(d.accent)) { scope = d.id } }
                }
                if (questions.isEmpty()) {
                    Plate(accent = Forge.Rose) {
                        Text(if (scope == "marked") "Mark or master a few techniques first, then test yourself on them here." else "Not enough figures here for a round yet.", color = Forge.Text)
                    }
                } else if (index >= questions.size) {
                    androidx.compose.runtime.LaunchedEffect(seed, scope) { if (!saved) { journal.quizScore(score); saved = true } }
                    Plate(accent = Forge.Gold) {
                        Eyebrow("Round complete", Forge.Gold)
                        Spacer(Modifier.height(6.dp))
                        Text("$score / ${questions.size}", style = MaterialTheme.typography.displaySmall.copy(fontFamily = Mono), color = Forge.Gold)
                        Text(verdict(score, questions.size), style = MaterialTheme.typography.bodyMedium, color = Forge.Text)
                        Spacer(Modifier.height(6.dp))
                        Text("Best round: ${maxOf(best, score)} · streak ${journal.streak()} days", style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                    }
                    Plate(accent = Forge.Mithril, onClick = { again() }) { Text("Another round ›", style = MaterialTheme.typography.titleMedium, color = Forge.Mithril) }
                } else {
                val q = questions[index]
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${index + 1} / ${questions.size}", style = MaterialTheme.typography.labelLarge.copy(fontFamily = Mono), color = Forge.Mithril)
                    Spacer(Modifier.width(10.dp))
                    LinearProgressIndicator(progress = { index / questions.size.toFloat() }, modifier = Modifier.weight(1f).height(3.dp), color = Forge.Mithril, trackColor = Forge.Line, drawStopIndicator = {})
                    Spacer(Modifier.width(10.dp))
                    Text("$score ✓", style = MaterialTheme.typography.labelLarge.copy(fontFamily = Mono), color = Forge.Gold)
                }
                Plate(accent = Forge.Mithril) {
                    Eyebrow(q.prompt, Forge.Mithril)
                    Spacer(Modifier.height(6.dp))
                    Text(q.context, style = MaterialTheme.typography.titleMedium, color = Forge.Text)
                }
                q.options.forEachIndexed { i, o ->
                    val state = when {
                        picked < 0 -> 0
                        i == q.answer -> 1
                        i == picked -> 2
                        else -> 3
                    }
                    val c = when (state) { 1 -> Forge.Mithril; 2 -> Forge.Rose; 3 -> Forge.Line; else -> Forge.Line }
                    Text(
                        o, style = MaterialTheme.typography.bodyLarge,
                        color = when (state) { 1 -> Forge.Mithril; 2 -> Forge.Rose; 3 -> Forge.Muted; else -> Forge.Text },
                        modifier = Modifier.fillMaxWidth().testTag("quizOption").border(1.dp, c, PlateShape)
                            .background(if (state == 1) Forge.Mithril.copy(alpha = 0.08f) else if (state == 2) Forge.Rose.copy(alpha = 0.08f) else Forge.Panel, PlateShape)
                            .clickable(enabled = picked < 0) { picked = i; if (i == q.answer) score++ }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    )
                }
                if (picked >= 0) {
                    Text(if (picked == q.answer) "Right." else "The answer is ${q.options[q.answer]}.", color = if (picked == q.answer) Forge.Mithril else Forge.Rose, style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val link = q.techniqueId?.let { id -> "Read it in the Codex ›" to { nav.technique(id) } } ?: q.eraId?.let { id -> "Read about this age ›" to { nav.era(id) } }
                        if (link != null) Plate(Modifier.weight(1f), accent = Forge.Silver, onClick = link.second) { Text(link.first, color = Forge.Text, style = MaterialTheme.typography.labelLarge) }
                        Plate(Modifier.weight(1f), accent = Forge.Mithril, onClick = { index++; picked = -1 }) {
                            Text(if (index + 1 < questions.size) "Next ›" else "See score ›", color = Forge.Mithril, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                }
            }
        }
    }
}

private fun verdict(score: Int, of: Int) = when {
    score == of -> "Flawless. A master's eye for the figures."
    score >= of * 0.8 -> "Journeyman work. A couple to revisit."
    score >= of * 0.5 -> "Solid apprentice. The Codex links will fill the gaps."
    else -> "Back to the bench book: read the techniques you missed, then try again."
}

@Composable
internal fun ScopeChip(text: String, on: Boolean, color: Color = Forge.Mithril, onClick: () -> Unit) {
    Text(
        text, style = MaterialTheme.typography.labelMedium, color = if (on) color else Forge.Muted,
        modifier = Modifier.border(1.dp, if (on) color else Forge.Line, SmallPlate)
            .background(if (on) color.copy(alpha = 0.1f) else Forge.Panel, SmallPlate)
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 8.dp),
    )
}
