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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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

@Composable
fun FigureView(fig: Figure, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val paths = remember(fig) {
        fig.items.map { item -> if (item is FigPath) runCatching { PathParser().parsePathString(item.d).toPath() }.getOrNull() else null }
    }
    Column(modifier) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .aspectRatio(fig.w / fig.h)
                .background(Color(0xFF060A0E), SmallPlate)
                .border(1.dp, Forge.Line, SmallPlate),
        ) {
            val scale = size.width / fig.w
            withTransform({ scale(scale, scale, pivot = Offset.Zero) }) {
                fig.items.forEachIndexed { i, item ->
                    when (item) {
                        is FigPath -> {
                            val path = paths[i] ?: return@forEachIndexed
                            if (item.fill != null) drawPath(path, figColor(item.fill), alpha = item.opacity)
                            if (item.stroke != null) drawPath(
                                path, figColor(item.stroke), alpha = item.opacity,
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
                            drawText(layout, topLeft = Offset(x, item.y - h * 0.78f))
                        }
                    }
                }
            }
        }
        if (fig.caption.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(fig.caption, style = MaterialTheme.typography.labelMedium, color = Forge.Muted)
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
