package com.telchar.codex.ui.screens

import com.telchar.codex.ui.components.Eyebrow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.layout.Arrangement
import com.telchar.codex.ui.LocalCodex
import com.telchar.codex.ui.LocalProgress
import com.telchar.codex.ui.Nav
import com.telchar.codex.ui.components.Header
import com.telchar.codex.ui.components.HexBadge
import com.telchar.codex.ui.components.Plate
import com.telchar.codex.ui.components.ScreenBox
import com.telchar.codex.ui.components.Tag
import com.telchar.codex.ui.components.levelName
import com.telchar.codex.ui.theme.Forge

@Composable
fun CodexScreen(nav: Nav) {
    val codex = LocalCodex.current
    val mastered by LocalProgress.current.mastered
    ScreenBox {
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Header("The Codex", "${codex.techniques.size} techniques · ${codex.disciplines.size} disciplines") {
                    IconButton(onClick = nav::search) { Icon(Icons.Outlined.Search, "Search", tint = Forge.Mithril) }
                }
            }
            item {
                Eyebrow("Browse by level", Forge.Mithril, Modifier.padding(start = 20.dp, top = 4.dp, bottom = 6.dp))
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (1..5).filter { lv -> codex.techniques.any { it.level == lv } }.forEach { lv ->
                        item { Tag("${levelName(lv)} · ${codex.techniques.count { it.level == lv }}", Forge.Mithril) { nav.level(lv) } }
                    }
                }
                Eyebrow("Reference", Forge.Silver, Modifier.padding(start = 20.dp, top = 14.dp, bottom = 6.dp))
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { Tag("Glossary · ${codex.glossary.size} words", Forge.Silver) { nav.glossary() } }
                    item { Tag("Troubleshooter · ${codex.troubles.size}", Forge.Ember) { nav.troubleshooter() } }
                    item { Tag("Styles atlas · ${codex.styles.size}", Forge.Gold) { nav.styles() } }
                }
                Eyebrow("Disciplines", Forge.Mithril, Modifier.padding(start = 20.dp, top = 14.dp, bottom = 2.dp))
            }
            items(codex.disciplines) { d ->
                val color = Color(d.accent)
                val list = codex.techniquesFor(d.id)
                val done = list.count { it.id in mastered }
                Plate(
                    Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    accent = color,
                    onClick = { nav.discipline(d.id) },
                ) {
                    // The element symbol as a large engraved watermark behind the card's text.
                    androidx.compose.foundation.layout.Box {
                    Text(
                        d.glyph, modifier = Modifier.align(Alignment.CenterEnd).offset(x = 10.dp),
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 92.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, letterSpacing = (-2).sp,
                            drawStyle = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f),
                        ),
                        color = color.copy(alpha = 0.22f), maxLines = 1, softWrap = false,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        HexBadge(d.glyph, color, 52.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(d.name, style = MaterialTheme.typography.titleLarge, color = Forge.Text)
                            Text(d.tagline, style = MaterialTheme.typography.bodyMedium, color = Forge.Muted)
                        }
                    }
                    }
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { if (list.isEmpty()) 0f else done / list.size.toFloat() },
                        modifier = Modifier.fillMaxWidth().height(3.dp),
                        color = color,
                        trackColor = Forge.Line,
                        drawStopIndicator = {},
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("$done of ${list.size} mastered", style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                }
            }
        }
    }
}

@Composable
fun DisciplineScreen(nav: Nav, id: String) {
    val codex = LocalCodex.current
    val d = codex.discipline(id) ?: return
    val color = Color(d.accent)
    val all = codex.techniquesFor(id)
    // filters survive a trip into a guide and back, so you don't lose your place
    var levelFilter by androidx.compose.runtime.saveable.rememberSaveable(id) { mutableIntStateOf(0) }
    var hideMastered by androidx.compose.runtime.saveable.rememberSaveable(id) { androidx.compose.runtime.mutableStateOf(false) }
    val mastered by LocalProgress.current.mastered
    val shown = all.filter { (levelFilter == 0 || it.level == levelFilter) && !(hideMastered && it.id in mastered) }
    // the first guide you're ready for: not mastered, and everything it builds on is
    val upNext = all.firstOrNull { t -> t.id !in mastered && t.prereqs.all { it in mastered } }
    ScreenBox {
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            item { Header(d.name, d.tagline, accent = color, onBack = { nav.back() }) }
            item {
                Text(
                    d.blurb,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Forge.Body,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
            if (upNext != null && levelFilter == 0) item(key = "up-next") {
                Eyebrow("Ready for you next", color, Modifier.padding(start = 20.dp, top = 10.dp, bottom = 6.dp))
                TechniqueRow(upNext, nav, Modifier.padding(horizontal = 16.dp))
                Eyebrow("All ${all.size} guides", Forge.Muted, Modifier.padding(start = 20.dp, top = 18.dp))
            }
            item(key = "mastered-count") {
                // how far through this craft you are, as a short bar rather than a big number
                val got = all.count { it.id in mastered }
                Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("$got of ${all.size} mastered".uppercase(), style = MaterialTheme.typography.labelMedium, color = Forge.Muted, modifier = Modifier.weight(1f))
                }
                LinearProgressIndicator(
                    progress = { got / all.size.coerceAtLeast(1).toFloat() },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().height(3.dp),
                    color = color, trackColor = Forge.Line, drawStopIndicator = {},
                )
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item { Tag((if (levelFilter == 0) "● All " else "All ") + all.size, if (levelFilter == 0) color else Forge.Muted) { levelFilter = 0 } }
                    (1..5).filter { lv -> all.any { it.level == lv } }.forEach { lv ->
                        item {
                            Tag(
                                (if (levelFilter == lv) "● " else "") + levelName(lv) + " " + all.count { it.level == lv },
                                if (levelFilter == lv) color else Forge.Muted,
                            ) { levelFilter = lv }
                        }
                    }
                    item { Tag(if (hideMastered) "● Hide mastered" else "Hide mastered", if (hideMastered) Forge.Mithril else Forge.Muted) { hideMastered = !hideMastered } }
                }
            }
            items(shown, key = { it.id }) { t ->
                TechniqueRow(t, nav, Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            }
            if (shown.isEmpty()) {
                item {
                    Text(
                        if (hideMastered && all.isNotEmpty()) "Everything here is mastered. Show mastered to review." else "More techniques for this path are being forged.",
                        color = Forge.Muted,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            }
        }
    }
}

/** Every technique at one level, across all disciplines, so you can find work that suits your skill. */
@Composable
fun LevelScreen(nav: Nav, level: Int) {
    val codex = LocalCodex.current
    val list = codex.techniques.filter { it.level == level }
    ScreenBox {
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            item { Header(levelName(level), "${list.size} techniques", onBack = { nav.back() }) }
            codex.disciplines.forEach { d ->
                val mine = list.filter { it.discipline == d.id }
                if (mine.isNotEmpty()) {
                    item(key = "d-" + d.id) { Eyebrow(d.name, Color(d.accent), Modifier.padding(start = 20.dp, top = 14.dp, bottom = 6.dp)) }
                    items(mine, key = { it.id }) { t -> TechniqueRow(t, nav, Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) }
                }
            }
        }
    }
}
