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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

    ScreenBox {
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Column(
                    Modifier
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Eyebrow("The Smith's Codex", color = Forge.Ember)
                            Spacer(Modifier.height(6.dp))
                            Text("TELCHAR", style = MaterialTheme.typography.displaySmall, color = Forge.Silver, fontWeight = FontWeight.Light)
                        }
                        Box(
                            Modifier
                                .size(46.dp)
                                .border(1.dp, Forge.Line, PlateShape)
                                .clickable { nav.search() },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Outlined.Search, "Search", tint = Forge.Mithril) }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Every technique of metal and stone, from the first hammered gold to today. Learn it at the bench.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Forge.Muted,
                    )
                }
            }
            item {
                Plate(Modifier.padding(horizontal = 16.dp), accent = Forge.Ember) {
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
            item { RecallPlate(nav) }
            item {
                val attempts by com.telchar.codex.ui.LocalPractice.current.attempts
                Plate(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp).testTag("practice-log"), accent = Forge.Silver, onClick = { nav.practiceLog() }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Eyebrow("Practice log", color = Forge.Silver)
                            Spacer(Modifier.height(4.dp))
                            Text(if (attempts.isEmpty()) "Log your first attempt" else "${attempts.size} attempts logged", style = MaterialTheme.typography.titleLarge, color = Forge.Text)
                            Text("Grade your pieces against each guide's checks", style = MaterialTheme.typography.labelMedium, color = Forge.Muted)
                        }
                        Text("Open ›", style = MaterialTheme.typography.labelLarge, color = Forge.Silver)
                    }
                }
            }
            item {
                Plate(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp).testTag("troubles"), accent = Forge.Ember, onClick = { nav.troubleshooter() }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Eyebrow("Troubleshooter", color = Forge.Ember)
                            Spacer(Modifier.height(4.dp))
                            Text("What went wrong?", style = MaterialTheme.typography.titleLarge, color = Forge.Text)
                            Text("${codex.troubles.size} bench problems, causes and fixes", style = MaterialTheme.typography.labelMedium, color = Forge.Muted)
                        }
                        Text("Diagnose ›", style = MaterialTheme.typography.labelLarge, color = Forge.Ember)
                    }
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
            if (codex.paths.isNotEmpty()) {
                item {
                    Column(Modifier.padding(start = 20.dp, top = 22.dp, bottom = 8.dp)) {
                        SectionTitle("Learning paths", "Guided curriculum", accent = Forge.Mithril)
                    }
                }
                items(codex.paths) { p ->
                    val color = Color(p.accent)
                    val done = p.steps.count { it in mastered }
                    val next = p.steps.firstOrNull { it !in mastered }?.let { codex.technique(it) }
                    Plate(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), accent = color, onClick = { nav.path(p.id) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            HexBadge(p.glyph, color, 44.dp)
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
                            Text(d.name, style = MaterialTheme.typography.titleMedium, color = Forge.Text, maxLines = 1)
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
                items(markedList) { t ->
                    TechniqueRow(t, nav, Modifier.padding(horizontal = 16.dp, vertical = 5.dp))
                }
            }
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


/** Today's spaced-repetition review: how many cards are due and how many new ones wait. */
@Composable
private fun RecallPlate(nav: Nav) {
    val codex = LocalCodex.current
    val entries by com.telchar.codex.ui.LocalRecall.current.entries
    val studied = studiedTechniques()
    val today = com.telchar.codex.data.RecallStore.epochDay()
    val due = com.telchar.codex.data.Recall.dueCount(entries, today)
    val fresh = remember(studied, entries) {
        studied.mapNotNull(codex::technique).sumOf { t -> com.telchar.codex.data.Recall.cardsFor(t, codex).count { it.id !in entries } }
    }
    val learned = entries.values.count { it.box >= com.telchar.codex.data.Recall.LEARNED_BOX }
    Plate(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp).testTag("recall"), accent = Forge.Mithril, onClick = { nav.recall() }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Eyebrow("Recall · spaced repetition", color = Forge.Mithril)
                Spacer(Modifier.height(4.dp))
                Text(
                    when {
                        due > 0 -> "$due card${if (due == 1) "" else "s"} due"
                        fresh > 0 -> "${minOf(fresh, 8)} new cards ready"
                        else -> "All caught up"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = Forge.Text,
                )
                Text(
                    "${entries.size} in your deck · $learned held long-term",
                    style = MaterialTheme.typography.labelMedium,
                    color = Forge.Muted,
                )
            }
            Text("Review ›", style = MaterialTheme.typography.labelLarge, color = Forge.Mithril)
        }
    }
}
