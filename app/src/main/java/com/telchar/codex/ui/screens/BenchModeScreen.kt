package com.telchar.codex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.telchar.codex.ui.LocalCodex
import com.telchar.codex.ui.LocalProgress
import com.telchar.codex.ui.Nav
import com.telchar.codex.ui.components.Eyebrow
import com.telchar.codex.ui.components.FigureView
import com.telchar.codex.ui.components.Header
import com.telchar.codex.ui.components.Plate
import com.telchar.codex.ui.components.ScreenBox
import com.telchar.codex.ui.theme.Forge
import com.telchar.codex.ui.theme.Mono

/**
 * One step at a time in large type, with the screen kept awake, for following a technique with
 * the phone propped up at the bench and your hands full.
 */
@Composable
fun BenchModeScreen(nav: Nav, id: String) {
    val codex = LocalCodex.current
    val progress = LocalProgress.current
    val t = codex.technique(id) ?: return
    val d = codex.disciplines.firstOrNull { it.id == t.discipline }
    val color = d?.let { Color(it.accent) } ?: Forge.Mithril
    val checks by progress.stepChecks
    // start at the first step not yet ticked
    var i by rememberSaveable(id) { mutableIntStateOf(t.steps.indices.firstOrNull { "${t.id}#$it" !in checks } ?: 0) }
    val mastered by progress.mastered

    val view = LocalView.current
    DisposableEffect(view) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }

    ScreenBox {
        Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            Header(t.title, "At the bench", accent = color, onBack = { nav.back() })
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                LinearProgressIndicator(progress = { (i + 1) / t.steps.size.coerceAtLeast(1).toFloat() }, modifier = Modifier.fillMaxWidth().height(4.dp), color = color, trackColor = Forge.Line, drawStopIndicator = {})
                if (i < t.steps.size) {
                    val s = t.steps[i]
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Step ${i + 1} of ${t.steps.size}", style = MaterialTheme.typography.labelLarge.copy(fontFamily = Mono), color = color, modifier = Modifier.weight(1f))
                        val left = t.steps.size - i - 1
                        Text(if (left == 0) "last one" else "$left to go", style = MaterialTheme.typography.labelMedium, color = Forge.Muted)
                    }
                    Plate(Modifier.fillMaxWidth().heightIn(min = 260.dp), accent = color) {
                        Text(s.title, style = MaterialTheme.typography.headlineSmall, color = Forge.Text)
                        Spacer(Modifier.height(14.dp))
                        Text(s.detail, style = MaterialTheme.typography.titleLarge.copy(lineHeight = 30.sp), color = Forge.Body)
                        t.figures.getOrNull(s.figure)?.let { Spacer(Modifier.height(14.dp)); FigureView(it, playable = true) }
                    }
                    if (t.safety.isNotEmpty() && i == 0) {
                        Plate(accent = Forge.Rose) {
                            Eyebrow("Before you start", Forge.Rose)
                            Spacer(Modifier.height(6.dp))
                            t.safety.forEach { Text("• $it", style = MaterialTheme.typography.bodyLarge, color = Forge.Text) }
                        }
                    }
                } else {
                    Plate(accent = Forge.Gold) {
                        Eyebrow("All steps done", Forge.Gold)
                        Spacer(Modifier.height(6.dp))
                        Text(t.title, style = MaterialTheme.typography.headlineSmall, color = Forge.Text)
                    }
                    if (t.id !in mastered) Plate(accent = Forge.Mithril, onClick = { progress.toggleMastered(t.id) }) {
                        Text("Mark it mastered", style = MaterialTheme.typography.titleLarge, color = Forge.Mithril)
                    }
                    Plate(accent = Forge.Silver, onClick = { i = 0 }) { Text("Start again", style = MaterialTheme.typography.titleMedium, color = Forge.Silver) }
                }
            }
        }
        // the step buttons stay pinned at the bottom, within thumb reach, however long the step is
        if (i < t.steps.size) Row(
            Modifier.fillMaxWidth().background(Forge.Deep).padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Plate(Modifier.weight(1f), accent = Forge.Silver, onClick = { if (i > 0) i-- }) {
                Text("‹ Back", style = MaterialTheme.typography.titleLarge, color = if (i > 0) Forge.Silver else Forge.Faint)
            }
            Plate(Modifier.weight(2f), accent = color, onClick = {
                if ("${t.id}#$i" !in checks) progress.toggleStep(t.id, i)
                com.telchar.codex.ui.components.buzz(view.context, long = false)
                i++
            }) { Text(if (i + 1 < t.steps.size) "Done, next ›" else "Done ✓", style = MaterialTheme.typography.titleLarge, color = color) }
        }
        }
    }
}
