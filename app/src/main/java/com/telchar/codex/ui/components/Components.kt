package com.telchar.codex.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import com.telchar.codex.ui.theme.pressClick
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.telchar.codex.ui.theme.Forge

/** Chamfered "hologram plate" shape used across the app. */
val PlateShape = CutCornerShape(topStart = 0.dp, topEnd = 14.dp, bottomEnd = 0.dp, bottomStart = 14.dp)
val SmallPlate = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp)

/** Faint blueprint grid drawn behind screens. */
fun Modifier.blueprintGrid(step: Dp = 28.dp, color: Color = Forge.Line.copy(alpha = 0.35f)) =
    drawBehind {
        val s = step.toPx()
        var x = 0f
        while (x < size.width) {
            drawLine(color, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            x += s
        }
        var y = 0f
        while (y < size.height) {
            drawLine(color, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            y += s
        }
    }

@Composable
fun Plate(
    modifier: Modifier = Modifier,
    accent: Color = Forge.Mithril,
    onClick: (() -> Unit)? = null,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val base = modifier
        .fillMaxWidth()
        // a faint wash of the plate's own colour, fading into the panel: cards read by craft at a glance
        .background(
            Brush.linearGradient(
                0f to androidx.compose.ui.graphics.lerp(Forge.PanelHi, accent, 0.09f),
                0.55f to Forge.Panel,
                1f to androidx.compose.ui.graphics.lerp(Forge.Panel, Forge.Void, 0.4f),
            ),
            PlateShape,
        )
        .machinedEdge()
        .cornerWedge(accent)
        // Light on the metal: a warm corner glow in the plate's accent and a soft top sheen.
        .background(Brush.radialGradient(listOf(accent.copy(alpha = 0.09f), Color.Transparent), center = androidx.compose.ui.geometry.Offset.Zero, radius = 900f), PlateShape)
        .background(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.035f), 0.38f to Color.Transparent), PlateShape)
        .border(1.dp, Brush.linearGradient(listOf(accent.copy(alpha = 0.55f), Forge.Line, Forge.Line)), PlateShape)
        .hudCorner(accent)
    Column(
        // clipped first, so the press ripple follows the chamfered corners instead of spilling past them
        modifier = (if (onClick != null) base.clip(PlateShape).pressClick(onClick = onClick) else base).padding(padding),
        content = content,
    )
}

/** A one-pixel highlight along the top edge and a shade along the bottom, like light catching machined steel. */
private fun Modifier.machinedEdge() = drawBehind {
    val px = 1.dp.toPx()
    val cut = 14.dp.toPx()
    drawRect(Color.White.copy(alpha = 0.06f), Offset(0f, 0f), androidx.compose.ui.geometry.Size(size.width - cut, px))
    drawRect(Color.Black.copy(alpha = 0.35f), Offset(cut, size.height - px), androidx.compose.ui.geometry.Size(size.width - cut, px))
}

/** The plate's cut top-right corner holds a small lit wedge of its colour, like an inlaid enamel chip. */
private fun Modifier.cornerWedge(accent: Color) = drawWithContent {
    drawContent()
    val c = 14.dp.toPx()
    val tri = androidx.compose.ui.graphics.Path().apply { moveTo(size.width - c, 0f); lineTo(size.width, 0f); lineTo(size.width, c); close() }
    // the plate's shape cuts this corner away; the wedge fills the gap with a lit chip of colour
    drawPath(tri, accent.copy(alpha = 0.85f))
}

/** A short HUD bracket in the plate's top-left corner: a quiet cue of which colour, and so which craft, a card belongs to. */
private fun Modifier.hudCorner(accent: Color) = drawBehind {
    val len = 14.dp.toPx()
    val w = 2.dp.toPx()
    drawRect(accent, Offset.Zero, androidx.compose.ui.geometry.Size(len, w))
    drawRect(accent, Offset.Zero, androidx.compose.ui.geometry.Size(w, len * 0.6f))
}

/** Small mono label with a leading tick, e.g. "// TOOLS". */
@Composable
fun Eyebrow(text: String, color: Color = Forge.Mithril, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        // a small glowing gem, cut on the diagonal
        Canvas(Modifier.size(8.dp)) {
            val h = size.width / 2
            val gem = androidx.compose.ui.graphics.Path().apply { moveTo(h, 0f); lineTo(size.width, h); lineTo(h, size.height); lineTo(0f, h); close() }
            drawCircle(color.copy(alpha = 0.25f), radius = size.width * 0.9f)
            drawPath(gem, color)
        }
        Spacer(Modifier.width(8.dp))
        Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, color = color)
    }
}

@Composable
fun SectionTitle(title: String, sub: String? = null, accent: Color = Forge.Mithril) {
    Column(Modifier.padding(top = 8.dp, bottom = 6.dp)) {
        Eyebrow(sub ?: "", color = accent)
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = Forge.Text)
            Spacer(Modifier.width(12.dp))
            // a hairline that trails off to the right, so each section reads as a ruled heading
            Box(Modifier.weight(1f).padding(end = 16.dp).height(1.dp).background(Brush.horizontalGradient(listOf(Forge.Line, Color.Transparent))))
        }
    }
}

@Composable
fun Tag(text: String, color: Color = Forge.Mithril, onClick: (() -> Unit)? = null) {
    val m = Modifier
        .border(1.dp, color.copy(alpha = 0.5f), SmallPlate)
        // lit glass: brighter at the top, with a one-pixel highlight along the upper edge
        .background(Brush.verticalGradient(listOf(color.copy(alpha = 0.15f), color.copy(alpha = 0.04f))), SmallPlate)
        .drawBehind { drawRect(Color.White.copy(alpha = 0.07f), Offset(0f, 1f), androidx.compose.ui.geometry.Size(size.width - 8.dp.toPx(), 1.dp.toPx())) }
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = color,
        modifier = (if (onClick != null) m.clip(SmallPlate).pressClick(plate = false, onClick = onClick) else m)
            // a tappable tag is about 40dp tall, so it is easy to hit with a gloved or dusty finger
            .padding(horizontal = 12.dp, vertical = if (onClick != null) 12.dp else 6.dp),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagRow(items: List<String>, color: Color = Forge.Mithril, onClick: ((String) -> Unit)? = null) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { item -> Tag(item, color, onClick?.let { { it(item) } }) }
    }
}

/** Five-pip mastery meter. */
@Composable
fun LevelPips(level: Int, color: Color = Forge.Ember) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(5) { i ->
            Box(
                Modifier
                    .size(width = 12.dp, height = 5.dp)
                    .background(if (i < level) Brush.verticalGradient(listOf(androidx.compose.ui.graphics.lerp(color, Color.White, 0.35f), color)) else Brush.verticalGradient(listOf(Forge.Line, Forge.Line)), RoundedCornerShape(1.dp)),
            )
        }
    }
}

fun levelName(level: Int) = when (level) {
    1 -> "Apprentice"
    2 -> "Journeyman"
    3 -> "Craftsman"
    4 -> "Master"
    else -> "Grandmaster"
}

/** A hexagonal glyph badge. */
@Composable
fun HexBadge(glyph: String, color: Color, size: Dp = 46.dp) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = this.size.minDimension / 2f
            val c = center
            val path = androidx.compose.ui.graphics.Path()
            for (i in 0..5) {
                val a = Math.toRadians((60 * i - 90).toDouble())
                val p = Offset(c.x + r * 0.95f * Math.cos(a).toFloat(), c.y + r * 0.95f * Math.sin(a).toFloat())
                if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
            }
            path.close()
            // a glowing face and a metal rim in the badge's own colour, bright at the top-left bevel
            drawPath(path, Brush.radialGradient(listOf(color.copy(alpha = 0.32f), color.copy(alpha = 0.05f)), center = Offset(c.x, c.y - r * 0.3f), radius = r * 1.2f))
            drawPath(path, Brush.linearGradient(listOf(Color.White, color, androidx.compose.ui.graphics.lerp(color, Color.Black, 0.55f), color), Offset.Zero, Offset(this.size.width, this.size.height)), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.8.dp.toPx()))
        }
        Text(glyph, color = color, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun ScreenBox(content: @Composable BoxScope.() -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Forge.Void)
            .then(if (com.telchar.codex.data.Comfort.plainBackground.value) Modifier else Modifier.blueprintGrid())
            .forgeLight(),
        content = content,
    )
}

/**
 * The page is lit from above by the forge: a warm ember glow top-left and a cool mithril one
 * top-right. Kept faint, so it sets the mood without lowering text contrast.
 */
fun Modifier.forgeLight() = drawBehind {
    val r = size.width * 1.1f
    drawRect(Brush.radialGradient(listOf(Forge.Ember.copy(alpha = 0.12f), Color.Transparent), center = Offset(size.width * 0.08f, -r * 0.15f), radius = r * 0.75f))
    drawRect(Brush.radialGradient(listOf(Forge.Mithril.copy(alpha = 0.09f), Color.Transparent), center = Offset(size.width * 1.05f, 0f), radius = r * 0.7f))
}

/** Brushed-metal fill for the wordmark: bright at the top, a darker band through the middle, bright again below. */
val MetalBrush = Brush.verticalGradient(
    0f to Color(0xFFF6F9FC), 0.42f to Color(0xFFD3DCE4), 0.58f to Color(0xFF93A1AE), 1f to Color(0xFFE3EAF0),
)

@Composable
fun Bullet(text: String, color: Color = Forge.Mithril, mark: String = "▸") {
    Row(Modifier.padding(vertical = 5.dp)) {
        Text(mark, color = color, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, modifier = Modifier.width(22.dp))
        Text(text, color = Forge.Body, style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * A titled block that starts folded when it holds a lot, so a long page shows its outline first and
 * you open only the part you need. The header always shows how many entries wait inside.
 */
@Composable
fun Foldable(
    title: String,
    count: Int,
    color: Color,
    modifier: Modifier = Modifier,
    startOpen: Boolean = count <= 3,
    content: @Composable ColumnScope.() -> Unit,
) {
    var open by androidx.compose.runtime.saveable.rememberSaveable(title) { androidx.compose.runtime.mutableStateOf(startOpen) }
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = if (open) "Fold" else "Open") { open = !open }
                .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Eyebrow(title, color = color, modifier = Modifier.weight(1f))
            Text(
                if (open) "$count  ▴" else "$count  ▾",
                style = MaterialTheme.typography.labelLarge,
                color = if (open) Forge.Muted else color,
            )
        }
        androidx.compose.animation.AnimatedVisibility(open) { Column(content = content) }
    }
}

/** A hairline that fills as you scroll down a long page, so you always know how far through you are. */
@Composable
fun ReadingProgress(state: androidx.compose.foundation.lazy.LazyListState, color: Color, modifier: Modifier = Modifier) {
    val fraction by androidx.compose.runtime.remember(state) {
        androidx.compose.runtime.derivedStateOf {
            val info = state.layoutInfo
            val total = info.totalItemsCount
            if (total <= 1) 0f else {
                val last = info.visibleItemsInfo.lastOrNull()
                val atEnd = last != null && last.index == total - 1 && last.offset + last.size <= info.viewportEndOffset
                if (atEnd) 1f else (state.firstVisibleItemIndex.toFloat() / (total - 1)).coerceIn(0f, 1f)
            }
        }
    }
    Box(modifier.fillMaxWidth().height(2.dp).background(Forge.Line.copy(alpha = 0.6f))) {
        Box(Modifier.fillMaxWidth(fraction).height(2.dp).background(Brush.horizontalGradient(listOf(color.copy(alpha = 0.5f), color))))
    }
}
