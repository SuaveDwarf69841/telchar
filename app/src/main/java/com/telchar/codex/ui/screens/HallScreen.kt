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
    val days by journal.days
    val pieces by journal.pieces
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
                        "Every technique of metal and stone, from the first hammered gold to modern CAD. Learn it, make it, log it.",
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
                                "${marked.size} marked to study · ${codex.eras.size} ages · ${codex.tables.size} tables",
                                style = MaterialTheme.typography.labelMedium,
                                color = Forge.Muted,
                            )
                        }
                    }
                }
            }
            item {
                val orders by journal.orders
                val today = LocalDate.now()
                val late = orders.filter { o -> o.status < com.telchar.codex.data.Orders.DONE && (com.telchar.codex.data.Orders.daysLeft(o, today) ?: 1) < 0 }
                val soon = com.telchar.codex.data.Orders.dueWithin(orders, 3, today) - late.toSet()
                if (late.isNotEmpty() || soon.isNotEmpty()) {
                    Plate(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp), accent = Forge.Rose, onClick = { nav.orders() }) {
                        com.telchar.codex.ui.components.Eyebrow("Needs attention", Forge.Rose)
                        Spacer(Modifier.height(6.dp))
                        late.take(3).forEach { Text("${it.piece.ifBlank { "Commission" }} for ${it.client.ifBlank { "a client" }}: ${com.telchar.codex.data.Orders.dueLabel(it, today)}", style = MaterialTheme.typography.bodyMedium, color = Forge.Rose) }
                        soon.take(3).forEach { Text("${it.piece.ifBlank { "Commission" }} for ${it.client.ifBlank { "a client" }}: ${com.telchar.codex.data.Orders.dueLabel(it, today)}", style = MaterialTheme.typography.bodyMedium, color = Forge.Text) }
                    }
                }
            }
            item {
                Column(Modifier.padding(start = 20.dp, top = 22.dp, bottom = 8.dp)) {
                    SectionTitle("The workshop", if (days.isNotEmpty()) "${journal.streak()} day streak · ${days.size} days at the bench" else "Practise, time and log your work", accent = Forge.Gold)
                }
                LazyRow(Modifier.testTag("workshop"), contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Plate(Modifier.width(168.dp), accent = Forge.Mithril, onClick = { nav.quiz() }) {
                            HexBadge("Q", Forge.Mithril)
                            Spacer(Modifier.height(10.dp))
                            Text("Bench Trials", style = MaterialTheme.typography.titleMedium, color = Forge.Text, maxLines = 1)
                            Text("Quiz on the figures", style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                        }
                    }
                    item {
                        Plate(Modifier.width(168.dp), accent = Forge.Gold, onClick = { nav.journal() }) {
                            HexBadge("J", Forge.Gold)
                            Spacer(Modifier.height(10.dp))
                            Text("Bench Journal", style = MaterialTheme.typography.titleMedium, color = Forge.Text, maxLines = 1)
                            Text(if (pieces.isEmpty()) "Log what you make" else "${pieces.size} pieces logged", style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                        }
                    }
                    item {
                        Plate(Modifier.width(168.dp), accent = Forge.Ember, onClick = { nav.timers() }) {
                            HexBadge("T", Forge.Ember)
                            Spacer(Modifier.height(10.dp))
                            Text("Bench Timers", style = MaterialTheme.typography.titleMedium, color = Forge.Text, maxLines = 1)
                            Text(com.telchar.codex.ui.screens.RunningTimers.list.size.let { if (it > 0) "$it running" else "Pickle, kiln, patina" }, style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                        }
                    }
                    item {
                        val orders by journal.orders
                        val week = com.telchar.codex.data.Orders.dueWithin(orders, 7, LocalDate.now()).size
                        val open = com.telchar.codex.data.Orders.open(orders).size
                        Plate(Modifier.width(168.dp), accent = Forge.Gold, onClick = { nav.orders() }) {
                            HexBadge("C", Forge.Gold)
                            Spacer(Modifier.height(10.dp))
                            Text("Commissions", style = MaterialTheme.typography.titleMedium, color = Forge.Text, maxLines = 1)
                            Text(if (open == 0) "Work for clients" else if (week > 0) "$week due this week" else "$open open", style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                        }
                    }
                    item {
                        val stock by journal.stock
                        val low = com.telchar.codex.data.Stock.shopping(stock).size
                        Plate(Modifier.width(168.dp), accent = Forge.Silver, onClick = { nav.stock() }) {
                            HexBadge("S", Forge.Silver)
                            Spacer(Modifier.height(10.dp))
                            Text("Bench Stock", style = MaterialTheme.typography.titleMedium, color = Forge.Text, maxLines = 1)
                            Text(if (stock.isEmpty()) "Tools and supplies" else if (low > 0) "$low to buy" else "${stock.size} items, all stocked", style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                        }
                    }
                    item {
                        val cards by journal.cards
                        val due = codex.glossary.count { com.telchar.codex.data.Leitner.due(cards[it.term], LocalDate.now().toEpochDay()) }
                        Plate(Modifier.width(168.dp), accent = Forge.Rose, onClick = { nav.flashcards() }) {
                            HexBadge("F", Forge.Rose)
                            Spacer(Modifier.height(10.dp))
                            Text("Flashcards", style = MaterialTheme.typography.titleMedium, color = Forge.Text, maxLines = 1)
                            Text(if (due > 0) "$due words due" else "All caught up", style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                        }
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
private fun MasteryRing(ratio: Float, modifier: Modifier) {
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

