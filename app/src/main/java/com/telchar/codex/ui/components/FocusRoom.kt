package com.telchar.codex.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.telchar.codex.ui.theme.Forge
import com.telchar.codex.ui.theme.Mono
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

/**
 * Forge with me: a focus room around the forge timer. A quiet smith works at the next bench (body doubling),
 * a big ring shows the time left (time blindness), a halfway eye-rest nudge, and stopping early is fine.
 * Open it from the timer bar; put FocusRoom() last in the root Box. Keep in step with web/fx.js.
 */
object Focus { var open by mutableStateOf(false) }

private val Neighbour = listOf(
    "Filing a bezel", "Annealing a coil of wire", "Sawing out a pierced panel", "Sanding a ring shank", "Fluxing a joint", "Drawing down wire",
    "Setting a cabochon", "Burnishing an edge", "Pickling a pendant", "Planishing a cuff", "Sorting jump rings", "Sharpening a graver",
)

@Composable
fun BoxScope.FocusRoom() {
    if (!Focus.open) return
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var stoppedAfter by remember { mutableStateOf<Int?>(null) }
    val endsAt = remember { ForgeTimer.endsAt }
    val mins = remember { ForgeTimer.minutes.coerceAtLeast(1) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(1000) } }
    val total = mins * 60_000L
    val left = if (stoppedAfter != null) 0L else (endsAt - now).coerceIn(0L, total)
    val elapsed = total - left
    val finished = stoppedAfter == null && left == 0L

    val hammer = rememberInfiniteTransition(label = "hammer")
    val arm by hammer.animateFloat(-28f, -28f, infiniteRepeatable(keyframes { durationMillis = 2800; -28f at 1960; 8f at 2300; -28f at 2460 }), label = "arm")

    Column(
        Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF2A1306), Color(0xFF050609)))).clickable(enabled = false) {}
            .statusBarsPadding().padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("FORGE WITH ME", fontFamily = Mono, fontSize = 11.sp, color = Forge.Muted, modifier = Modifier.weight(1f))
            Box(Modifier.size(44.dp).border(1.dp, Forge.Line).clickable { Focus.open = false }, contentAlignment = Alignment.Center) { Text("↓", color = Forge.Muted) }
        }
        // The big ring: what is left, at a glance.
        Box(Modifier.fillMaxWidth(0.7f).aspectRatio(1f), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val st = 10.dp.toPx(); val inset = st / 2
                val arc = Size(size.width - st, size.height - st)
                drawArc(Forge.Line, 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(st))
                drawArc(Forge.Ember, -90f, 360f * left / total, false, Offset(inset, inset), arc, style = Stroke(st, cap = StrokeCap.Round))
                for (i in 0 until 60) rotate(i * 6f) {
                    drawLine(Forge.Faint, Offset(center.x, st * 1.6f + if (i % 5 == 0) 0f else 4.dp.toPx()), Offset(center.x, st * 1.6f + 8.dp.toPx()), 1.2f)
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("%d:%02d".format(left / 60000, (left / 1000) % 60), fontSize = 54.sp, color = Color(0xFFFFE6C8), style = MaterialTheme.typography.displaySmall)
                Text("LEFT AT THE BENCH", fontFamily = Mono, fontSize = 11.sp, color = Forge.Muted)
            }
        }
        // The smith at the next bench, working quietly.
        Row(Modifier.fillMaxWidth().border(1.dp, Forge.Line).background(Color(0xB30B1016)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(110.dp, 64.dp)) {
                val u = size.width / 120f
                fun p(x: Float, y: Float) = Offset(x * u, y * u)
                val s = Stroke(1.6f * u, cap = StrokeCap.Round)
                drawLine(Color(0xFF8B6A4A), p(8f, 58f), p(112f, 58f), 1.6f * u)
                drawRect(Color(0xFF2A3542), p(50f, 46f), Size(24f * u, 12f * u))
                drawCircle(Forge.Silver, 6f * u, p(34f, 22f), style = s)
                drawLine(Forge.Silver, p(34f, 28f), p(34f, 46f), 1.6f * u)
                drawLine(Forge.Silver, p(34f, 46f), p(28f, 58f), 1.6f * u); drawLine(Forge.Silver, p(34f, 46f), p(40f, 58f), 1.6f * u)
                drawLine(Forge.Silver, p(34f, 32f), p(44f, 38f), 1.6f * u)
                val a = Math.toRadians((if (BenchFeelPrefs.calm) -28f else arm).toDouble() - 50.0)
                val hand = p(44f + 12f * cos(a).toFloat(), 38f + 12f * sin(a).toFloat())
                drawLine(Forge.Silver, p(44f, 38f), hand, 1.6f * u)
                drawCircle(Forge.Silver, 2.5f * u, hand)
            }
            Spacer(Modifier.size(12.dp))
            Column {
                Text("A SMITH AT THE NEXT BENCH", fontFamily = Mono, fontSize = 11.sp, color = Forge.Ember)
                Text(Neighbour[((elapsed / 240_000L).toInt() + mins) % Neighbour.size] + "…", color = Forge.Silver)
            }
        }
        val nudge = when {
            stoppedAfter != null -> "${stoppedAfter} minute${if (stoppedAfter == 1) "" else "s"} at the bench. Every one counts. Come back whenever you're ready."
            finished -> "Session complete. Stand up, roll your shoulders and shake out your hands."
            mins >= 20 && elapsed > total / 2 && elapsed < total / 2 + 20_000 -> "Halfway. Look at something across the room for 20 seconds, then carry on."
            else -> null
        }
        nudge?.let { Text(it, color = Forge.Text, modifier = Modifier.fillMaxWidth().background(Forge.Mithril.copy(alpha = 0.08f)).padding(12.dp)) }
        Spacer(Modifier.weight(1f))
        Box(
            Modifier.height(48.dp).background(Forge.Ember).clickable {
                if (stoppedAfter != null || finished) Focus.open = false
                else { stoppedAfter = ((elapsed + 59_999) / 60_000).toInt().coerceAtLeast(1); ForgeTimer.stop() }
            }.padding(horizontal = 22.dp),
            contentAlignment = Alignment.Center,
        ) { Text(if (stoppedAfter != null || finished) "CLOSE" else "DONE FOR NOW", fontFamily = Mono, color = Forge.Void, textAlign = TextAlign.Center) }
    }
}
