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
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.statusBarsPadding
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.selection.toggleable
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

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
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

    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    // Focus mode strips a guide down to what you need at the bench: tools, steps and safety
    var focus by androidx.compose.runtime.saveable.rememberSaveable(t.id) { androidx.compose.runtime.mutableStateOf(false) }
    val readMins = remember(t.id) {
        com.telchar.codex.data.Comfort.readMinutes(com.telchar.codex.data.Comfort.wordCount(
            listOf(t.summary) + t.steps.flatMap { listOf(it.title, it.detail) } + t.tips + t.pitfalls + t.safety + t.practice + t.checks,
        ))
    }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    // where each outline entry sits in the list, filled in as the list is built below
    val anchors = remember(t.id) { mutableMapOf<String, Int>() }

    ScreenBox {
        LazyColumn(state = list, contentPadding = PaddingValues(bottom = 32.dp)) {
            var n = 0
            fun one(key: Any? = null, content: @Composable androidx.compose.foundation.lazy.LazyItemScope.() -> Unit) { item(key) { content() }; n++ }
            fun anchor(name: String) { anchors[name] = n }
            one {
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
            one {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    // wraps onto a second line on a narrow phone instead of squeezing the last item
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LevelPips(t.level)
                            Spacer(Modifier.width(10.dp))
                            Text(levelName(t.level).uppercase(), style = MaterialTheme.typography.labelSmall, color = Forge.Ember)
                        }
                        if (t.time.isNotBlank()) Text("⏱ ${t.time}", style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                        // how long the reading takes, as against the bench time: helps decide "now, or later?"
                        Text("◷ ${readMins} min read", style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(t.summary, style = MaterialTheme.typography.bodyLarge, color = Forge.Text)
                    if (t.steps.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            com.telchar.codex.ui.components.Tag(if (focus) "◉ Focus on · show everything" else "◎ Focus mode", if (focus) color else Forge.Muted) { focus = !focus }
                            if (focus) {
                                Spacer(Modifier.width(10.dp))
                                Text("Tools, steps and safety only", style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                            }
                        }
                    }
                }
            }
            if (!focus) {
            one(key = "outline") {
                // the page's outline up front: jump straight to the part you need instead of scrolling through all of it
                val entries = listOf("Photos", "Steps", "Specs", "Tools", "Failures", "Safety", "Watch", "Related").filter { it in anchors }
                if (entries.size > 1) androidx.compose.foundation.lazy.LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 14.dp),
                ) {
                    items(entries.size) { k ->
                        val name = entries[k]
                        com.telchar.codex.ui.components.Tag(if (name == "Steps" && t.steps.isNotEmpty()) "Steps $doneSteps/${t.steps.size}" else name, if (name == "Safety") Forge.Rose else color) {
                            anchors[name]?.let { at -> scope.launch { list.animateScrollToItem(at) } }
                        }
                    }
                }
            }
            one {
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
            if (t.why.isNotBlank()) one(key = "why") { Callout("Why it works", listOf(t.why), Forge.Mithril, "◆") }
            if (t.photos.isNotEmpty()) {
                anchor("Photos")
                one("benchphotos") {
                    Section("At the bench: real photos", color)
                    com.telchar.codex.ui.components.BenchPhotos(t.photos, color)
                }
            }
            val stepFigs = t.steps.map { it.figure }.toSet() + t.pitfallFigures
            val freeFigs = t.figures.filterIndexed { i, _ -> i !in stepFigs }
            if (freeFigs.isNotEmpty()) {
                one { Section("Visual guide", color) }
                freeFigs.forEachIndexed { i, f ->
                    one("fig$i") { FigureView(f, Modifier.padding(horizontal = 16.dp, vertical = 6.dp), playable = true) }
                }
            }
            if (t.heat.isNotEmpty()) {
                one {
                    Section("Heat map", color)
                    HeatScale(t.heat, Modifier.padding(horizontal = 16.dp))
                }
            }
            if (t.specs.isNotEmpty()) {
                anchor("Specs")
                one {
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
                one { Section("Learn these first", color) }
                before.forEach { r ->
                    one("pre-${r.id}") { TechniqueRow(r, nav, Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) }
                }
            }
            codex.tree?.let { tree ->
                val left = tree.route(listOf(t.id)).count { it !in mastered }
                one("goal") {
                    Row(
                        Modifier
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .border(1.dp, Forge.Gold.copy(alpha = 0.6f), SmallPlate)
                            .clip(SmallPlate)
                            .clickable(role = androidx.compose.ui.semantics.Role.Button) { progress.setGoal(listOf(t.id)); nav.tab("tree") }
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
            } // focus
            if (t.tools.isNotEmpty() || t.materials.isNotEmpty()) anchor("Tools")
            if (t.tools.isNotEmpty()) {
                one {
                    Section("Tools", color)
                    Box(Modifier.padding(horizontal = 16.dp)) { TagRow(t.tools, Forge.Silver) }
                }
            }
            if (t.materials.isNotEmpty()) {
                one {
                    Section("Materials", color)
                    Box(Modifier.padding(horizontal = 16.dp)) { TagRow(t.materials, Forge.Gold) }
                }
            }
            if (t.steps.isNotEmpty()) {
                anchor("Steps")
                one("steps-head") {
                    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp)) {
                        Row(Modifier.padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Eyebrow("Bench procedure", color = color, modifier = Modifier.weight(1f))
                            Text(
                                "$doneSteps of ${t.steps.size} done" + if (doneSteps > 0) "  ↺" else "",
                                style = MaterialTheme.typography.labelMedium,
                                color = Forge.Muted,
                                modifier = Modifier
                                    .clickable(enabled = doneSteps > 0, role = androidx.compose.ui.semantics.Role.Button, onClickLabel = "Clear ticks") { progress.resetSteps(t.id) }
                                    .padding(vertical = 14.dp, horizontal = 8.dp),
                            )
                        }
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = { doneSteps / t.steps.size.toFloat() },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).height(3.dp),
                            color = color, trackColor = Forge.Line, drawStopIndicator = {},
                        )
                        // one big obvious way in, and a quieter way to test yourself
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                Modifier
                                    .weight(2f)
                                    .background(color.copy(alpha = 0.16f), SmallPlate)
                                    .border(1.dp, color.copy(alpha = 0.75f), SmallPlate)
                                    .clip(SmallPlate)
                                    .clickable(role = androidx.compose.ui.semantics.Role.Button) { nav.bench(t.id) }
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) { Text(if (doneSteps in 1 until t.steps.size) "Resume · Bench mode ›" else "Bench mode ›", style = MaterialTheme.typography.labelLarge, color = color, fontWeight = FontWeight.SemiBold) }
                            Box(
                                Modifier
                                    .weight(1f)
                                    .border(1.dp, Forge.Line, SmallPlate)
                                    .clip(SmallPlate)
                                    .clickable(role = androidx.compose.ui.semantics.Role.Button) { nav.recall(t.id) }
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) { Text("Drill ›", style = MaterialTheme.typography.labelLarge, color = Forge.Muted) }
                        }
                    }
                }
                itemsIndexed(t.steps, key = { i, _ -> "step$i" }) { i, s ->
                    val done = "${t.id}#$i" in checks
                    // the first unticked step is "now": lit up so your eye lands on it after looking away
                    val now = !done && t.steps.indices.firstOrNull { "${t.id}#$it" !in checks } == i
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .border(if (now) 1.5.dp else 1.dp, when { now -> color; done -> color.copy(alpha = 0.35f); else -> Forge.Line }, PlateShape)
                            .background(when { now -> color.copy(alpha = 0.10f); done -> Forge.Deep; else -> Forge.Panel }, PlateShape)
                            .clip(PlateShape)
                            // a real checkbox to TalkBack: it reads "ticked" or "not ticked", not just the step text
                            .toggleable(value = done, role = androidx.compose.ui.semantics.Role.Checkbox) {
                                if (!done) com.telchar.codex.ui.components.buzz(ctx, long = false)
                                progress.toggleStep(t.id, i)
                            }
                            .padding(14.dp),
                    ) {
                        // the step number in a small lit hex; a ticked step's hex is filled bright
                        val hex = androidx.compose.foundation.shape.GenericShape { sz, _ ->
                            moveTo(sz.width / 2, 0f); lineTo(sz.width, sz.height * .25f); lineTo(sz.width, sz.height * .75f)
                            lineTo(sz.width / 2, sz.height); lineTo(0f, sz.height * .75f); lineTo(0f, sz.height * .25f); close()
                        }
                        Box(
                            Modifier
                                .size(32.dp, 36.dp)
                                .background(
                                    if (done) androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color.White, color))
                                    else androidx.compose.ui.graphics.Brush.linearGradient(listOf(color.copy(alpha = 0.3f), color.copy(alpha = 0.08f))),
                                    hex,
                                ),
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
                            if (now) Text("NOW", style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold)
                            Text(
                                s.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (done) Forge.Muted else Forge.Text,
                                textDecoration = if (done) TextDecoration.LineThrough else null,
                            )
                            // a ticked step folds to its title, so what's left to do stays in view
                            if (!done) {
                                Spacer(Modifier.height(4.dp))
                                Text(s.detail, style = MaterialTheme.typography.bodyMedium, color = Forge.Body)
                                t.figures.getOrNull(s.figure)?.let { fig ->
                                    Spacer(Modifier.height(10.dp))
                                    FigureView(fig, playable = true)
                                }
                            }
                        }
                    }
                }
            }
            n += t.steps.size
            if (!focus) {
            if (t.practice.isNotEmpty()) one { Callout("Practice exercises", t.practice, Forge.Mithril, "▸") }
            if (t.checks.isNotEmpty()) one { Callout("Check your work", t.checks, Forge.Silver, "✓") }
            one("words") { WordsInGuide(t, nav, color, Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) }
            one("practice") { PracticeEntry(nav, t, color, Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) }
            if (t.pitfalls.isNotEmpty()) anchor("Failures")
            if (t.pitfalls.isNotEmpty()) one { Callout("Common failures", t.pitfalls, Forge.Ember, "✕") }
            t.pitfallFigures.mapNotNull { t.figures.getOrNull(it) }.forEachIndexed { i, f ->
                one("pf$i") { FigureView(f, Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) }
            }
            val problems = codex.troublesFor(t.id)
            if (problems.isNotEmpty()) one("troubles") {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Eyebrow("If it goes wrong", Forge.Ember, Modifier.padding(start = 4.dp, bottom = 6.dp))
                    problems.forEach { tr ->
                        Text(
                            "▸ ${tr.symptom}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Forge.Ember,
                            modifier = Modifier.fillMaxWidth().clickable(role = androidx.compose.ui.semantics.Role.Button) { nav.trouble(tr.id) }.padding(horizontal = 4.dp, vertical = 10.dp),
                        )
                    }
                }
            }
            val fixes = codex.fixes.filter { t.id in it.ids }
            if (fixes.isNotEmpty()) one("fixes") {
                Section("Fix it", Forge.Rose)
                Column(Modifier.padding(horizontal = 16.dp)) {
                    fixes.forEach { f ->
                        Plate(Modifier.padding(vertical = 4.dp), accent = Forge.Rose, onClick = { nav.fix() }, padding = 14.dp) {
                            Text(f.symptom, style = MaterialTheme.typography.titleSmall, color = Forge.Text)
                            Text(f.fix, style = MaterialTheme.typography.bodySmall, color = Forge.Muted)
                        }
                    }
                }
            }
            if (t.tips.isNotEmpty()) one { Callout("Master's notes", t.tips, Forge.Gold, "✦") }
            if (t.variations.isNotEmpty()) one("variations") { Callout("Variations", t.variations, Forge.Silver, "≈") }
            } // focus
            if (t.safety.isNotEmpty()) anchor("Safety")
            if (t.safety.isNotEmpty()) one { Callout("Safety", t.safety, Forge.Rose, "!") }
            if (!focus) {
            anchor("Watch")
            one("watch") {
                val ctx = androidx.compose.ui.platform.LocalContext.current
                fun open(url: String) = runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
                com.telchar.codex.ui.components.Foldable("Watch", t.videos.size + 1, color) {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    t.videos.forEach { v ->
                        Row(Modifier.fillMaxWidth().clickable(role = androidx.compose.ui.semantics.Role.Button) { open(v.url) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("▶", color = Forge.Ember, modifier = Modifier.width(26.dp))
                            Column(Modifier.weight(1f)) {
                                Text(v.title, style = MaterialTheme.typography.bodyLarge, color = Forge.Text)
                                if (v.by.isNotBlank()) Text(v.by, style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                            }
                        }
                    }
                    val q = t.videoQuery.ifBlank { "${t.title} jewellery tutorial" }
                    Row(Modifier.fillMaxWidth().clickable(role = androidx.compose.ui.semantics.Role.Button) { open("https://www.youtube.com/results?search_query=" + android.net.Uri.encode(q)) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("⌕", color = Forge.Mithril, modifier = Modifier.width(26.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Search YouTube: \"$q\"", style = MaterialTheme.typography.bodyLarge, color = Forge.Text)
                            Text("Opens a search, so you always get current videos", style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                        }
                    }
                }
                }
            }
            one("photos") {
                Section("My photos", color)
                com.telchar.codex.ui.components.MyPhotos(t.id, color, Modifier.padding(horizontal = 16.dp))
            }
            val eras = t.eras.mapNotNull { codex.era(it) }
            if (eras.isNotEmpty()) {
                one {
                    Section("Seen in the ages", color)
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        TagRow(eras.map { it.name }, Forge.Gold) { name -> eras.firstOrNull { it.name == name }?.let { nav.era(it.id) } }
                    }
                }
            }
            val related = t.related.mapNotNull { codex.technique(it) }
            // techniques that point here, so you can find what builds on this one
            val builds = codex.techniques.filter { o -> t.id in o.related && o.id !in t.related && o.id != t.id }
            if (related.isNotEmpty() || builds.isNotEmpty()) anchor("Related")
            if (related.isNotEmpty()) one("related") {
                com.telchar.codex.ui.components.Foldable("Related techniques", related.size, color) {
                    related.forEach { r -> TechniqueRow(r, nav, Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) }
                }
            }
            if (builds.isNotEmpty()) one("builds") {
                com.telchar.codex.ui.components.Foldable("Builds on this", builds.size, color) {
                    builds.forEach { r -> TechniqueRow(r, nav, Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) }
                }
            }
            val paths = codex.paths.filter { t.id in it.steps }
            if (paths.isNotEmpty()) {
                one {
                    Section("On these learning paths", color)
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        TagRow(paths.map { it.name }, Forge.Mithril) { name -> paths.firstOrNull { it.name == name }?.let { nav.path(it.id) } }
                    }
                }
            }
            val siblings = codex.techniquesFor(t.discipline)
            val at = siblings.indexOfFirst { it.id == t.id }
            if (at >= 0 && siblings.size > 1) {
                one("prevnext") {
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
            } // focus
        }
        com.telchar.codex.ui.components.ReadingProgress(list, color, Modifier.align(Alignment.TopCenter).statusBarsPadding())
        // Once the outline row has scrolled away, a small Sections button keeps the jump list one tap away
        val farDown by remember { androidx.compose.runtime.derivedStateOf { list.firstVisibleItemIndex > 4 } }
        val entries = listOf("Steps", "Specs", "Tools", "Failures", "Safety", "Watch", "Related").filter { it in anchors }
        if (!focus && farDown && entries.size > 1) {
            var open by remember { androidx.compose.runtime.mutableStateOf(false) }
            Box(Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 20.dp)) {
                Row(
                    Modifier
                        .background(Forge.Deep.copy(alpha = 0.92f), com.telchar.codex.ui.components.SmallPlate)
                        .border(1.dp, color.copy(alpha = 0.55f), com.telchar.codex.ui.components.SmallPlate)
                        .clickable(onClickLabel = "Jump to a section") { open = true }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("≡  SECTIONS", style = MaterialTheme.typography.labelLarge, color = color)
                }
                androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = Forge.Deep) {
                    entries.forEach { name ->
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(if (name == "Steps" && t.steps.isNotEmpty()) "Steps  $doneSteps/${t.steps.size}" else name, color = if (name == "Safety") Forge.Rose else Forge.Text) },
                            onClick = { open = false; anchors[name]?.let { at -> scope.launch { list.animateScrollToItem(at) } } },
                        )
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
