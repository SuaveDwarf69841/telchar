package com.telchar.codex.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.telchar.codex.data.Motion
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.telchar.codex.data.FigPath
import com.telchar.codex.data.FigText
import com.telchar.codex.data.Figure
import com.telchar.codex.data.HeatMark
import com.telchar.codex.ui.theme.Forge

/** Named colours available to content authors. Keep in sync with web/app.js. */
fun figColor(token: String?): Color = when (token) {
    "mith" -> Forge.Mithril
    "ember" -> Forge.Ember
    "gold" -> Forge.Gold
    "silver" -> Forge.Silver
    "rose" -> Forge.Rose
    "muted" -> Forge.Muted
    "faint" -> Forge.Faint
    "line" -> Forge.LineHi
    "panel" -> Forge.PanelHi
    "void" -> Forge.Void
    "ink" -> Forge.Text
    "flame" -> Color(0xFFFF6B3D)
    "steel" -> Color(0xFF7F8C99)
    "wood" -> Color(0xFF8B6A4A)
    "metal" -> Color(0xFFC9D6E3)
    "blue" -> Color(0xFF8FA8FF)
    "green" -> Color(0xFFB7E36B)
    "red" -> Color(0xFFFF6B5B)
    null -> Color.Transparent
    else -> runCatching { Color(android.graphics.Color.parseColor(token)) }.getOrDefault(Forge.Text)
}

/**
 * Draws a content diagram. With [playable], a Play control redraws it item by item, strokes
 * drawn on like a pen and fills and labels fading in, so a procedure unfolds as it would at the bench.
 */
@Composable
fun FigureView(fig: Figure, modifier: Modifier = Modifier, playable: Boolean = false) {
    val measurer = rememberTextMeasurer()
    val paths = remember(fig) {
        fig.items.map { item -> if (item is FigPath) runCatching { PathParser().parsePathString(item.d).toPath() }.getOrNull() else null }
    }
    // single-stroke paths can be drawn on; paths with several strokes fade in instead
    val drawable = remember(fig) { fig.items.map { it is FigPath && it.stroke != null && it.fill == null && Motion.contours(it.d) == 1 } }
    val n = fig.items.size.toFloat()
    val head = remember(fig) { Animatable(n) }
    val scope = rememberCoroutineScope()
    val measure = remember { PathMeasure() }
    Column(modifier) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .aspectRatio(fig.w / fig.h)
                .background(Color(0xFF060A0E), SmallPlate)
                .border(1.dp, Forge.Line, SmallPlate)
                .semantics {
                    // TalkBack reads the caption and the diagram's labels in drawing order
                    contentDescription = (listOf(fig.caption.ifBlank { "Diagram" }) + fig.items.filterIsInstance<FigText>().map { it.text }).joinToString(". ")
                },
        ) {
            val scale = size.width / fig.w
            val p = head.value
            withTransform({ scale(scale, scale, pivot = Offset.Zero) }) {
                fig.items.forEachIndexed { i, item ->
                    val shown = Motion.reveal(p, i)
                    if (shown <= 0f) return@forEachIndexed
                    when (item) {
                        is FigPath -> {
                            val full = paths[i] ?: return@forEachIndexed
                            val drawOn = shown < 1f && drawable[i]
                            val path = if (drawOn) {
                                measure.setPath(full, false)
                                // a fresh path each frame: the canvas may keep a reference until it renders
                                Path().also { measure.getSegment(0f, measure.length * shown, it, true) }
                            } else full
                            val alpha = item.opacity * (if (drawOn) 1f else shown)
                            if (item.fill != null) drawPath(path, figColor(item.fill), alpha = alpha)
                            if (item.stroke != null) drawPath(
                                path, figColor(item.stroke), alpha = alpha,
                                style = Stroke(
                                    width = item.width,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                    pathEffect = if (item.dashed) PathEffect.dashPathEffect(floatArrayOf(4f, 4f)) else null,
                                ),
                            )
                        }
                        is FigText -> {
                            // Text is laid out at the scaled size so it stays crisp.
                            val style = TextStyle(color = figColor(item.color), fontSize = (item.size / (density * fontScale)).sp, fontFamily = FontFamily.Monospace)
                            val layout = measurer.measure(item.text, style)
                            val w = layout.size.width.toFloat()
                            val h = layout.size.height.toFloat()
                            val x = when (item.anchor) { "m" -> item.x - w / 2; "e" -> item.x - w; else -> item.x }
                            drawText(layout, topLeft = Offset(x, item.y - h * 0.78f), alpha = shown)
                        }
                    }
                }
            }
        }
        if (fig.caption.isNotBlank() || playable) {
            Spacer(Modifier.height(6.dp))
            Row {
                Text(fig.caption, style = MaterialTheme.typography.labelMedium, color = Forge.Muted, modifier = Modifier.weight(1f))
                if (playable && fig.items.size > 1) {
                    Text(
                        if (head.isRunning) "■ Stop" else "▶ Play",
                        style = MaterialTheme.typography.labelLarge,
                        color = Forge.Mithril,
                        modifier = Modifier
                            .testTag("play-figure")
                            .clickable(role = androidx.compose.ui.semantics.Role.Button) {
                                scope.launch {
                                    if (head.isRunning) head.snapTo(n)
                                    else {
                                        head.snapTo(0f)
                                        head.animateTo(n, tween(Motion.durationMs(fig.items.size), easing = LinearEasing))
                                    }
                                }
                            }
                            .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                    )
                }
            }
        }
    }
}

/** Thermometer from 0 to 1200 °C with the technique's key temperatures marked. */
@Composable
fun HeatScale(marks: List<HeatMark>, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val sorted = remember(marks) { marks.sortedBy { it.tempC } }
    val maxT = maxOf(1200, (sorted.maxOfOrNull { it.tempC } ?: 0) + 100).toFloat()
    val rowH = 22.dp
    Canvas(
        modifier
            .fillMaxWidth()
            .height(rowH * sorted.size + 44.dp)
            .background(Color(0xFF060A0E), SmallPlate)
            .border(1.dp, Forge.Line, SmallPlate)
            .semantics { contentDescription = "Heat scale. " + sorted.joinToString(". ") { "${it.label}, ${it.tempC} degrees C" } }
            .padding(12.dp),
    ) {
        val barY = size.height - 14.dp.toPx()
        val w = size.width
        // gradient bar: black heat → dull red → cherry → orange → yellow-white
        val stops = listOf(0f to Color(0xFF1A2230), 0.42f to Color(0xFF3A1410), 0.55f to Color(0xFF8E1F12), 0.7f to Color(0xFFD9481C), 0.85f to Color(0xFFFF9A3D), 1f to Color(0xFFFFE8B0))
        drawRect(
            androidx.compose.ui.graphics.Brush.horizontalGradient(*stops.toTypedArray(), endX = w),
            topLeft = Offset(0f, barY), size = androidx.compose.ui.geometry.Size(w, 6.dp.toPx()),
        )
        val labelStyle = TextStyle(color = Forge.Muted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        val tickStep = if (maxT > 1400) 500 else 400
        (0..maxT.toInt() step tickStep).forEach { t ->
            val x = w * t / maxT
            val l = measurer.measure("$t°", labelStyle)
            drawText(l, topLeft = Offset((x - l.size.width / 2f).coerceIn(0f, w - l.size.width), barY + 7.dp.toPx()))
        }
        sorted.forEachIndexed { i, m ->
            val x = w * m.tempC / maxT
            val y = i * rowH.toPx() + 8.dp.toPx()
            val c = figColor(m.color)
            drawLine(c.copy(alpha = 0.6f), Offset(x, y + 6.dp.toPx()), Offset(x, barY), strokeWidth = 1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f)))
            drawCircle(c, 3.dp.toPx(), Offset(x, y + 6.dp.toPx()))
            val text = measurer.measure("${m.label} · ${m.tempC}°C", TextStyle(color = c, fontSize = 11.sp, fontFamily = FontFamily.Monospace))
            val tw = text.size.width.toFloat()
            val fitsRight = x + 7.dp.toPx() + tw <= w
            val fitsLeft = x - 7.dp.toPx() - tw >= 0f
            val tx = when {
                fitsRight -> x + 7.dp.toPx()
                fitsLeft -> x - 7.dp.toPx() - tw
                else -> (w - tw).coerceAtLeast(0f)
            }
            drawText(text, topLeft = Offset(tx, y - 1.dp.toPx()))
        }
    }
}
