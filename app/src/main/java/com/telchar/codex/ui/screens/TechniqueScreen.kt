package com.telchar.codex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.telchar.codex.ui.LocalCodex
import com.telchar.codex.ui.LocalProgress
import com.telchar.codex.ui.Nav
import com.telchar.codex.ui.components.Bullet
import com.telchar.codex.ui.components.Eyebrow
import com.telchar.codex.ui.components.FigureView
import com.telchar.codex.ui.components.HeatScale
import com.telchar.codex.ui.components.Header
import com.telchar.codex.ui.components.LevelPips
import com.telchar.codex.ui.components.Plate
import com.telchar.codex.ui.components.PlateShape
import com.telchar.codex.ui.components.ScreenBox
import com.telchar.codex.ui.components.SmallPlate
import com.telchar.codex.ui.components.TagRow
import com.telchar.codex.ui.components.levelName
import com.telchar.codex.ui.theme.Forge
import com.telchar.codex.ui.theme.Mono

@Composable
fun TechniqueScreen(nav: Nav, id: String) {
    val codex = LocalCodex.current
    val progress = LocalProgress.current
    val t = codex.technique(id) ?: return
    val d = codex.discipline(t.discipline)
    val color = d?.let { Color(it.accent) } ?: Forge.Mithril
    val mastered by progress.mastered
    val marked by progress.marked
    val checks by progress.stepChecks
    val doneSteps = t.steps.indices.count { "${t.id}#$it" in checks }
    val journal = com.telchar.codex.ui.LocalJournal.current
    androidx.compose.runtime.LaunchedEffect(t.id) { journal.viewed(t.id); progress.opened(t.discipline) }

    ScreenBox {
        LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
            item {
                Header(t.title, d?.name ?: "Technique", accent = color, onBack = { nav.back() }) {
                    val shareCtx = androidx.compose.ui.platform.LocalContext.current
                    IconButton(onClick = {
                        val text = buildString {
                            appendLine(t.title); appendLine(t.summary); appendLine()
                            if (t.specs.isNotEmpty()) { t.specs.forEach { appendLine("${it.key}: ${it.value}") }; appendLine() }
                            t.steps.forEachIndexed { i, st -> appendLine("${i + 1}. ${st.title}: ${st.detail}") }
                            appendLine(); append("From Telchar, the Smith's Codex")
                        }
                        shareCtx.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_SUBJECT, t.title).putExtra(android.content.Intent.EXTRA_TEXT, text), "Share ${t.title}"))
                    }) { Icon(androidx.compose.material.icons.Icons.Outlined.Share, "Share", tint = Forge.Muted) }
                    IconButton(onClick = { progress.toggleMarked(t.id) }) {
                        Icon(
                            if (t.id in marked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            "Mark to study",
                            tint = if (t.id in marked) Forge.Rose else Forge.Muted,
                        )
                    }
                    IconButton(onClick = { progress.toggleMastered(t.id) }) {
                        Icon(
                            if (t.id in mastered) Icons.Filled.Verified else Icons.Outlined.Verified,
                            "Mastered",
                            tint = if (t.id in mastered) Forge.Mithril else Forge.Muted,
                        )
                    }
                }
            }
            item {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LevelPips(t.level)
                        Spacer(Modifier.width(10.dp))
                        Text(levelName(t.level).uppercase(), style = MaterialTheme.typography.labelSmall, color = Forge.Ember)
                        Spacer(Modifier.width(12.dp))
                        if (t.time.isNotBlank()) Text("⏱ ${t.time}", style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(t.summary, style = MaterialTheme.typography.bodyLarge, color = Forge.Text)
                }
            }
            item {
                val ch = LocalProgress.current.challenge.value?.takeIf { it.id == t.id && it.until > System.currentTimeMillis() }
                if (ch != null) {
                    com.telchar.codex.ui.components.SystemWindow("Challenge · 20 minutes", Modifier.padding(horizontal = 16.dp, vertical = 10.dp), accent = Forge.Gold) {
                        Text(ch.text, style = MaterialTheme.typography.bodyLarge, color = Forge.Text)
                        Spacer(Modifier.height(8.dp))
                        com.telchar.codex.ui.components.Tag("⏱ Start 20 min", Forge.Gold) { com.telchar.codex.ui.components.ForgeTimer.start(20) }
                    }
                } else {
                    com.telchar.codex.ui.components.SystemWindow("Just do this", Modifier.padding(horizontal = 16.dp, vertical = 10.dp), accent = Forge.Ember) {
                        Text(com.telchar.codex.data.Forge.firstStep(t), style = MaterialTheme.typography.bodyLarge, color = Forge.Text)
                        Spacer(Modifier.height(8.dp))
                        com.telchar.codex.ui.components.TimerChips()
                    }
                }
            }
            val stepFigs = t.steps.map { it.figure }.toSet()
            val freeFigs = t.figures.filterIndexed { i, _ -> i !in stepFigs }
            if (freeFigs.isNotEmpty()) {
                item { Section("Visual guide", color) }
                freeFigs.forEachIndexed { i, f ->
                    item(key = "fig$i") { FigureView(f, Modifier.padding(horizontal = 16.dp, vertical = 6.dp), playable = true) }
                }
            }
            if (t.heat.isNotEmpty()) {
                item {
                    Section("Heat map", color)
                    HeatScale(t.heat, Modifier.padding(horizontal = 16.dp))
                }
            }
            if (t.specs.isNotEmpty()) {
                item {
                    Section("Specifications", color)
                    Column(
                        Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        t.specs.chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                pair.forEach { s ->
                                    Column(
                                        Modifier
                                            .weight(1f)
                                            .border(1.dp, Forge.Line, SmallPlate)
                                            .background(Forge.Panel, SmallPlate)
                                            .padding(10.dp),
                                    ) {
                                        Text(s.key.uppercase(), style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                                        Spacer(Modifier.height(3.dp))
                                        Text(s.value, style = MaterialTheme.typography.bodyMedium, color = color, fontFamily = Mono)
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
            val before = t.prereqs.mapNotNull { codex.technique(it) }
            if (before.isNotEmpty()) {
                item { Section("Learn these first", color) }
                before.forEach { r ->
                    item(key = "pre-${r.id}") { TechniqueRow(r, nav, Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) }
                }
            }
            codex.tree?.let { tree ->
                val left = tree.route(listOf(t.id)).count { it !in mastered }
                item(key = "goal") {
                    Row(
                        Modifier
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .border(1.dp, Forge.Gold.copy(alpha = 0.6f), SmallPlate)
                            .clickable { progress.setGoal(listOf(t.id)); nav.tab("tree") }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("★", color = Forge.Gold, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            if (left == 0) "Mastered, along with everything it builds on" else "Set as goal: $left skill${if (left > 1) "s" else ""} to get here",
                            style = MaterialTheme.typography.labelLarge, color = Forge.Gold,
                        )
                    }
                }
            }
            if (t.tools.isNotEmpty()) {
                item {
                    Section("Tools", color)
                    Box(Modifier.padding(horizontal = 16.dp)) { TagRow(t.tools, Forge.Silver) }
                }
            }
            if (t.materials.isNotEmpty()) {
                item {
                    Section("Materials", color)
                    Box(Modifier.padding(horizontal = 16.dp)) { TagRow(t.materials, Forge.Gold) }
                }
            }
            if (t.steps.isNotEmpty()) {
                item {
                    Row(
                        Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Eyebrow("Bench procedure", color = color, modifier = Modifier.weight(1f))
                        Text("Drill ›", style = MaterialTheme.typography.labelLarge, color = color, modifier = Modifier.clickable { nav.recall(t.id) }.padding(end = 14.dp))
                        Text("Bench mode ›", style = MaterialTheme.typography.labelLarge, color = color, modifier = Modifier.clickable { nav.bench(t.id) }.padding(end = 14.dp))
                        Text(
                            "$doneSteps/${t.steps.size}" + if (doneSteps > 0) "  ↺" else "",
                            style = MaterialTheme.typography.labelMedium,
                            color = Forge.Muted,
                            modifier = Modifier.clickable { progress.resetSteps(t.id) },
                        )
                    }
                }
                itemsIndexed(t.steps) { i, s ->
                    val done = "${t.id}#$i" in checks
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .border(1.dp, if (done) color.copy(alpha = 0.6f) else Forge.Line, PlateShape)
                            .background(if (done) color.copy(alpha = 0.06f) else Forge.Panel, PlateShape)
                            .clickable { progress.toggleStep(t.id, i) }
                            .padding(14.dp),
                    ) {
                        Box(
                            Modifier
                                .size(30.dp)
                                .border(1.dp, color, SmallPlate)
                                .background(if (done) color else Color.Transparent, SmallPlate),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                if (done) "✓" else "%02d".format(i + 1),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (done) Forge.Void else color,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                s.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = Forge.Text,
                                textDecoration = if (done) TextDecoration.LineThrough else null,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(s.detail, style = MaterialTheme.typography.bodyMedium, color = Forge.Text.copy(alpha = 0.78f))
                            t.figures.getOrNull(s.figure)?.let { fig ->
                                Spacer(Modifier.height(10.dp))
                                FigureView(fig, playable = true)
                            }
                        }
                    }
                }
            }
            if (t.practice.isNotEmpty()) item { Callout("Practice exercises", t.practice, Forge.Mithril, "▸") }
            if (t.checks.isNotEmpty()) item { Callout("Check your work", t.checks, Forge.Silver, "✓") }
            item(key = "words") { WordsInGuide(t, nav, color, Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) }
            item(key = "design") { DesignEntry(nav, t, color, Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) }
            item(key = "practice") { PracticeEntry(nav, t, color, Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) }
            if (t.pitfalls.isNotEmpty()) item { Callout("Common failures", t.pitfalls, Forge.Ember, "✕") }
            val problems = codex.troublesFor(t.id)
            if (problems.isNotEmpty()) item(key = "troubles") {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Eyebrow("If it goes wrong", Forge.Ember, Modifier.padding(start = 4.dp, bottom = 6.dp))
                    problems.forEach { tr ->
                        Text(
                            "▸ ${tr.symptom}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Forge.Ember,
                            modifier = Modifier.fillMaxWidth().clickable { nav.trouble(tr.id) }.padding(horizontal = 4.dp, vertical = 6.dp),
                        )
                    }
                }
            }
            if (t.tips.isNotEmpty()) item { Callout("Master's notes", t.tips, Forge.Gold, "✦") }
            if (t.safety.isNotEmpty()) item { Callout("Safety", t.safety, Forge.Rose, "!") }
            item(key = "watch") {
                val ctx = androidx.compose.ui.platform.LocalContext.current
                fun open(url: String) = runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
                Section("Watch", color)
                Column(Modifier.padding(horizontal = 16.dp)) {
                    t.videos.forEach { v ->
                        Row(Modifier.fillMaxWidth().clickable { open(v.url) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("▶", color = Forge.Ember, modifier = Modifier.width(26.dp))
                            Column(Modifier.weight(1f)) {
                                Text(v.title, style = MaterialTheme.typography.bodyLarge, color = Forge.Text)
                                if (v.by.isNotBlank()) Text(v.by, style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                            }
                        }
                    }
                    val q = t.videoQuery.ifBlank { "${t.title} jewellery tutorial" }
                    Row(Modifier.fillMaxWidth().clickable { open("https://www.youtube.com/results?search_query=" + android.net.Uri.encode(q)) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("⌕", color = Forge.Mithril, modifier = Modifier.width(26.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Search YouTube: \"$q\"", style = MaterialTheme.typography.bodyLarge, color = Forge.Text)
                            Text("Opens a search, so you always get current videos", style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                        }
                    }
                }
            }
            item(key = "photos") {
                Section("My photos", color)
                com.telchar.codex.ui.components.MyPhotos(t.id, color, Modifier.padding(horizontal = 16.dp))
            }
            val eras = t.eras.mapNotNull { codex.era(it) }
            if (eras.isNotEmpty()) {
                item {
                    Section("Seen in the ages", color)
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        TagRow(eras.map { it.name }, Forge.Gold) { name -> eras.firstOrNull { it.name == name }?.let { nav.era(it.id) } }
                    }
                }
            }
            val related = t.related.mapNotNull { codex.technique(it) }
            if (related.isNotEmpty()) {
                item { Section("Related techniques", color) }
                related.forEach { r ->
                    item(key = "rel-${r.id}") { TechniqueRow(r, nav, Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) }
                }
            }
            // techniques that point here, so you can find what builds on this one
            val builds = codex.techniques.filter { o -> t.id in o.related && o.id !in t.related && o.id != t.id }
            if (builds.isNotEmpty()) {
                item { Section("Builds on this", color) }
                builds.forEach { r ->
                    item(key = "back-${r.id}") { TechniqueRow(r, nav, Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) }
                }
            }
            val paths = codex.paths.filter { t.id in it.steps }
            if (paths.isNotEmpty()) {
                item {
                    Section("On these learning paths", color)
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        TagRow(paths.map { it.name }, Forge.Mithril) { name -> paths.firstOrNull { it.name == name }?.let { nav.path(it.id) } }
                    }
                }
            }
            val siblings = codex.techniquesFor(t.discipline)
            val at = siblings.indexOfFirst { it.id == t.id }
            if (at >= 0 && siblings.size > 1) {
                item(key = "prevnext") {
                    Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                        siblings.getOrNull(at - 1)?.let { p ->
                            Plate(Modifier.weight(1f), accent = Forge.Silver, onClick = { nav.technique(p.id) }) {
                                Text("‹ Previous", style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                                Text(p.title, style = MaterialTheme.typography.titleSmall, color = Forge.Text, maxLines = 2)
                            }
                        } ?: Spacer(Modifier.weight(1f))
                        siblings.getOrNull(at + 1)?.let { n ->
                            Plate(Modifier.weight(1f), accent = color, onClick = { nav.technique(n.id) }) {
                                Text("Next ›", style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                                Text(n.title, style = MaterialTheme.typography.titleSmall, color = Forge.Text, maxLines = 2)
                            }
                        } ?: Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, color: Color) {
    Eyebrow(title, color = color, modifier = Modifier.padding(start = 20.dp, top = 24.dp, bottom = 10.dp))
}

@Composable
private fun Callout(title: String, items: List<String>, color: Color, mark: String) {
    Column(Modifier.padding(top = 20.dp)) {
        Plate(Modifier.padding(horizontal = 16.dp), accent = color) {
            Eyebrow(title, color = color)
            Spacer(Modifier.height(8.dp))
            items.forEach { Bullet(it, color, mark) }
        }
    }
}

/** The smith's own notes on a technique, saved as they type, and a shortcut to log a piece made with it. */
