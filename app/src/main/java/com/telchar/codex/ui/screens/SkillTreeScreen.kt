package com.telchar.codex.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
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

private val SHORT = mapOf(
    "silver" to "SILVER", "gold" to "GOLD", "setting" to "SETTING", "filigree" to "FILIGREE",
    "enamel" to "ENAMEL", "surface" to "SURFACE", "casting" to "CASTING", "finishing" to "FINISHING",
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
    fun colorOf(id: String): Color =
        if (id in tree.core) Forge.Mithril else codex.discipline(codex.technique(id)?.discipline ?: "")?.let { Color(it.accent) } ?: Forge.Mithril

    ScreenBox {
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), userScrollEnabled = true) {
            item { Header("Skill tree", "From novice to master artisan", accent = Forge.Ember) }
            item {
                Plate(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), accent = Forge.Ember) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MasteryRing(standing.mastered.toFloat() / standing.total.coerceAtLeast(1), Modifier.size(84.dp))
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Eyebrow("Rank ${standing.index + 1} of ${tree.ranks.size}", color = Forge.Ember)
                            Text(standing.rank.name, style = MaterialTheme.typography.headlineSmall, color = Forge.Text)
                            Text("${standing.mastered} / ${standing.total} skills mastered".uppercase(), style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                        }
                    }
                    val next = standing.next
                    Spacer(Modifier.height(12.dp))
                    if (next != null) {
                        Text("NEXT RANK: ${next.name.uppercase()}", style = MaterialTheme.typography.labelMedium, color = Forge.Text)
                        Text(next.blurb, style = MaterialTheme.typography.bodyMedium, color = Forge.Muted)
                        Spacer(Modifier.height(8.dp))
                        Bar(standing.nextProgress, Forge.Ember)
                    } else {
                        Text("You have mastered every skill on the grid.", style = MaterialTheme.typography.bodyMedium, color = Forge.Muted)
                    }
                }
            }
            item {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Seg("Map", view == "map") { view = "map" }
                    Seg("Next skills", view == "list") { view = "list" }
                }
            }
            if (view == "map") {
                item {
                    TreeMap(tree, mastered, selected, camera, ::colorOf) { selected = it }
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
                                    missing.forEach { m -> Tag(m.title, colorOf(m.id)) { selected = m.id; tree.node(m.id)?.let { camera.centreOn(it.x, it.y) } } }
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ActionButton("Open the guide", col, filled = true) { nav.technique(t.id) }
                                ActionButton(if (st == State.Mastered) "Unmark mastered" else "Mark mastered", col, filled = false) { progress.toggleMastered(t.id) }
                            }
                        }
                    }
                }
            } else {
                val groups = listOf(Triple("Core skills", Forge.Mithril, tree.core)) + codex.disciplines.map { d ->
                    Triple(d.name, Color(d.accent), tree.nodes.map { it.id }.filter { it !in tree.core && codex.technique(it)?.discipline == d.id })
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
                            Text(
                                if (done == ids.size) "Every skill here is mastered." else "Master the core skills first to open this.",
                                style = MaterialTheme.typography.bodyMedium, color = Forge.Muted, modifier = Modifier.padding(horizontal = 20.dp),
                            )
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
private fun TreeMap(tree: SkillTree, mastered: Set<String>, selected: String, camera: Camera, colorOf: (String) -> Color, onSelect: (String) -> Unit) {
    val measurer = rememberTextMeasurer()
    val codex = LocalCodex.current
    val extent = remember(tree) { tree.nodes.maxOf { hypot(it.x, it.y) } + 4f }
    var width by remember { mutableFloatStateOf(1f) }
    val coreView = 6.5f
    fun minPpu() = width / (2 * extent * 1.1f)
    Box(
        Modifier
            .padding(horizontal = 12.dp)
            .fillMaxWidth()
            .height(420.dp)
            .border(1.dp, Forge.Line)
            .background(Brush.radialGradient(listOf(Color(0xFF0F1A22), Forge.Void)))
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
            val u = camera.ppu
            fun sx(x: Float) = size.width / 2 + (x - camera.cx) * u
            fun sy(y: Float) = size.height / 2 + (y - camera.cy) * u
            fun hex(x: Float, y: Float, r: Float) = Path().apply {
                for (k in 0..5) {
                    val a = Math.toRadians((60.0 * k - 90)).toFloat()
                    val px = sx(x) + r * u * cos(a); val py = sy(y) + r * u * sin(a)
                    if (k == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            drawCircle(Forge.Mithril.copy(alpha = 0.25f), radius = 4.1f * u, center = Offset(sx(0f), sy(0f)),
                style = Stroke(0.04f * u, pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.2f * u, 0.15f * u))))
            // One line into each skill from its main prerequisite; the selected skill shows all of its own.
            tree.nodes.forEach { n ->
                val up = n.up?.let { tree.node(it) } ?: return@forEach
                val dist = hypot(up.x - n.x, up.y - n.y)
                if (dist >= (if (up.id in tree.core) 2.2f else 4.5f)) return@forEach
                val on = up.id in mastered
                drawLine(colorOf(n.id).copy(alpha = if (on) 0.6f else 0.18f), Offset(sx(up.x), sy(up.y)), Offset(sx(n.x), sy(n.y)), strokeWidth = (if (on) 0.07f else 0.05f) * u)
            }
            tree.node(selected)?.let { s ->
                s.req.mapNotNull { tree.node(it) }.forEach { r ->
                    drawLine(Color.White.copy(alpha = 0.8f), Offset(sx(r.x), sy(r.y)), Offset(sx(s.x), sy(s.y)), strokeWidth = 0.08f * u,
                        pathEffect = if (r.id in mastered) null else PathEffect.dashPathEffect(floatArrayOf(0.15f * u, 0.1f * u)))
                }
            }
            tree.modules.forEach { m ->
                val d = codex.discipline(m.discipline) ?: return@forEach
                val style = TextStyle(color = Color(d.accent), fontSize = (0.75f * u / density).coerceIn(9f, 22f).sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                val lay = measurer.measure(SHORT[d.id] ?: d.name, style)
                drawText(lay, topLeft = Offset(sx(m.x) - lay.size.width / 2f, sy(m.y) - lay.size.height / 2f))
            }
            val showText = u > 26.dp.toPx()
            tree.nodes.forEach { n ->
                val x = sx(n.x); val y = sy(n.y)
                if (x < -u || x > size.width + u || y < -u || y > size.height + u) return@forEach
                val st = tree.state(n.id, mastered)
                val col = colorOf(n.id)
                val path = hex(n.x, n.y, 0.94f)
                val fill = when (st) { State.Mastered -> col; State.Ready -> col.copy(alpha = 0.22f); State.Locked -> col.copy(alpha = 0.04f) }
                drawPath(path, fill)
                val isSel = n.id == selected
                val stroke = if (isSel) Color.White else if (st == State.Locked) col.copy(alpha = 0.25f) else col
                drawPath(path, stroke, style = Stroke(width = (if (isSel) 0.09f else if (n.id in tree.capstones) 0.08f else 0.045f) * u))
                if (n.id in tree.capstones) {
                    drawPath(hex(n.x, n.y, 0.8f), if (st == State.Mastered) Forge.Void else col,
                        style = Stroke(0.035f * u, pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.12f * u, 0.08f * u))))
                }
                if (showText) {
                    val t = codex.technique(n.id) ?: return@forEach
                    val txt = when (st) { State.Mastered -> Forge.Void; State.Ready -> Color.White; State.Locked -> Color(0xFF6F7B8A) }
                    val lay = measurer.measure(
                        t.title.substringBefore(':').replace(Regex("\\(.*?\\)"), "").trim(),
                        TextStyle(color = txt, fontSize = (0.2f * u / density).sp, textAlign = TextAlign.Center, lineHeight = (0.24f * u / density).sp),
                        overflow = TextOverflow.Ellipsis, maxLines = 3,
                        constraints = Constraints(maxWidth = (1.45f * u).toInt()),
                    )
                    drawText(lay, topLeft = Offset(x - lay.size.width / 2f, y - lay.size.height / 2f))
                }
            }
        }
        Column(Modifier.align(Alignment.TopEnd).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MapButton("+") { camera.ppu = (camera.ppu * 1.4f).coerceAtMost(width / 3f) }
            MapButton("−") { camera.ppu = (camera.ppu / 1.4f).coerceAtLeast(minPpu()) }
            MapButton("⤢") { camera.cx = 0f; camera.cy = 0f; camera.ppu = minPpu() }
            MapButton("◎") { camera.cx = 0f; camera.cy = 0f; camera.ppu = width / (2 * coreView) }
        }
    }
}

@Composable
private fun MapButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).background(Forge.Panel.copy(alpha = 0.9f)).border(1.dp, Forge.Line).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = Forge.Text, style = MaterialTheme.typography.titleMedium) }
}

@Composable
private fun Seg(label: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .border(1.dp, if (on) Forge.Ember else Forge.Line, SmallPlate)
            .background(if (on) Forge.Ember.copy(alpha = 0.1f) else Forge.Panel, SmallPlate)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) { Text(label, style = MaterialTheme.typography.labelLarge, color = if (on) Forge.Ember else Forge.Muted) }
}

@Composable
private fun ActionButton(label: String, color: Color, filled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .border(1.dp, color, PlateShape)
            .background(if (filled) color else Color.Transparent, PlateShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) { Text(label, style = MaterialTheme.typography.labelLarge, color = if (filled) Forge.Void else color, maxLines = 1) }
}

@Composable
private fun Bar(ratio: Float, color: Color) {
    Box(Modifier.fillMaxWidth().height(4.dp).background(Forge.Line)) {
        Box(Modifier.fillMaxWidth(ratio.coerceIn(0f, 1f)).height(4.dp).background(color))
    }
}
