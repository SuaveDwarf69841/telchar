package com.telchar.codex.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.telchar.codex.ui.LocalCodex
import com.telchar.codex.ui.LocalProgress
import com.telchar.codex.ui.Nav
import com.telchar.codex.ui.components.Eyebrow
import com.telchar.codex.ui.components.HexBadge
import com.telchar.codex.ui.components.LevelPips
import com.telchar.codex.ui.components.Plate
import com.telchar.codex.ui.components.PlateShape
import com.telchar.codex.ui.components.ScreenBox
import com.telchar.codex.ui.components.SectionTitle
import com.telchar.codex.ui.components.levelName
import com.telchar.codex.ui.components.shineSweep
import com.telchar.codex.ui.theme.Forge
import java.time.LocalDate

@Composable
fun HallScreen(nav: Nav) {
    val codex = LocalCodex.current
    val progress = LocalProgress.current
    val journal = com.telchar.codex.ui.LocalJournal.current
    val recent by journal.recent
    val mastered by progress.mastered
    val marked by progress.marked
    val total = codex.techniques.size.coerceAtLeast(1)
    val ratio = mastered.count { codex.technique(it) != null } / total.toFloat()
    val featured = remember(codex) {
        val list = codex.techniques
        if (list.isEmpty()) null else list[(LocalDate.now().toEpochDay() % list.size).toInt()]
    }

    var showAllPaths by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    var showAllMarked by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }

    ScreenBox {
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Box(Modifier.fillMaxWidth().clipToBounds()) {
                com.telchar.codex.ui.components.HeroSigil(Modifier.align(Alignment.TopEnd).offset(x = 70.dp, y = 44.dp))
                Column(
                    Modifier
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Eyebrow("The Smith's Codex", color = Forge.Ember)
                            Spacer(Modifier.height(6.dp))
                            // struck-metal wordmark with a faint mithril glow
                            Text(
                                "TELCHAR",
                                style = MaterialTheme.typography.displaySmall.copy(
                                    brush = com.telchar.codex.ui.components.MetalBrush,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = androidx.compose.ui.unit.TextUnit(5f, androidx.compose.ui.unit.TextUnitType.Sp),
                                    shadow = androidx.compose.ui.graphics.Shadow(Forge.Mithril.copy(alpha = 0.35f), blurRadius = 24f),
                                ),
                            )
                        }
                        Box(
                            Modifier
                                .size(48.dp)
                                .border(1.dp, Forge.Line, PlateShape)
                                .clip(PlateShape)
                                .clickable(role = androidx.compose.ui.semantics.Role.Button) { nav.comfort() },
                            contentAlignment = Alignment.Center,
                        ) { Icon(androidx.compose.material.icons.Icons.Outlined.Tune, "Comfort settings", tint = Forge.Muted) }
                        Spacer(Modifier.width(8.dp))
                        Box(
                            Modifier
                                .size(48.dp)
                                .border(1.dp, Forge.Line, PlateShape)
                                .clip(PlateShape)
                                .clickable(role = androidx.compose.ui.semantics.Role.Button) { nav.search() },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Outlined.Search, "Search", tint = Forge.Mithril) }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Every technique of metal and stone, from the first hammered gold to today. Learn it at the bench.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Forge.Muted,
                    )
                    com.telchar.codex.ui.components.BenchWord(terms = codex.glossary, onOpen = { GlossarySeed.open(it.term, nav) })
                }
                }
            }
            item(key = "status") { com.telchar.codex.ui.components.SmithStrip({ nav.tab("tree") }, Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp)) }
            item(key = "next-move") { NextMove(nav, featured) }
            item {
                Plate(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp), accent = Forge.Ember) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MasteryRing(ratio, Modifier.size(92.dp))
                        Spacer(Modifier.width(18.dp))
                        Column {
                            Eyebrow("Mastery", color = Forge.Ember)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "${mastered.count { codex.technique(it) != null }} / ${codex.techniques.size} techniques",
                                style = MaterialTheme.typography.titleLarge,
                                color = Forge.Text,
                            )
                            Text(
                                "${marked.size} marked to study · ${codex.eras.size} ages",
                                style = MaterialTheme.typography.labelMedium,
                                color = Forge.Muted,
                            )
                        }
                    }
                }
            }
            item(key = "tools") {
                // three bench tools side by side: one glance, one tap, instead of three tall cards to scroll past
                val attempts by com.telchar.codex.ui.LocalPractice.current.attempts
                Row(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RecallTile(nav, Modifier.weight(1f))
                    ToolTile(
                        "Practice", if (attempts.isEmpty()) "—" else "${attempts.size}", if (attempts.isEmpty()) "Log a first piece" else "attempts logged",
                        "Log ›", Forge.Silver, Modifier.weight(1f).testTag("practice-log"),
                    ) { nav.practiceLog() }
                    ToolTile("Troubles", "${codex.troubles.size}", "What went wrong?", "Diagnose ›", Forge.Ember, Modifier.weight(1f).testTag("troubles")) { nav.troubleshooter() }
                }
            }
            val recentList = recent.mapNotNull { codex.technique(it) }.take(3)
            if (recentList.isNotEmpty()) {
                item {
                    Column(Modifier.padding(start = 20.dp, top = 22.dp, bottom = 8.dp)) {
                        SectionTitle("Pick up where you left off", "Recently read", accent = Forge.Silver)
                    }
                }
                items(recentList, key = { "recent-" + it.id }) { t -> TechniqueRow(t, nav, Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) }
            }
            if (codex.fixes.isNotEmpty()) {
                item {
                    Plate(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), accent = Forge.Rose, onClick = { nav.fix() }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            HexBadge("?!", Forge.Rose, 44.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Something went wrong?", style = MaterialTheme.typography.titleMedium, color = Forge.Text)
                                Text("FIX IT: ${codex.fixes.size} COMMON PROBLEMS AND HOW TO FIX THEM", style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                            }
                        }
                    }
                }
            }
            if (codex.paths.isNotEmpty()) {
                item {
                    Column(Modifier.padding(start = 20.dp, top = 22.dp, bottom = 8.dp)) {
                        SectionTitle("Learning paths", "Guided curriculum", accent = Forge.Mithril)
                    }
                }
                val ordered = codex.paths.sortedByDescending { p -> val d = p.steps.count { it in mastered }; if (d in 1 until p.steps.size) 1 else 0 }
                val shown = if (showAllPaths || ordered.size <= 5) ordered else ordered.take(4)
                items(shown, key = { "path-" + it.id }) { p ->
                    val done = p.steps.count { it in mastered }
                    // a finished path turns gold, and its badge catches the light now and then
                    val full = p.steps.isNotEmpty() && done == p.steps.size
                    val color = if (full) Forge.Gold else Color(p.accent)
                    val next = p.steps.firstOrNull { it !in mastered }?.let { codex.technique(it) }
                    Plate(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), accent = color, onClick = { nav.path(p.id) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(if (full) Modifier.shineSweep() else Modifier) { HexBadge(p.glyph, color, 44.dp) }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(p.name, style = MaterialTheme.typography.titleMedium, color = Forge.Text)
                                Text(
                                    if (next != null) "Next: ${next.title}" else "Path complete",
                                    style = MaterialTheme.typography.labelSmall, color = Forge.Muted, maxLines = 1,
                                )
                            }
                            Text("$done/${p.steps.size}", style = MaterialTheme.typography.labelLarge, color = color)
                        }
                        Spacer(Modifier.height(10.dp))
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = { done / p.steps.size.coerceAtLeast(1).toFloat() },
                            modifier = Modifier.fillMaxWidth().height(3.dp),
                            color = color, trackColor = Forge.Line, drawStopIndicator = {},
                        )
                    }
                }
            }
            if (codex.paths.size > 5) item(key = "paths-more") {
                MoreToggle(showAllPaths, codex.paths.size - 4, "paths") { showAllPaths = !showAllPaths }
            }
            item {
                Column(Modifier.padding(start = 20.dp, top = 22.dp, bottom = 8.dp)) {
                    SectionTitle("Disciplines", "Choose a craft")
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(codex.disciplines) { d ->
                        val color = Color(d.accent)
                        val count = codex.techniquesFor(d.id).size
                        val done = codex.techniquesFor(d.id).count { it.id in mastered }
                        Plate(Modifier.width(168.dp), accent = color, onClick = { nav.discipline(d.id) }) {
                            HexBadge(d.glyph, color)
                            Spacer(Modifier.height(10.dp))
                            // two lines, so "Filigree & Granulation" fits the card instead of being cut off
                            Text(d.name, style = MaterialTheme.typography.titleMedium, color = Forge.Text, maxLines = 2, minLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            Text("$done / $count learned", style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                        }
                    }
                }
            }
            if (featured != null) {
                item {
                    Column(Modifier.padding(start = 20.dp, top = 22.dp, bottom = 8.dp)) {
                        SectionTitle("Today at the bench", "Daily technique", accent = Forge.Gold)
                    }
                    TechniqueRow(featured, nav, Modifier.padding(horizontal = 16.dp))
                }
            }
            val markedList = marked.mapNotNull { codex.technique(it) }
            if (markedList.isNotEmpty()) {
                item {
                    Column(Modifier.padding(start = 20.dp, top = 22.dp, bottom = 8.dp)) {
                        SectionTitle("Marked to study", "Your queue", accent = Forge.Rose)
                    }
                }
                items(if (showAllMarked) markedList else markedList.take(3), key = { "marked-" + it.id }) { t ->
                    TechniqueRow(t, nav, Modifier.padding(horizontal = 16.dp, vertical = 5.dp))
                }
                if (markedList.size > 3) item(key = "marked-more") {
                    MoreToggle(showAllMarked, markedList.size - 3, "marked") { showAllMarked = !showAllMarked }
                }
            }
            item { com.telchar.codex.ui.components.BenchFeelSettings(Modifier.padding(horizontal = 16.dp, vertical = 18.dp)) }
        }
    }
}

@Composable
fun TechniqueRow(t: com.telchar.codex.data.Technique, nav: Nav, modifier: Modifier = Modifier) {
    val codex = LocalCodex.current
    val progress = LocalProgress.current
    val mastered by progress.mastered
    val d = codex.discipline(t.discipline)
    val color = d?.let { Color(it.accent) } ?: Forge.Mithril
    Plate(modifier, accent = color, onClick = { nav.technique(t.id) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text((d?.name ?: "").uppercase(), style = MaterialTheme.typography.labelSmall, color = color)
                Spacer(Modifier.height(2.dp))
                Text(t.title, style = MaterialTheme.typography.titleMedium, color = Forge.Text)
                Spacer(Modifier.height(4.dp))
                Text(t.summary, style = MaterialTheme.typography.bodyMedium, color = Forge.Muted, maxLines = 2)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LevelPips(t.level)
                    Spacer(Modifier.width(10.dp))
                    Text(t.time, style = MaterialTheme.typography.labelSmall, color = Forge.Faint)
                }
            }
            if (t.id in mastered) {
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier
                        .background(Forge.Mithril.copy(alpha = 0.15f), PlateShape)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) { Text("MASTERED", style = MaterialTheme.typography.labelSmall, color = Forge.Mithril) }
            }
        }
    }
}

@Composable
internal fun MasteryRing(ratio: Float, modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 7.dp.toPx()
            val inset = stroke / 2 + 2f
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            drawArc(Forge.Line, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            drawArc(Forge.Ember, -90f, 360f * ratio, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            // tick marks
            for (i in 0 until 24) {
                val a = Math.toRadians(i * 15.0)
                val r1 = size.minDimension / 2f - stroke - 6f
                val r2 = r1 - if (i % 6 == 0) 8f else 4f
                drawLine(
                    Forge.LineHi,
                    Offset(center.x + r1 * Math.cos(a).toFloat(), center.y + r1 * Math.sin(a).toFloat()),
                    Offset(center.x + r2 * Math.cos(a).toFloat(), center.y + r2 * Math.sin(a).toFloat()),
                    strokeWidth = 2f,
                )
            }
        }
        Text("${(ratio * 100).toInt()}%", style = MaterialTheme.typography.titleLarge, color = Forge.Text)
    }
}


/** "Show N more" under a list that is cut short so the page stays scannable. */
@Composable
private fun MoreToggle(open: Boolean, hidden: Int, what: String, toggle: () -> Unit) {
    Text(
        if (open) "Show fewer ▴" else "Show $hidden more $what ▾",
        style = MaterialTheme.typography.labelLarge,
        color = Forge.Mithril,
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .fillMaxWidth()
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = toggle)
            .padding(horizontal = 4.dp, vertical = 12.dp),
    )
}

/** One compact tool card: a name, one big number, a short line and the action. */
@Composable
private fun ToolTile(name: String, big: String, line: String, action: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Plate(modifier, accent = color, onClick = onClick, padding = 12.dp) {
        Text(name.uppercase(), style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        Spacer(Modifier.height(6.dp))
        Text(big, style = MaterialTheme.typography.headlineMedium, color = Forge.Text, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        Text(line, style = MaterialTheme.typography.labelSmall, color = Forge.Muted, maxLines = 3, minLines = 2)
        Spacer(Modifier.height(8.dp))
        // "Diagnose ›" is wider than a third of a small phone in large text, so it may take two lines
        Text(action, style = MaterialTheme.typography.labelLarge, color = color, maxLines = 2)
    }
}

/** Today's spaced-repetition review as a tile: how many cards are due, or how many new ones wait. */
@Composable
private fun RecallTile(nav: Nav, modifier: Modifier) {
    val codex = LocalCodex.current
    val entries by com.telchar.codex.ui.LocalRecall.current.entries
    val studied = studiedTechniques()
    val today = com.telchar.codex.data.RecallStore.epochDay()
    val due = com.telchar.codex.data.Recall.dueCount(entries, today)
    val fresh = remember(studied, entries) {
        studied.mapNotNull(codex::technique).sumOf { t -> com.telchar.codex.data.Recall.cardsFor(t, codex).count { it.id !in entries } }
    }
    val (big, line) = when {
        due > 0 -> "$due" to "card${if (due == 1) "" else "s"} due today"
        fresh > 0 -> "${minOf(fresh, 8)}" to "new cards ready"
        else -> "✓" to "All caught up"
    }
    ToolTile("Recall", big, line, "Review ›", Forge.Mithril, modifier.testTag("recall")) { nav.recall() }
}

private class Move(val why: String, val title: String, val detail: String, val action: String, val color: Color, val fraction: Float?, val go: () -> Unit)

/**
 * The single most useful thing to do now, chosen for you: finish the guide you were halfway
 * through, else clear today's recall cards, else take the next step on a learning path.
 * One clear action at the top beats a page of equal choices when it's hard to get started.
 */
@Composable
private fun NextMove(nav: Nav, featured: com.telchar.codex.data.Technique?) {
    val codex = LocalCodex.current
    val progress = LocalProgress.current
    val mastered by progress.mastered
    val checks by progress.stepChecks
    val recent by com.telchar.codex.ui.LocalJournal.current.recent
    val entries by com.telchar.codex.ui.LocalRecall.current.entries
    val due = com.telchar.codex.data.Recall.dueCount(entries, com.telchar.codex.data.RecallStore.epochDay())

    val halfway = recent.mapNotNull(codex::technique).firstOrNull { t ->
        t.id !in mastered && t.steps.isNotEmpty() && t.steps.indices.any { "${t.id}#$it" in checks } && t.steps.indices.any { "${t.id}#$it" !in checks }
    }
    val pathStep = codex.paths.firstNotNullOfOrNull { p ->
        val done = p.steps.count { it in mastered }
        if (done in 1 until p.steps.size) p.steps.firstOrNull { it !in mastered }?.let(codex::technique)?.let { p to it } else null
    } ?: codex.paths.firstOrNull()?.let { p -> p.steps.firstOrNull { it !in mastered }?.let(codex::technique)?.let { p to it } }

    // Welcome back (fresh-start effect): after 3+ days away, greet and ask for one step only. Never count the gap.
    val log by progress.log
    val away = remember(log) {
        val last = log.filterValues { it.active }.keys.maxOrNull()
        last != null && last != com.telchar.codex.data.today() && runCatching {
            val d = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).parse(last)!!
            (System.currentTimeMillis() - d.time) / 86_400_000L >= 3
        }.getOrDefault(false)
    }

    val picked = when {
        halfway != null -> {
            val done = halfway.steps.indices.count { "${halfway.id}#$it" in checks }
            val color = codex.discipline(halfway.discipline)?.let { Color(it.accent) } ?: Forge.Mithril
            Move("Pick up where you stopped", halfway.title, "Step ${done + 1} of ${halfway.steps.size} is next", "Back to the bench ›", color, done / halfway.steps.size.toFloat()) { nav.bench(halfway.id) }
        }
        due > 0 -> Move("Keep it fresh", "$due recall card${if (due == 1) "" else "s"} due", "About ${maxOf(1, due / 4)} min · short and done", "Start review ›", Forge.Mithril, null) { nav.recall() }
        pathStep != null -> {
            val (p, t) = pathStep
            Move("Next on ${p.name}", t.title, listOf(t.time, levelName(t.level)).filter { it.isNotBlank() }.joinToString(" · "), "Open the guide ›", Color(p.accent), p.steps.count { it in mastered } / p.steps.size.coerceAtLeast(1).toFloat()) { nav.technique(t.id) }
        }
        featured != null -> Move("Today at the bench", featured.title, featured.time, "Open the guide ›", Forge.Gold, null) { nav.technique(featured.id) }
        else -> null
    } ?: return
    val move = if (!away) picked else Move(
        "Welcome back to the bench", picked.title, listOf("One step is plenty today.", picked.detail).filter { it.isNotBlank() }.joinToString(" "),
        picked.action, picked.color, picked.fraction, picked.go,
    )

    Plate(Modifier.padding(horizontal = 16.dp).testTag("next-move"), accent = move.color, onClick = move.go, padding = 18.dp) {
        Eyebrow("Your next move", color = move.color)
        Spacer(Modifier.height(10.dp))
        Text(move.why, style = MaterialTheme.typography.labelMedium, color = if (away) Forge.Gold else Forge.Muted)
        Spacer(Modifier.height(2.dp))
        Text(move.title, style = MaterialTheme.typography.headlineSmall, color = Forge.Text, maxLines = 2)
        if (move.detail.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(move.detail, style = MaterialTheme.typography.bodyMedium, color = Forge.Body)
        }
        move.fraction?.let { f ->
            Spacer(Modifier.height(12.dp))
            androidx.compose.material3.LinearProgressIndicator(
                progress = { f }, modifier = Modifier.fillMaxWidth().height(4.dp),
                color = move.color, trackColor = Forge.Line, drawStopIndicator = {},
            )
        }
        Spacer(Modifier.height(14.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .background(move.color.copy(alpha = 0.16f), com.telchar.codex.ui.components.SmallPlate)
                .border(1.dp, move.color.copy(alpha = 0.7f), com.telchar.codex.ui.components.SmallPlate)
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) { Text(move.action, style = MaterialTheme.typography.labelLarge, color = move.color, fontWeight = FontWeight.SemiBold) }
    }
}
