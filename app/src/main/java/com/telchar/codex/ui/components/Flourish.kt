package com.telchar.codex.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.telchar.codex.data.Term
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.telchar.codex.ui.theme.Forge
import com.telchar.codex.ui.theme.Mono
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Short craft sayings for the Hall, one a day. Keep in step with WORDS in web/fx.js. */
val BenchWords = listOf(
    "Measure twice, saw once.", "Clean metal takes solder; dirty metal takes time.", "Let the file cut on the push stroke.",
    "Heat the work, not the solder.", "A sharp graver is a safe graver.", "Anneal before it fights you.",
    "Small, even blows move more metal than one big one.", "Fit the joint first. Solder only fills a good fit.",
    "Polish removes metal: be sure before you buff.", "Rest your eyes every half hour.", "A finished small piece beats a perfect plan.",
    "Pickle is patient. So are you.", "Saw with the whole blade, not the middle inch.", "The bench pin is your third hand.",
    "Mark it, check it, then cut it.", "Every master kept a scrap box.", "Quench the work, never the tool.",
    "Slow is smooth, smooth is fast.", "Ten minutes at the bench still counts.", "Write down what went wrong. That is your next lesson.",
)

/** Today's bench word under the Hall's title, with a hairline above it. */
@Composable
fun BenchWord(modifier: Modifier = Modifier, terms: List<Term> = emptyList(), onOpen: (Term) -> Unit = {}) {
    val now = System.currentTimeMillis()
    val day = ((now + TimeZone.getDefault().getOffset(now)) / 86_400_000L).toInt()
    val saying = BenchWords[day.mod(BenchWords.size)]
    // The saying's craft word (solder, pickle, graver, bench pin...) opens its definition in place.
    val hit = remember(saying, terms) { benchTerm(saying, terms) }
    var open by remember(saying) { mutableStateOf(false) }
    Column(modifier.fillMaxWidth().padding(top = 12.dp).drawBehind { drawLine(Forge.Line, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) }.padding(top = 8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
            Text("BENCH WORD", fontFamily = Mono, fontSize = 10.sp, letterSpacing = 0.8.sp, color = Forge.Ember, modifier = Modifier.padding(top = 3.dp))
            if (hit == null) {
                Text(saying, style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic, color = Forge.Silver)
            } else {
                val (term, range) = hit
                val text = buildAnnotatedString {
                    append(saying.substring(0, range.first))
                    withStyle(SpanStyle(color = if (open) Forge.Ember else Forge.Text, textDecoration = TextDecoration.Underline)) { append(saying.substring(range.first, range.last + 1)) }
                    append(saying.substring(range.last + 1))
                }
                Text(
                    text, style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic, color = Forge.Silver,
                    modifier = Modifier.clickable(onClickLabel = "Define ${term.term}") { open = !open },
                )
            }
        }
        if (hit != null) AnimatedVisibility(open) {
            val term = hit.first
            Column(
                Modifier.padding(top = 8.dp).fillMaxWidth().background(Forge.Ember.copy(alpha = 0.07f))
                    .drawBehind { drawLine(Forge.Ember, Offset.Zero, Offset(0f, size.height), 2.dp.toPx()) }.padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(
                    buildAnnotatedString { withStyle(SpanStyle(color = Forge.Text, fontWeight = FontWeight.SemiBold)) { append(term.term) }; append("  " + term.definition) },
                    style = MaterialTheme.typography.bodyMedium, color = Forge.Silver,
                )
                Text(
                    "OPEN IN GLOSSARY \u203A", fontFamily = Mono, fontSize = 11.sp, letterSpacing = 0.6.sp, color = Forge.Ember,
                    modifier = Modifier.padding(top = 6.dp).clickable { onOpen(term) },
                )
            }
        }
    }
}

/** The first Glossary term the saying mentions, allowing "Anneal" for "Annealing", with where it sits. */
private fun benchTerm(saying: String, terms: List<Term>): Pair<Term, IntRange>? {
    var best: Pair<Term, IntRange>? = null
    for (t in terms) {
        val stem = t.term.lowercase().replace(Regex("(ing|ed|e)$"), "")
        if (stem.length < 3) continue
        val m = Regex("\\b" + Regex.escape(stem) + "\\w*", RegexOption.IGNORE_CASE).find(saying) ?: continue
        val b = best
        if (b == null || m.range.first < b.second.first || (m.range.first == b.second.first && m.range.last > b.second.last)) best = t to m.range
    }
    return best
}

/** An engraved sigil that turns slowly behind the Hall's title. Static in calm motion. */
@Composable
fun HeroSigil(modifier: Modifier = Modifier) {
    val turn = rememberInfiniteTransition(label = "sigil")
    val a by turn.animateFloat(0f, 360f, infiniteRepeatable(tween(60_000, easing = LinearEasing)), label = "a")
    val glow by turn.animateFloat(0.75f, 1f, infiniteRepeatable(tween(1600), RepeatMode.Reverse), label = "g")
    val spin = if (BenchFeelPrefs.calm) 0f else a
    Canvas(modifier.size(170.dp).alpha(0.32f)) {
        val c = center; val u = size.minDimension / 100f
        fun hex(r: Float) = Path().apply {
            for (i in 0..5) { val t = PI / 3 * i - PI / 2; val x = c.x + r * u * cos(t).toFloat(); val y = c.y + r * u * sin(t).toFloat(); if (i == 0) moveTo(x, y) else lineTo(x, y) }
            close()
        }
        rotate(spin) { drawCircle(Forge.Mithril, 46 * u, style = Stroke(0.6f * u, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2 * u, 5 * u)))) }
        rotate(-spin * 0.66f) { drawCircle(Forge.Line, 38 * u, style = Stroke(0.8f * u, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14 * u, 6 * u)))) }
        drawPath(hex(30f), Forge.Mithril.copy(alpha = 0.5f), style = Stroke(1f * u))
        drawPath(hex(20f), Forge.Mithril.copy(alpha = 0.5f), style = Stroke(1f * u))
        val g = Path().apply { moveTo(c.x, c.y - 9 * u); lineTo(c.x + 6 * u, c.y); lineTo(c.x, c.y + 9 * u); lineTo(c.x - 6 * u, c.y); close() }
        drawPath(g, Forge.Ember.copy(alpha = if (BenchFeelPrefs.calm) 1f else glow))
    }
}
