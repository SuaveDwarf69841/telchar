package com.telchar.codex.ui.screens

import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.Canvas
import com.telchar.codex.ui.components.RankHex
import com.telchar.codex.ui.components.SystemWindow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.telchar.codex.data.SkillTree
import com.telchar.codex.data.SkillTree.State
import com.telchar.codex.ui.LocalCodex
import com.telchar.codex.ui.LocalProgress
import com.telchar.codex.ui.Nav
import com.telchar.codex.ui.components.Eyebrow
import com.telchar.codex.ui.components.Header
import com.telchar.codex.ui.components.Plate
import com.telchar.codex.ui.components.PlateShape
import com.telchar.codex.ui.components.ScreenBox
import com.telchar.codex.ui.components.SmallPlate
import com.telchar.codex.ui.components.Tag
import com.telchar.codex.ui.theme.Forge
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

private val SHORT = mapOf(
    "silver" to "SILVER", "gold" to "GOLD", "setting" to "SETTING", "filigree" to "FILIGREE",
    "enamel" to "ENAMEL", "surface" to "SURFACE", "casting" to "CASTING", "finishing" to "FINISHING",
    "lapidary" to "LAPIDARY",
)

/** Hexagon grid of every skill, from the core at the centre to each discipline's masterwork at the edge. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SkillTreeScreen(nav: Nav) {
    val codex = LocalCodex.current
    val progress = LocalProgress.current
    val mastered by progress.mastered
    val tree = codex.tree ?: return
    val discIds = codex.disciplines.map { it.id }
    val standing = tree.standing(mastered, { codex.technique(it)?.discipline }, discIds)
    var view by rememberSaveable { mutableStateOf("map") }
    var selected by rememberSaveable {
        mutableStateOf(tree.nodes.firstOrNull { tree.state(it.id, mastered) == State.Ready }?.id ?: tree.core.first())
    }
    val camera = remember { Camera() }
    val goal by progress.goal
    val goalName by progress.goalName
    val route = remember(goal, tree) { tree.route(goal) }
    val todo = route.filter { it !in mastered }
    fun focus(id: String) { selected = id; tree.node(id)?.let { camera.centreOn(it.x, it.y) } }
    fun showWhole() { camera.cx = 0f; camera.cy = 0f; camera.ppu = -1f }
    fun colorOf(id: String): Color =
        if (id in tree.core) Forge.Mithril else codex.discipline(codex.technique(id)?.discipline ?: "")?.let { Color(it.accent) } ?: Forge.Mithril

    ScreenBox {
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), userScrollEnabled = true) {
            item { Header("Skill tree", "From novice to master artisan", accent = Forge.Ember) }
            item {
                val abbr = mapOf("silver" to "SIL", "gold" to "GLD", "setting" to "SET", "filigree" to "FIL", "enamel" to "ENM", "surface" to "SRF", "casting" to "CST", "finishing" to "FIN", "lapidary" to "LAP")
                SystemWindow("Status", Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RankHex(standing.rank.letter)
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Eyebrow("Smith · Lv. ${com.telchar.codex.data.Forge.level(com.telchar.codex.ui.components.rememberExp()).level}", color = Forge.Mithril)
                            Text(standing.rank.name, style = MaterialTheme.typography.headlineSmall, color = Forge.Text)
                            Text("Rank ${standing.rank.letter} · ${standing.mastered} / ${standing.total} skills".uppercase(), style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), maxItemsInEachRow = 3) {
                        codex.disciplines.forEach { d ->
                            val n = tree.nodes.count { it.id !in tree.core && it.id in mastered && codex.technique(it.id)?.discipline == d.id }
                            Row(
                                Modifier.weight(1f).border(1.dp, Forge.Mithril.copy(alpha = 0.2f)).background(Forge.Mithril.copy(alpha = 0.04f)).padding(horizontal = 8.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(abbr[d.id] ?: d.id.take(3).uppercase(), color = Color(d.accent), style = MaterialTheme.typography.labelMedium)
                                Text("$n", color = Forge.Text, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    val steps by progress.stepChecks
                    val daily by progress.daily
                    val log by progress.log
                    val achieved by progress.achievements
                    Spacer(Modifier.height(10.dp))
                    // three readings that wrap onto two lines on a narrow phone instead of running off the edge
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("EXP ${com.telchar.codex.ui.components.rememberExp()}", style = MaterialTheme.typography.labelMedium, color = Forge.Text)
                        Text("⚒ ${com.telchar.codex.data.Forge.benchDays(log)} days at the bench", style = MaterialTheme.typography.labelMedium, color = Forge.Muted)
                        Text(
                            "Achievements ${achieved.size}/${com.telchar.codex.data.Forge.achievements.size}", style = MaterialTheme.typography.labelMedium, color = Forge.Gold,
                            modifier = Modifier.clickable(role = androidx.compose.ui.semantics.Role.Button) { nav.achievements() }.padding(vertical = 14.dp),
                        )
                    }
                    com.telchar.codex.ui.components.WeekStrip(log)
                    progress.title.value?.let { Text("TITLE · ${it.uppercase()}", style = MaterialTheme.typography.labelSmall, color = Forge.Gold) }
                    Spacer(Modifier.height(8.dp))
                    com.telchar.codex.ui.components.LevelLine(com.telchar.codex.ui.components.rememberExp())
                    val next = standing.next
                    Spacer(Modifier.height(8.dp))
                    if (next != null) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("EXP TO RANK ${next.letter} · ${next.name.uppercase()}", style = MaterialTheme.typography.labelSmall, color = Forge.Mithril, modifier = Modifier.weight(1f).padding(end = 8.dp))
                            Text("${(standing.nextProgress * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = Forge.Mithril)
                        }
                        Spacer(Modifier.height(6.dp))
                        Bar(standing.nextProgress, Forge.Mithril)
                        Spacer(Modifier.height(6.dp))
                        Text(next.blurb, style = MaterialTheme.typography.bodyMedium, color = Forge.Muted)
                    } else {
                        Text("Every skill on the grid is mastered. There is nothing left to forge but your own masterpieces.", style = MaterialTheme.typography.bodyMedium, color = Forge.Muted)
                    }
                }
            }
            item(key = "boss") {
                com.telchar.codex.ui.components.BossWindow(
                    onFight = { nav.technique(it) },
                    onRoute = { id -> progress.setGoal(listOf(id)); selected = id; showWhole() },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }
            item(key = "weekly") { com.telchar.codex.ui.components.WeeklyQuests(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) }
            item(key = "attributes") { com.telchar.codex.ui.components.AttributeSheet(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) }
            item(key = "daily") {
                val log by progress.log
                val daily by progress.daily
                val quests = com.telchar.codex.data.Forge.dailyQuests(codex, tree, log, mastered) { progress.setTodaySkillQuest(it) }
                val cleared = com.telchar.codex.data.today() in daily
                SystemWindow("Daily quests", Modifier.padding(horizontal = 16.dp, vertical = 6.dp), accent = Forge.Ember) {
                    quests.forEach { q ->
                        Row(
                            Modifier.fillMaxWidth().clickable(role = androidx.compose.ui.semantics.Role.Button) {
                                q.technique?.let { nav.technique(it) } ?: q.discipline?.let { nav.discipline(it) }
                            }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(18.dp).border(1.dp, Forge.Ember).background(if (q.done) Forge.Ember else Color.Transparent), contentAlignment = Alignment.Center) {
                                if (q.done) Text("✓", color = Forge.Void, style = MaterialTheme.typography.labelSmall)
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(q.text, style = MaterialTheme.typography.bodyMedium, color = if (q.done) Forge.Muted else Forge.Text, modifier = Modifier.weight(1f))
                            Text("${q.progress}/${q.need}", style = MaterialTheme.typography.labelMedium, color = Forge.Ember)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        (if (cleared) "All cleared today · +50 EXP earned" else "Clear all three for +50 EXP. New quests every day.").uppercase(),
                        style = MaterialTheme.typography.labelSmall, color = if (cleared) Forge.Mithril else Forge.Muted,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Tag("🎲 Roll the forge", Forge.Gold) {
                            val ready = tree.nodes.map { it.id }.filter { tree.state(it, mastered) == State.Ready }.mapNotNull { codex.technique(it) }
                            val pick = (ready.ifEmpty { codex.techniques }).random()
                            val task = pick.practice.randomOrNull() ?: pick.steps.firstOrNull()?.title ?: pick.summary
                            progress.setChallenge(com.telchar.codex.data.ProgressStore.Challenge(pick.id, task, System.currentTimeMillis() + 20 * 60_000L))
                            nav.technique(pick.id)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    com.telchar.codex.ui.components.TimerChips()
                }
            }
            item {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Seg("Map", view == "map") { view = "map" }
                    Seg("Next skills", view == "list") { view = "list" }
                }
            }
            item {
                if (goal.isEmpty()) {
                    SystemWindow("Quest board", Modifier.padding(horizontal = 16.dp, vertical = 6.dp), accent = Forge.Gold) {
                        Text(
                            "Choose a quest. The grid lights up every skill it needs, in order. You can also tap any skill and take it on as a quest.",
                            style = MaterialTheme.typography.bodyMedium, color = Forge.Muted,
                        )
                        Spacer(Modifier.height(8.dp))
                        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(tree.projects, key = { it.name }) { p ->
                                Tag(p.name, Forge.Gold) { progress.setGoal(p.goal, p.name); selected = p.goal.last(); showWhole() }
                            }
                        }
                    }
                } else {
                    val names = goalName ?: goal.mapNotNull { codex.technique(it)?.title }.joinToString(" + ")
                    val next = todo.firstOrNull { tree.state(it, mastered) == State.Ready }?.let { codex.technique(it) }
                    SystemWindow(if (todo.isEmpty()) "Quest complete" else "Quest", Modifier.padding(horizontal = 16.dp, vertical = 6.dp), accent = Forge.Gold) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Eyebrow("Objectives ${route.size - todo.size} / ${route.size}", color = Forge.Gold)
                                Text(names, style = MaterialTheme.typography.titleLarge, color = Forge.Text)
                            }
                            ActionButton("Abandon", Forge.Gold, filled = false) { progress.setGoal(emptyList()) }
                        }
                        Spacer(Modifier.height(10.dp))
                        Bar(if (route.isEmpty()) 0f else (route.size - todo.size).toFloat() / route.size, Forge.Gold)
                        if (next != null) {
                            Spacer(Modifier.height(10.dp))
                            Text("NEXT OBJECTIVE:", style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                            Spacer(Modifier.height(4.dp))
                            Tag(next.title, Forge.Gold) { view = "map"; focus(next.id) }
                        } else if (todo.isEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text("You have mastered every skill on this route, and the goal itself.", style = MaterialTheme.typography.bodyMedium, color = Forge.Muted)
                        }
                    }
                }
            }
            if (view == "map") {
                item(key = "find") {
                    var q by rememberSaveable { mutableStateOf("") }
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                        androidx.compose.foundation.text.BasicTextField(
                            value = q, onValueChange = { q = it }, singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Forge.Text),
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(Forge.Mithril),
                            modifier = Modifier.fillMaxWidth().background(Forge.Panel).border(1.dp, Forge.LineHi).padding(horizontal = 12.dp, vertical = 10.dp)
                                .semantics { contentDescription = "Find a skill on the map" },
                            decorationBox = { inner ->
                                if (q.isEmpty()) Text("Find a skill on the map", style = MaterialTheme.typography.bodyLarge, color = Forge.Faint)
                                inner()
                            },
                        )
                        val hits = if (q.isBlank()) emptyList() else tree.nodes.mapNotNull { codex.technique(it.id) }.filter { it.title.contains(q.trim(), ignoreCase = true) }.take(6)
                        if (q.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            if (hits.isEmpty()) Text("No skill matches.", style = MaterialTheme.typography.bodyMedium, color = Forge.Muted)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                hits.forEach { h -> Tag(h.title, colorOf(h.id)) { focus(h.id) } }
                            }
                        }
                    }
                }
                item {
                    TreeMap(tree, mastered, selected, camera, goal, route, todo, ::colorOf) { selected = it }
                    Text(
                        "DRAG TO MOVE, PINCH TO ZOOM, TAP A HEXAGON TO SEE IT.",
                        style = MaterialTheme.typography.labelSmall, color = Forge.Faint,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                }
                item {
                    val t = codex.technique(selected)
                    val node = tree.node(selected)
                    if (t != null && node != null) {
                        val st = tree.state(t.id, mastered)
                        val col = colorOf(t.id)
                        val where = if (t.id in tree.core) "Core skill" else codex.discipline(t.discipline)?.name ?: ""
                        val word = when (st) { State.Mastered -> "Mastered"; State.Ready -> "Ready to learn"; State.Locked -> "Locked" }
                        Plate(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), accent = col) {
                            Text(
                                (where + (if (t.id in tree.capstones) " · Masterwork" else "") + " · " + word).uppercase(),
                                style = MaterialTheme.typography.labelSmall, color = col,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(t.title, style = MaterialTheme.typography.titleLarge, color = Forge.Text)
                            Spacer(Modifier.height(4.dp))
                            Text(t.summary, style = MaterialTheme.typography.bodyMedium, color = Forge.Muted)
                            val missing = node.req.filter { it !in mastered }.mapNotNull { codex.technique(it) }
                            if (missing.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                Text("MASTER FIRST:", style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                                Spacer(Modifier.height(4.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    missing.forEach { m -> Tag(m.title, colorOf(m.id)) { focus(m.id) } }
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ActionButton("Open the guide", col, filled = true) { nav.technique(t.id) }
                                ActionButton(if (st == State.Mastered) "Unmark mastered" else "Mark mastered", col, filled = false) { progress.toggleMastered(t.id) }
                                val only = goal == listOf(t.id)
                                ActionButton(if (only) "Clear goal" else "Set as goal", Forge.Gold, filled = false) {
                                    if (only) progress.setGoal(emptyList()) else { progress.setGoal(listOf(t.id)); showWhole() }
                                }
                            }
                        }
                    }
                }
            } else {
                val groups = listOf(Triple("Core skills", Forge.Mithril, tree.core)) + codex.disciplines.map { d ->
                    Triple(d.name, Color(d.accent), tree.nodes.map { it.id }.filter { it !in tree.core && codex.technique(it)?.discipline == d.id })
                }
                if (todo.isNotEmpty()) {
                    item(key = "route-head") {
                        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 6.dp)) {
                            Eyebrow("In order, prerequisites first", color = Forge.Gold)
                            Text("Your route", style = MaterialTheme.typography.headlineSmall, color = Forge.Text)
                        }
                    }
                    todo.forEachIndexed { i, id ->
                        val t = codex.technique(id) ?: return@forEachIndexed
                        item(key = "route-$id") {
                            Row(Modifier.padding(start = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(24.dp).background(Forge.Gold, androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
                                    Text("${i + 1}", style = MaterialTheme.typography.labelMedium, color = Forge.Void, fontWeight = FontWeight.Bold)
                                }
                                Box(Modifier.weight(1f)) { TechniqueRow(t, nav, Modifier.padding(start = 6.dp, end = 16.dp, top = 5.dp, bottom = 5.dp)) }
                            }
                        }
                    }
                }
                groups.forEach { (name, col, ids) ->
                    val done = ids.count { it in mastered }
                    val ready = ids.filter { tree.state(it, mastered) == State.Ready }.mapNotNull { codex.technique(it) }.sortedBy { it.level }
                    item(key = "g-$name") {
                        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 6.dp)) {
                            Eyebrow("$done / ${ids.size} mastered · ${ready.size} ready", color = col)
                            Text(name, style = MaterialTheme.typography.headlineSmall, color = Forge.Text)
                            Spacer(Modifier.height(8.dp))
                            Bar(if (ids.isEmpty()) 0f else done.toFloat() / ids.size, col)
                        }
                    }
                    if (ready.isEmpty()) {
                        item(key = "e-$name") {
                            if (done == ids.size) Text(
                                "Every skill here is mastered.",
                                style = MaterialTheme.typography.bodyMedium, color = Forge.Muted, modifier = Modifier.padding(horizontal = 20.dp),
                            ) else {
                                // a locked craft points at what opens it: how many core skills are left, and the next one
                                val coreLeft = tree.core.count { it !in mastered }
                                val nextCore = tree.core.firstOrNull { tree.state(it, mastered) == State.Ready }?.let(codex::technique)
                                Row(
                                    Modifier
                                        .padding(horizontal = 16.dp, vertical = 4.dp)
                                        .fillMaxWidth()
                                        .border(1.dp, Forge.LineHi, com.telchar.codex.ui.components.SmallPlate)
                                        .background(Color.White.copy(alpha = 0.015f), com.telchar.codex.ui.components.SmallPlate)
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("🔒", style = MaterialTheme.typography.titleMedium)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text("Opens with the core skills", style = MaterialTheme.typography.titleSmall, color = Forge.Text)
                                        Text(
                                            "$coreLeft core skill${if (coreLeft == 1) "" else "s"} to go" + (nextCore?.let { " · next: ${it.title}" } ?: ""),
                                            style = MaterialTheme.typography.labelMedium, color = Forge.Muted,
                                        )
                                    }
                                    if (nextCore != null) {
                                        Spacer(Modifier.width(8.dp))
                                        com.telchar.codex.ui.components.Tag("Start ›", Forge.Mithril) { nav.technique(nextCore.id) }
                                    }
                                }
                            }
                        }
                    }
                    items(ready.take(4), key = { "r-$name-${it.id}" }) { t -> TechniqueRow(t, nav, Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) }
                }
            }
        }
    }
}

/** Where the map is looking: the world point at the centre, and pixels per hexagon radius. */
private class Camera {
    var cx by mutableFloatStateOf(0f)
    var cy by mutableFloatStateOf(0f)
    var ppu by mutableFloatStateOf(0f)
    fun centreOn(x: Float, y: Float) { cx = x; cy = y }
}

@Composable
private fun TreeMap(
    tree: SkillTree, mastered: Set<String>, selected: String, camera: Camera,
    goal: List<String>, route: List<String>, todo: List<String>,
    colorOf: (String) -> Color, onSelect: (String) -> Unit,
) {
    val onRoute = route.toSet()
    val stepNo = todo.withIndex().associate { (i, id) -> id to i + 1 }
    val hasGoal = goal.isNotEmpty()
    val measurer = rememberTextMeasurer()
    val codex = LocalCodex.current
    val extent = remember(tree) { tree.nodes.maxOf { hypot(it.x, it.y) } + 4f }
    var width by remember { mutableFloatStateOf(1f) }
    val coreView = 6.5f
    // the ready-to-learn pulse is a slow breathe, not a blink, and holds still under "Remove animations"
    val still = com.telchar.codex.ui.theme.rememberReduceMotion()
    val breathe by androidx.compose.animation.core.rememberInfiniteTransition(label = "ready").animateFloat(
        0.35f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(2200), androidx.compose.animation.core.RepeatMode.Reverse), label = "pulse",
    )
    val pulse = if (still) 0.8f else breathe
    fun minPpu() = width / (2 * extent * 1.1f)
    Box(
        Modifier
            .padding(horizontal = 12.dp)
            .fillMaxWidth()
            .height(440.dp)
            .border(1.dp, Forge.LineHi)
            .background(Brush.radialGradient(listOf(Color(0xFF0E1A22), Color(0xFF06080C))))
            .clipToBounds()
            .testTag("skillMap")
            .semantics { contentDescription = "Skill tree map" },
    ) {
        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(tree) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        val w = size.width.toFloat(); val h = size.height.toFloat()
                        val wx = camera.cx + (centroid.x - w / 2) / camera.ppu
                        val wy = camera.cy + (centroid.y - h / 2) / camera.ppu
                        camera.ppu = (camera.ppu * zoom).coerceIn(minPpu(), w / 3f)
                        camera.cx = wx - (centroid.x - w / 2) / camera.ppu - pan.x / camera.ppu
                        camera.cy = wy - (centroid.y - h / 2) / camera.ppu - pan.y / camera.ppu
                    }
                }
                .pointerInput(tree) {
                    detectTapGestures { p ->
                        val wx = camera.cx + (p.x - size.width / 2f) / camera.ppu
                        val wy = camera.cy + (p.y - size.height / 2f) / camera.ppu
                        tree.nodes.minByOrNull { hypot(it.x - wx, it.y - wy) }?.takeIf { hypot(it.x - wx, it.y - wy) < 0.95f }?.let { onSelect(it.id) }
                    }
                },
        ) {
            width = size.width
            if (camera.ppu == 0f) camera.ppu = size.width / (2 * coreView)
            if (camera.ppu < 0f) camera.ppu = size.width / (2 * extent * 1.1f)
            val u = camera.ppu
            fun sx(x: Float) = size.width / 2 + (x - camera.cx) * u
            fun sy(y: Float) = size.height / 2 + (y - camera.cy) * u
            val origin = Offset(sx(0f), sy(0f))
            fun hex(x: Float, y: Float, r: Float) = Path().apply {
                for (k in 0..5) {
                    val a = Math.toRadians((60.0 * k - 90)).toFloat()
                    val px = sx(x) + r * u * cos(a); val py = sy(y) + r * u * sin(a)
                    if (k == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            // Faint stars, then a soft coloured wedge behind each discipline.
            for (i in 0 until 140) {
                val a = i * 2.399963f; val r = extent * sqrt((i * 0.618034f) % 1f)
                drawCircle(Forge.Silver.copy(alpha = 0.15f + (i % 7) * 0.05f), radius = (0.02f + (i % 5) * 0.008f) * u, center = Offset(sx(r * cos(a)), sy(r * sin(a))))
            }
            val maxR = (tree.modules.maxOfOrNull { it.reach } ?: 10f) + 1f
            tree.modules.forEach { m ->
                val d = codex.discipline(m.discipline) ?: return@forEach
                val c = Color(d.accent)
                drawArc(
                    Brush.radialGradient(0.3f to c.copy(alpha = 0f), 1f to c.copy(alpha = 0.13f), center = origin, radius = maxR * u),
                    startAngle = m.a0, sweepAngle = m.span, useCenter = true,
                    topLeft = Offset(origin.x - maxR * u, origin.y - maxR * u), size = Size(2 * maxR * u, 2 * maxR * u),
                )
            }
            drawCircle(Brush.radialGradient(listOf(Forge.Mithril.copy(alpha = 0.22f), Color.Transparent), center = origin, radius = 4.6f * u), radius = 4.6f * u, center = origin)
            listOf(4.3f, 7.5f, 10.7f, 13.9f, 17.1f).filter { it < maxR }.forEachIndexed { i, r ->
                drawCircle(Forge.Mithril.copy(alpha = if (i == 0) 0.3f else 0.07f), radius = r * u, center = origin,
                    style = Stroke(if (i == 0) 0.05f * u else 0.03f * u, pathEffect = PathEffect.dashPathEffect(if (i == 0) floatArrayOf(0.3f * u, 0.12f * u) else floatArrayOf(0.08f * u, 0.22f * u))))
            }
            // Curved links: one into each skill from its main prerequisite; the selected skill shows all of its own.
            fun curve(a: com.telchar.codex.data.TreeNode, b: com.telchar.codex.data.TreeNode) = Path().apply {
                val mx = (a.x + b.x) / 2 - (b.y - a.y) * 0.18f; val my = (a.y + b.y) / 2 + (b.x - a.x) * 0.18f
                moveTo(sx(a.x), sy(a.y)); quadraticTo(sx(mx), sy(my), sx(b.x), sy(b.y))
            }
            val baseFade = if (hasGoal) 0.35f else 1f
            tree.nodes.forEach { n ->
                val up = n.up?.let { tree.node(it) } ?: return@forEach
                if (hypot(up.x - n.x, up.y - n.y) >= (if (up.id in tree.core) 2.2f else 4.5f)) return@forEach
                val c = colorOf(n.id)
                val p = curve(up, n)
                if (up.id in mastered) {
                    drawPath(p, c.copy(alpha = 0.25f), alpha = baseFade, style = Stroke(0.2f * u, cap = StrokeCap.Round))
                    drawPath(p, c.copy(alpha = 0.9f), alpha = baseFade, style = Stroke(0.06f * u, cap = StrokeCap.Round))
                } else drawPath(p, c.copy(alpha = 0.16f), alpha = baseFade, style = Stroke(0.045f * u))
            }
            route.forEach { id ->
                val n = tree.node(id) ?: return@forEach
                n.req.filter { it in onRoute }.mapNotNull { tree.node(it) }.forEach { r ->
                    val p = curve(r, n)
                    val done = r.id in mastered
                    drawPath(p, Forge.Gold.copy(alpha = 0.25f), style = Stroke(0.2f * u, cap = StrokeCap.Round))
                    drawPath(p, Forge.Gold.copy(alpha = if (done) 0.95f else 0.75f), style = Stroke(0.07f * u, cap = StrokeCap.Round,
                        pathEffect = if (done) null else PathEffect.dashPathEffect(floatArrayOf(0.16f * u, 0.1f * u))))
                }
            }
            if (!hasGoal) tree.node(selected)?.let { s ->
                s.req.mapNotNull { tree.node(it) }.forEach { r ->
                    drawPath(curve(r, s), Color.White.copy(alpha = 0.85f), style = Stroke(0.07f * u, cap = StrokeCap.Round,
                        pathEffect = if (r.id in mastered) null else PathEffect.dashPathEffect(floatArrayOf(0.14f * u, 0.1f * u))))
                }
            }
            val far = u < 20.dp.toPx()
            tree.nodes.forEach { n ->
                val x = sx(n.x); val y = sy(n.y)
                if (x < -u * 2 || x > size.width + u * 2 || y < -u * 2 || y > size.height + u * 2) return@forEach
                val st = tree.state(n.id, mastered)
                val c = colorOf(n.id)
                val cap = n.id in tree.capstones
                val fade = if (hasGoal && n.id !in onRoute) 0.3f else 1f
                val isGoal = n.id in goal
                if (isGoal) {
                    drawPath(hex(n.x, n.y, 1.12f), Forge.Gold.copy(alpha = 0.3f), style = Stroke(0.3f * u))
                    drawPath(hex(n.x, n.y, 1.12f), Forge.Gold, style = Stroke(0.08f * u))
                }
                if (cap) {
                    drawPath(hex(n.x, n.y, 1.06f), Forge.Gold.copy(alpha = if (st == State.Locked) 0.5f else 1f), style = Stroke(0.05f * u), alpha = fade)
                    val star = Path().apply {
                        for (k in 0 until 10) {
                            val a = Math.toRadians(-90.0 + 36 * k).toFloat(); val r = if (k % 2 == 0) 0.2f else 0.09f
                            val px = x + r * u * cos(a); val py = sy(n.y - 1.2f) + r * u * sin(a)
                            if (k == 0) moveTo(px, py) else lineTo(px, py)
                        }
                        close()
                    }
                    drawPath(star, Forge.Gold, alpha = fade)
                }
                val body = hex(n.x, n.y, 0.9f)
                val top = Offset(x, y - 0.9f * u); val bottom = Offset(x, y + 0.9f * u)
                when (st) {
                    State.Mastered -> {
                        drawPath(hex(n.x, n.y, 1.0f), c.copy(alpha = 0.25f), alpha = fade)
                        drawPath(body, Brush.linearGradient(0f to Color.White, 0.18f to c, 1f to c.copy(alpha = 0.75f), start = top, end = bottom), alpha = fade)
                        drawPath(hex(n.x, n.y, 0.81f), Color.White.copy(alpha = 0.45f), style = Stroke(0.025f * u), alpha = fade)
                    }
                    State.Ready -> {
                        drawPath(hex(n.x, n.y, 0.95f), c.copy(alpha = pulse * 0.7f), style = Stroke(0.16f * u), alpha = fade)
                        drawPath(body, Brush.linearGradient(listOf(Color(0xFF2A3A4A), Color(0xFF121B24)), start = top, end = bottom), alpha = fade)
                        drawPath(body, c, style = Stroke(0.05f * u), alpha = fade)
                    }
                    State.Locked -> {
                        drawPath(body, Brush.linearGradient(listOf(Color(0xFF141D27), Color(0xFF0A0F15)), start = top, end = bottom), alpha = fade)
                        drawPath(body, c.copy(alpha = 0.28f), style = Stroke(0.035f * u), alpha = fade)
                    }
                }
                if (n.id == selected) drawPath(hex(n.x, n.y, 1.02f), Color.White, style = Stroke(0.07f * u), alpha = fade)
                val no = stepNo[n.id]
                if (no != null && !isGoal) {
                    drawPath(hex(n.x, n.y, 1.0f), Forge.Gold, style = Stroke(0.06f * u, pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.18f * u, 0.1f * u))))
                }
                if (far) {
                    drawCircle(if (st == State.Mastered) Forge.Void else c.copy(alpha = if (st == State.Locked) 0.35f else 0.9f), radius = 0.14f * u, center = Offset(x, y), alpha = fade)
                } else {
                    val t = codex.technique(n.id) ?: return@forEach
                    val txt = when (st) { State.Mastered -> Forge.Void; State.Ready -> Color.White; State.Locked -> Color(0xFF6F7B8A) }
                    val lay = measurer.measure(
                        t.title.substringBefore(':').replace(Regex("\\(.*?\\)"), "").trim(),
                        TextStyle(color = txt, fontSize = (0.19f * u / density).sp, textAlign = TextAlign.Center, lineHeight = (0.23f * u / density).sp,
                            fontWeight = if (st == State.Locked) FontWeight.Normal else FontWeight.Medium),
                        overflow = TextOverflow.Ellipsis, maxLines = 3,
                        constraints = Constraints(maxWidth = (1.35f * u).toInt()),
                    )
                    drawText(lay, topLeft = Offset(x - lay.size.width / 2f, y - lay.size.height / 2f), alpha = fade)
                }
                if (no != null && !far) {
                    val bc = Offset(x + 0.62f * u, y - 0.56f * u)
                    drawCircle(Forge.Gold, radius = 0.22f * u, center = bc)
                    val b = measurer.measure(if (isGoal) "★" else "$no", TextStyle(color = Forge.Void, fontSize = (0.2f * u / density).sp, fontWeight = FontWeight.Bold))
                    drawText(b, topLeft = Offset(bc.x - b.size.width / 2f, bc.y - b.size.height / 2f))
                }
            }
            tree.modules.forEach { m ->
                val d = codex.discipline(m.discipline) ?: return@forEach
                val c = Color(d.accent)
                drawPath(hex(m.x, m.y - 0.75f, 0.42f), c.copy(alpha = 0.14f))
                drawPath(hex(m.x, m.y - 0.75f, 0.42f), c, style = Stroke(0.04f * u))
                val g = measurer.measure(d.glyph, TextStyle(color = c, fontSize = (0.3f * u / density).coerceAtLeast(6f).sp, fontWeight = FontWeight.SemiBold))
                drawText(g, topLeft = Offset(sx(m.x) - g.size.width / 2f, sy(m.y - 0.75f) - g.size.height / 2f))
                val lay = measurer.measure(SHORT[d.id] ?: d.name, TextStyle(color = c, fontSize = (0.5f * u / density).coerceIn(8f, 22f).sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp))
                drawText(lay, topLeft = Offset(sx(m.x) - lay.size.width / 2f, sy(m.y + 0.05f) - lay.size.height / 2f))
            }
        }
        Column(Modifier.align(Alignment.TopEnd).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MapButton("+", "Zoom in") { camera.ppu = (camera.ppu * 1.4f).coerceAtMost(width / 3f) }
            MapButton("−", "Zoom out") { camera.ppu = (camera.ppu / 1.4f).coerceAtLeast(minPpu()) }
            MapButton("⤢", "Show the whole map") { camera.cx = 0f; camera.cy = 0f; camera.ppu = minPpu() }
            MapButton("◎", "Centre on the core skills") { camera.cx = 0f; camera.cy = 0f; camera.ppu = width / (2 * coreView) }
        }
    }
}

/** Every achievement, unlocked or not. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AchievementsScreen(nav: Nav) {
    val progress = LocalProgress.current
    val achieved by progress.achievements
    val log by progress.log
    val all = com.telchar.codex.data.Forge.achievements
    val tilt = com.telchar.codex.ui.components.rememberPhoneTilt()
    val codex = LocalCodex.current
    val steps by progress.stepChecks
    val mastered by progress.mastered
    val stats = codex.tree?.let { com.telchar.codex.data.Forge.stats(codex, it, steps.size, mastered, progress.daily.value.size, log, progress.questsDone.value, progress.sessions.value.size) }
    ScreenBox {
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            item { Header("Achievements", "${achieved.size} of ${all.size} unlocked", accent = Forge.Gold, onBack = { nav.back() }) }
            // Closest to unlocking: one named, near goal at the top beats scanning every card
            val closest = stats?.let { st ->
                all.filter { it.name !in achieved }.mapNotNull { a ->
                    com.telchar.codex.data.Forge.progress(a.name, st)?.let { (have, need) -> Triple(a, minOf(have, need), need) }
                }.filter { it.second < it.third }
                    .sortedWith(compareByDescending<Triple<com.telchar.codex.data.Forge.Achievement, Int, Int>> { it.second / it.third.toFloat() }.thenBy { it.third - it.second })
                    .firstOrNull()
            }
            if (closest != null) item(key = "closest") {
                val (a, have, need) = closest
                Plate(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), accent = Forge.Gold) {
                    Eyebrow("Closest to unlocking", color = Forge.Gold)
                    Spacer(Modifier.height(4.dp))
                    Text(a.name, style = MaterialTheme.typography.titleLarge, color = Forge.Text)
                    Text(
                        "${a.description} · ${if (need - have == 1) "one more to go" else "${need - have} more to go"}".uppercase(),
                        style = MaterialTheme.typography.labelSmall, color = Forge.Muted,
                    )
                    Spacer(Modifier.height(10.dp))
                    Bar(have / need.toFloat(), Forge.Gold)
                }
            }
            // each achievement is a trading card: unlocked ones are holo foils that tilt under your finger or as you tip the phone
            items(all.withIndex().toList().chunked(2)) { pair ->
                Row(Modifier.padding(horizontal = 16.dp, vertical = 7.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    pair.forEach { (i, a) ->
                        com.telchar.codex.ui.components.HoloCard(
                            glyph = a.glyph, name = a.name, description = a.description,
                            number = "%02d / %d".format(i + 1, all.size),
                            unlocked = a.name in achieved, tilt = tilt,
                            modifier = Modifier.weight(1f),
                            progress = stats?.let { com.telchar.codex.data.Forge.progress(a.name, it) },
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            item {
                val loot by progress.loot
                val title by progress.title
                SystemWindow("Titles won · ${loot.size}/${com.telchar.codex.data.Forge.titles.size}", Modifier.padding(horizontal = 16.dp, vertical = 10.dp), accent = Forge.Gold) {
                    if (loot.isEmpty()) Text("Master skills to win titles. Masterworks always drop one.", style = MaterialTheme.typography.bodyMedium, color = Forge.Muted)
                    else {
                        Text("Tap a title to wear it.", style = MaterialTheme.typography.bodySmall, color = Forge.Muted)
                        Spacer(Modifier.height(6.dp))
                        // the title you wear is a gold foil plate; the rest wait as plain tags
                        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            loot.forEach { tl ->
                                if (tl == title) com.telchar.codex.ui.components.GoldTitle(tl) { progress.equip(tl) }
                                else com.telchar.codex.ui.components.Tag(tl, Forge.Gold) { progress.equip(tl) }
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    "Days at the bench: ${com.telchar.codex.data.Forge.benchDays(log)}. This count only goes up. Rest days are part of the craft: hands and eyes need them.",
                    style = MaterialTheme.typography.bodyMedium, color = Forge.Muted, modifier = Modifier.padding(18.dp),
                )
            }
        }
    }
}

@Composable
private fun MapButton(label: String, description: String, onClick: () -> Unit) {
    // 48dp, the smallest target a thumb hits reliably; the symbol is named for TalkBack
    Box(
        Modifier.size(48.dp).background(Forge.Deep.copy(alpha = 0.88f), HexShape).border(1.dp, Forge.LineHi, HexShape).clip(HexShape)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = description, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Text(label, color = Forge.Mithril, style = MaterialTheme.typography.titleMedium) }
}

/** Flat-sided hexagon used for the map buttons. */
private val HexShape = androidx.compose.foundation.shape.GenericShape { sz, _ ->
    moveTo(sz.width * 0.25f, 0f); lineTo(sz.width * 0.75f, 0f); lineTo(sz.width, sz.height / 2)
    lineTo(sz.width * 0.75f, sz.height); lineTo(sz.width * 0.25f, sz.height); lineTo(0f, sz.height / 2); close()
}

@Composable
private fun Seg(label: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .border(1.dp, if (on) Forge.Ember else Forge.Line, SmallPlate)
            .background(if (on) Forge.Ember.copy(alpha = 0.1f) else Forge.Panel, SmallPlate)
            .clip(SmallPlate)
            // a tab to TalkBack, which then says which view is selected
            .selectable(selected = on, role = androidx.compose.ui.semantics.Role.Tab, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) { Text(label, style = MaterialTheme.typography.labelLarge, color = if (on) Forge.Ember else Forge.Muted) }
}

@Composable
private fun ActionButton(label: String, color: Color, filled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .border(1.dp, color, PlateShape)
            .background(if (filled) color else Color.Transparent, PlateShape)
            .clip(PlateShape)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) { Text(label, style = MaterialTheme.typography.labelLarge, color = if (filled) Forge.Void else color, maxLines = 1) }
}

@Composable
private fun Bar(ratio: Float, color: Color) {
    Box(Modifier.fillMaxWidth().height(4.dp).background(Forge.Line)) {
        Box(Modifier.fillMaxWidth(ratio.coerceIn(0f, 1f)).height(4.dp).background(color))
    }
}
