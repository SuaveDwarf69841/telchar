package com.telchar.codex.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.telchar.codex.ui.LocalCodex
import com.telchar.codex.ui.LocalProgress
import com.telchar.codex.ui.theme.Forge
import kotlinx.coroutines.delay

/**
 * A game-style "system window": a dark holographic panel with glowing corner brackets,
 * faint scan lines and a framed title, used for the smith's status and quests.
 */
@Composable
fun SystemWindow(title: String, modifier: Modifier = Modifier, accent: Color = Forge.Mithril, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0xEB0E202C), Color(0xF2070E14))))
            .border(1.dp, accent.copy(alpha = 0.55f))
            .drawBehind {
                var y = 0f
                while (y < size.height) { drawLine(accent.copy(alpha = 0.035f), Offset(0f, y), Offset(size.width, y), 1f); y += 3.dp.toPx() }
                val i = 4.dp.toPx(); val l = 14.dp.toPx(); val w = 2.dp.toPx()
                listOf(Offset(i, i) to Offset(1f, 1f), Offset(size.width - i, i) to Offset(-1f, 1f),
                    Offset(i, size.height - i) to Offset(1f, -1f), Offset(size.width - i, size.height - i) to Offset(-1f, -1f)).forEach { (o, d) ->
                    drawLine(accent, o, Offset(o.x + d.x * l, o.y), w); drawLine(accent, o, Offset(o.x, o.y + d.y * l), w)
                }
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        SystemTitle(title, accent)
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
fun SystemTitle(title: String, accent: Color = Forge.Mithril) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, accent))))
        Text(
            title.uppercase(), color = accent, letterSpacing = 4.sp, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp).border(1.dp, accent).background(accent.copy(alpha = 0.08f)).padding(horizontal = 10.dp, vertical = 3.dp),
        )
        Box(Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(accent, Color.Transparent))))
    }
}

/** The rank letter, glowing like hot metal inside a hexagon. */
@Composable
fun RankHex(letter: String, modifier: Modifier = Modifier.size(74.dp, 84.dp)) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            val p = Path().apply { moveTo(w / 2, 0f); lineTo(w, h * .25f); lineTo(w, h * .75f); lineTo(w / 2, h); lineTo(0f, h * .75f); lineTo(0f, h * .25f); close() }
            drawPath(p, Brush.radialGradient(listOf(Color(0xFF4A1D08), Color(0xFF140804)), center = Offset(w / 2, h * .4f), radius = w * .7f))
            drawPath(p, Forge.Ember.copy(alpha = 0.35f), style = Stroke(6.dp.toPx()))
            drawPath(p, Forge.Ember, style = Stroke(2.dp.toPx()))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(letter, color = Color(0xFFFFD9A8), fontSize = 40.sp, fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.headlineLarge.copy(shadow = androidx.compose.ui.graphics.Shadow(Forge.Ember, blurRadius = 18f)))
            Text("RANK", color = Forge.Ember, fontSize = 9.sp, letterSpacing = 2.sp)
        }
    }
}

/**
 * Watches the mastered skills and shows a system message for each new one, and a
 * full-screen rank-up when the smith climbs a rank. Place it over the whole app.
 */
@Composable
fun BoxScope.SystemAlerts() {
    val codex = LocalCodex.current
    val progress = LocalProgress.current
    val mastered by progress.mastered
    val tree = codex.tree ?: return
    val discIds = remember(codex) { codex.disciplines.map { it.id } }
    fun standing(m: Set<String>) = tree.standing(m, { codex.technique(it)?.discipline }, discIds)
    var last by remember { mutableStateOf(mastered) }
    var toast by remember { mutableStateOf<Pair<String, String>?>(null) }
    var rankUp by remember { mutableStateOf<com.telchar.codex.data.SkillTree.Standing?>(null) }
    LaunchedEffect(mastered) {
        val added = mastered - last
        val before = standing(last)
        last = mastered
        val id = added.firstOrNull() ?: return@LaunchedEffect
        val after = standing(mastered)
        toast = (codex.technique(id)?.title ?: id) to "Lv. ${before.mastered} → Lv. ${after.mastered}"
        if (after.index > before.index) rankUp = after
        delay(2800)
        toast = null
    }
    AnimatedVisibility(
        toast != null, Modifier.align(Alignment.TopCenter).padding(horizontal = 20.dp, vertical = 48.dp),
        enter = fadeIn() + slideInVertically { -it / 3 }, exit = fadeOut() + slideOutVertically { -it / 3 },
    ) {
        val t = toast ?: ("" to "")
        Column(Modifier.fillMaxWidth().background(Color(0xF5071016)).border(1.dp, Forge.Mithril).padding(horizontal = 14.dp, vertical = 12.dp)) {
            SystemTitle("System")
            Spacer(Modifier.height(8.dp))
            Text("Skill mastered · ${t.first}", color = Forge.Text, style = MaterialTheme.typography.bodyLarge)
            Text(t.second.uppercase(), color = Forge.Muted, style = MaterialTheme.typography.labelSmall)
        }
    }
    rankUp?.let { s ->
        val pop = remember(s) { Animatable(0.3f) }
        LaunchedEffect(s) { pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow)) }
        Column(
            Modifier.fillMaxSize()
                .background(Brush.radialGradient(listOf(Color(0xF23C1808), Color(0xF7040609))))
                .clickable(remember { MutableInteractionSource() }, null) { rankUp = null },
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Text("RANK UP", color = Forge.Mithril, letterSpacing = 8.sp, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(
                s.rank.letter, color = Color(0xFFFFE2B8), fontSize = 120.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.scale(pop.value),
                style = MaterialTheme.typography.displayLarge.copy(shadow = androidx.compose.ui.graphics.Shadow(Color(0xFFFF6B3D), blurRadius = 60f)),
            )
            Text(s.rank.name, color = Forge.Text, style = MaterialTheme.typography.headlineSmall)
            Text(s.next?.let { "Next: Rank ${it.letter} · ${it.name}" } ?: "The grid is complete.", color = Forge.Muted, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(24.dp))
            Text("TAP TO CONTINUE", color = Forge.Faint, letterSpacing = 3.sp, fontSize = 11.sp)
        }
    }
}
