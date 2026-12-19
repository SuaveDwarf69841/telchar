package com.telchar.codex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.telchar.codex.data.Codex
import com.telchar.codex.data.Recall
import com.telchar.codex.data.RecallCard
import com.telchar.codex.data.RecallStore
import com.telchar.codex.ui.LocalCodex
import com.telchar.codex.ui.LocalJournal
import com.telchar.codex.ui.LocalProgress
import com.telchar.codex.ui.LocalRecall
import com.telchar.codex.ui.Nav
import com.telchar.codex.ui.components.Eyebrow
import com.telchar.codex.ui.components.Header
import com.telchar.codex.ui.components.Plate
import com.telchar.codex.ui.components.ScreenBox
import com.telchar.codex.ui.components.SmallPlate
import com.telchar.codex.ui.theme.Forge

/** The guides whose cards belong in your deck: what you have mastered, marked, practised or read lately. */
@Composable
fun studiedTechniques(): List<String> {
    val codex = LocalCodex.current
    val progress = LocalProgress.current
    val mastered by progress.mastered
    val marked by progress.marked
    val steps by progress.stepChecks
    val recent by LocalJournal.current.recent
    val studied = (recent + marked + mastered + steps.map { it.substringBefore('#') }).distinct().filter { codex.technique(it) != null }
    return studied.ifEmpty { starterDeck(codex) }
}

/** With nothing studied yet, the first guides of the first learning path. */
fun starterDeck(codex: Codex) = codex.paths.firstOrNull()?.steps.orEmpty().take(3)

/**
 * A recall session. [scope] is "due" for today's spaced-repetition review, or a technique id to
 * drill every card from that one guide.
 */
@Composable
fun RecallScreen(nav: Nav, scope: String) {
    val codex = LocalCodex.current
    val store = LocalRecall.current
    val studied = studiedTechniques()
    val drillOf = codex.technique(scope)
    val styles = scope == "styles"
    val queue = remember(scope) {
        mutableStateListOf<RecallCard>().apply {
            addAll(
                when {
                    drillOf != null -> Recall.cardsFor(drillOf, codex)
                    styles -> Recall.styleDrill(codex, store.entries.value, RecallStore.epochDay())
                    else -> Recall.session(codex, studied, store.entries.value, RecallStore.epochDay())
                },
            )
        }
    }
    val total = remember(scope) { queue.size }
    var index by remember(scope) { mutableIntStateOf(0) }
    var chosen by remember(scope) { mutableStateOf<String?>(null) }
    var right by remember(scope) { mutableIntStateOf(0) }
    // right answers in a row: grows with each hit, resets quietly on a miss (no message, no penalty)
    var run by remember(scope) { mutableIntStateOf(0) }
    var best by remember(scope) { mutableIntStateOf(0) }
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val missed = remember(scope) { mutableStateListOf<String>() }
    val seen = remember(scope) { mutableStateListOf<String>() }

    ScreenBox {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
            Header(
                drillOf?.title ?: if (styles) "Identify the style" else "Recall",
                if (drillOf != null) "Drill · every card in this guide" else if (styles) "Styles atlas · spaced repetition" else "Spaced repetition · ${store.reviewedToday} answered today",
                accent = Forge.Mithril,
                onBack = { nav.back() },
            )
            val card = queue.getOrNull(index)
            when {
                total == 0 -> Empty(nav, drill = drillOf != null)
                card == null -> Summary(nav, right, total, best, missed.distinct().mapNotNull(codex::technique).map { it.id to it.title })
                else -> {
                    val t = codex.technique(card.techniqueId)
                    val st = codex.style(card.styleId)
                    val accent = codex.discipline(t?.discipline ?: "")?.accent?.let(::Color) ?: if (st != null) Forge.Gold else Forge.Mithril
                    Progress(index, queue.size, accent)
                    if (run >= 2) Text(
                        "$run in a row".uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = Forge.Ember,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).testTag("run"),
                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                    )
                    Plate(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), accent = accent) {
                        Eyebrow(if (t != null) "${card.kind.label} · ${t.title}" else card.kind.label, color = accent)
                        Spacer(Modifier.height(10.dp))
                        Text(card.prompt, style = MaterialTheme.typography.titleLarge, color = Forge.Text)
                    }
                    card.options.forEachIndexed { i, opt ->
                        val state = when {
                            chosen == null -> 0
                            opt == card.answer -> 1
                            opt == chosen -> 2
                            else -> 3
                        }
                        val color = when (state) { 1 -> Forge.Mithril; 2 -> Forge.Rose; 3 -> Forge.Faint; else -> Forge.Silver }
                        Row(
                            Modifier
                                .padding(horizontal = 16.dp, vertical = 5.dp)
                                .fillMaxWidth()
                                .border(1.dp, color.copy(alpha = if (state == 0) 0.35f else 0.8f), SmallPlate)
                                .background(color.copy(alpha = if (state == 1 || state == 2) 0.12f else 0.04f), SmallPlate)
                                .testTag("option-$i")
                                .semantics {
                                    if (state == 1) stateDescription = "Correct answer"
                                    if (state == 2) stateDescription = "Your answer, wrong"
                                }
                                .clickable(enabled = chosen == null, role = androidx.compose.ui.semantics.Role.Button) {
                                    chosen = opt
                                    val ok = opt == card.answer
                                    val first = card.id !in seen
                                    // only the first answer moves the card in the schedule; the repeat is practice
                                    if (first) { seen += card.id; store.answer(card.id, ok) }
                                    if (ok) {
                                        run++
                                        if (run > best) best = run
                                        if (card.styleId.isNotEmpty()) StyleEye.add(ctx, card.styleId)
                                        com.telchar.codex.ui.components.Anvil.tink(minOf(1 + run / 2, 5), big = run == 5 || run == 10)
                                        if (com.telchar.codex.ui.components.BenchFeelPrefs.buzz) haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                    } else run = 0
                                    if (ok) { if (first) right++ } else {
                                        if (card.techniqueId.isNotEmpty()) missed += card.techniqueId
                                        // a missed card comes round again before the session ends
                                        if (queue.count { it.id == card.id } < 2) queue += card
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            // the letter sits on the first line, so long answers read like a list, not a centred block
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text("ABCD"[i].toString(), style = MaterialTheme.typography.labelLarge, color = color, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(opt, style = MaterialTheme.typography.bodyLarge, color = if (state == 3) Forge.Muted else Forge.Text)
                        }
                    }
                    if (chosen != null) {
                        val ok = chosen == card.answer
                        Text(
                            if (ok) "Right. It sticks harder each time you pull it back out." else "Not quite. The answer is marked; this card comes round again before you finish.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (ok) Forge.Mithril else Forge.Rose,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        )
                        // Next is the one big target; the side trips sit below it
                        Button("Next ›", Forge.Mithril, Modifier.padding(horizontal = 16.dp).fillMaxWidth().testTag("next")) { chosen = null; index++ }
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (t != null) Button("Open guide", Forge.Muted, Modifier.weight(1f)) { nav.technique(t.id) }
                            if (st != null) Button("Open style", Forge.Muted, Modifier.weight(1f)) { nav.style(st.id) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Progress(index: Int, size: Int, accent: Color) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
        Text("Card ${index + 1} of $size", style = MaterialTheme.typography.labelMedium, color = Forge.Muted)
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(3.dp).background(Forge.Line)) {
            Box(Modifier.fillMaxWidth((index.toFloat() / size.coerceAtLeast(1)).coerceIn(0f, 1f)).height(3.dp).background(accent))
        }
    }
}

@Composable
private fun Button(text: String, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .border(1.dp, color.copy(alpha = 0.7f), SmallPlate)
            .background(color.copy(alpha = 0.1f), SmallPlate)
            .clip(SmallPlate)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.labelLarge, color = color) }
}

@Composable
private fun Empty(nav: Nav, drill: Boolean) {
    Plate(Modifier.padding(16.dp), accent = Forge.Mithril) {
        Eyebrow(if (drill) "No cards yet" else "All caught up", color = Forge.Mithril)
        Spacer(Modifier.height(8.dp))
        Text(
            if (drill) "This guide has no specs, temperatures or warnings to drill yet." else "Nothing is due today. Read, mark or master more guides and their specs, temperatures and warnings join your deck. Cards you know well come back less often: tomorrow, then 3, 7, 14, 30 and 60 days.",
            style = MaterialTheme.typography.bodyLarge, color = Forge.Text,
        )
        Spacer(Modifier.height(14.dp))
        Button(if (drill) "Back to the guide" else "Back to the hall", Forge.Mithril) { nav.back() }
    }
}

@Composable
private fun Summary(nav: Nav, right: Int, total: Int, best: Int, missed: List<Pair<String, String>>) {
    // The finish line: your score stamped into a gold seal with a big anvil ring
    var stamped by remember { mutableStateOf(false) }
    val scale by androidx.compose.animation.core.animateFloatAsState(
        if (stamped) 1f else 1.8f,
        androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 380f), label = "stamp",
    )
    androidx.compose.runtime.LaunchedEffect(Unit) {
        stamped = true
        com.telchar.codex.ui.components.Anvil.tink(5, big = true)
    }
    Plate(Modifier.padding(16.dp), accent = Forge.Gold) {
        Box(
            Modifier.fillMaxWidth().graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (stamped) 1f else 0f },
            contentAlignment = Alignment.Center,
        ) { com.telchar.codex.ui.components.HexBadge("$right/$total", Forge.Gold, 104.dp) }
        Spacer(Modifier.height(12.dp))
        Eyebrow("Session complete", color = Forge.Gold)
        Spacer(Modifier.height(8.dp))
        Text("$right of $total right first time", style = MaterialTheme.typography.headlineSmall, color = Forge.Text)
        if (best >= 2) {
            Spacer(Modifier.height(4.dp))
            Text("LONGEST RUN: $best IN A ROW", style = MaterialTheme.typography.labelMedium, color = Forge.Ember)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            if (missed.isEmpty()) "Clean run. These cards now wait longer before they return."
            else "The cards you missed come back tomorrow. A quick re-read now helps them stick:",
            style = MaterialTheme.typography.bodyMedium, color = Forge.Muted,
        )
        missed.forEach { (id, title) ->
            Text("▸ $title", style = MaterialTheme.typography.bodyLarge, color = Forge.Mithril, modifier = Modifier.fillMaxWidth().clickable(role = androidx.compose.ui.semantics.Role.Button) { nav.technique(id) }.padding(vertical = 10.dp))
        }
        Spacer(Modifier.height(14.dp))
        Button("Done", Forge.Gold) { nav.back() }
    }
}
