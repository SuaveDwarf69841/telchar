package com.telchar.codex.ui.screens

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.telchar.codex.ui.LocalCodex
import com.telchar.codex.ui.LocalProgress
import com.telchar.codex.ui.Nav
import com.telchar.codex.ui.components.Header
import com.telchar.codex.ui.components.ScreenBox
import com.telchar.codex.ui.components.SmallPlate
import com.telchar.codex.ui.theme.Forge

@Composable
fun PathScreen(nav: Nav, id: String) {
    val codex = LocalCodex.current
    val mastered by LocalProgress.current.mastered
    val p = codex.path(id) ?: return
    val color = Color(p.accent)
    val steps = p.steps.mapNotNull { codex.technique(it) }
    val nextIndex = steps.indexOfFirst { it.id !in mastered }
    ScreenBox {
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            item { Header(p.name, "Learning path · ${steps.count { it.id in mastered }}/${steps.size} mastered", accent = color, onBack = { nav.back() }) }
            item {
                Text(p.blurb, style = MaterialTheme.typography.bodyLarge, color = Forge.Text.copy(alpha = 0.85f), modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            }
            // The route: one segment per step, lit when mastered, and the next step one tap away. Keep in step with pathRoute() in web/fx.js.
            item {
                androidx.compose.foundation.layout.Column(
                    Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth()
                        .border(1.dp, color.copy(alpha = 0.4f)).background(color.copy(alpha = 0.06f)).padding(12.dp),
                ) {
                    androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(2.dp)) {
                        steps.forEachIndexed { i, t ->
                            androidx.compose.foundation.layout.Box(
                                Modifier.weight(1f).height(8.dp).background(
                                    when { t.id in mastered -> color; i == nextIndex -> color.copy(alpha = 0.35f); else -> Forge.Line },
                                ),
                            )
                        }
                    }
                    androidx.compose.foundation.layout.Spacer(Modifier.height(10.dp))
                    Text("${steps.count { it.id in mastered }} OF ${steps.size} ON THE ROUTE", style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                    steps.getOrNull(nextIndex)?.let { n ->
                        Text("Next up · ${n.title} ›", style = MaterialTheme.typography.labelMedium, color = color,
                            modifier = Modifier.padding(top = 6.dp).clickable { nav.technique(n.id) }.padding(vertical = 6.dp))
                    } ?: Text("ROUTE COMPLETE", style = MaterialTheme.typography.labelSmall, color = color, modifier = Modifier.padding(top = 6.dp))
                }
            }
            itemsIndexed(steps, key = { _, t -> t.id }) { i, t ->
                val done = t.id in mastered
                val isNext = i == nextIndex
                Row(Modifier.padding(start = 16.dp, top = 4.dp), verticalAlignment = Alignment.Top) {
                    Box(
                        Modifier
                            .padding(top = 18.dp)
                            .size(28.dp)
                            .border(1.dp, if (done || isNext) color else Forge.Line, SmallPlate)
                            .background(if (done) color else Color.Transparent, SmallPlate),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (done) "✓" else "${i + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (done) Forge.Void else if (isNext) color else Forge.Muted,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Box(Modifier.weight(1f)) { TechniqueRow(t, nav, Modifier.padding(end = 16.dp, top = 2.dp, bottom = 2.dp).padding(start = 4.dp)) }
                }
                if (isNext) {
                    Text("▲ Start here", style = MaterialTheme.typography.labelSmall, color = color, modifier = Modifier.padding(start = 56.dp, bottom = 4.dp))
                }
            }
        }
    }
}
