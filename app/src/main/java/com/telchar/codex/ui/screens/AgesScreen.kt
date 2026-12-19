package com.telchar.codex.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Arrangement
import com.telchar.codex.ui.LocalCodex
import com.telchar.codex.ui.Nav
import com.telchar.codex.ui.components.Bullet
import com.telchar.codex.ui.components.Eyebrow
import com.telchar.codex.ui.components.FigureView
import com.telchar.codex.ui.components.Header
import com.telchar.codex.ui.components.Plate
import com.telchar.codex.ui.components.ScreenBox
import com.telchar.codex.ui.components.TagRow
import com.telchar.codex.ui.theme.Forge

fun yearLabel(y: Int) = if (y < 0) "${-y} BCE" else "$y CE"

@Composable
fun AgesScreen(nav: Nav) {
    val codex = LocalCodex.current
    // Eras ignite as they scroll into view and stay lit, so history is revealed as you travel through it.
    // All lit in calm motion. Keep in step with agesLight() in web/fx.js.
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    val lit = remember { androidx.compose.runtime.mutableStateListOf<Int>() }
    val calm = com.telchar.codex.ui.components.BenchFeelPrefs.calm
    androidx.compose.runtime.LaunchedEffect(list) {
        androidx.compose.runtime.snapshotFlow { list.layoutInfo }.collect { info ->
            val reach = info.viewportStartOffset + (info.viewportEndOffset - info.viewportStartOffset) * 3 / 4
            info.visibleItemsInfo.forEach { item -> val era = item.index - 2; if (era >= 0 && item.offset < reach && era !in lit) lit.add(era) }
        }
    }
    ScreenBox {
        LazyColumn(state = list, contentPadding = PaddingValues(bottom = 24.dp)) {
            item { Header("Ages of the Craft", "${codex.eras.size} eras · timeline", accent = Forge.Gold) }
            item { StylesAtlasPlate(nav, Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) }
            if (codex.eras.isEmpty()) {
                item { Text("The chronicle is being written.", color = Forge.Muted, modifier = Modifier.padding(20.dp)) }
            }
            itemsIndexed(codex.eras) { i, e ->
                val glow by androidx.compose.animation.core.animateFloatAsState(if (calm || i in lit) 1f else 0.45f, androidx.compose.animation.core.tween(400), label = "era")
                Row(Modifier.height(IntrinsicSize.Min).padding(end = 16.dp).graphicsLayer { alpha = glow }) {
                    // timeline rail
                    Box(Modifier.width(56.dp).fillMaxHeight()) {
                        Canvas(Modifier.width(56.dp).fillMaxHeight()) {
                            val x = size.width / 2
                            drawLine(
                                Forge.Gold.copy(alpha = 0.4f),
                                Offset(x, if (i == 0) 34f else 0f),
                                Offset(x, if (i == codex.eras.lastIndex) 34f else size.height),
                                strokeWidth = 2f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
                            )
                            drawCircle(Forge.Void, 9.dp.toPx(), Offset(x, 34f))
                            drawCircle(Forge.Gold, 9.dp.toPx(), Offset(x, 34f), style = androidx.compose.ui.graphics.drawscope.Stroke(2f))
                            drawCircle(Forge.Gold, 3.dp.toPx(), Offset(x, 34f))
                        }
                    }
                    Column(Modifier.padding(vertical = 6.dp)) {
                        Plate(accent = Forge.Gold, onClick = { nav.era(e.id) }) {
                            e.figure?.let {
                                FigureView(it.copy(caption = ""))
                                Spacer(Modifier.height(10.dp))
                            }
                            Text(e.period, style = MaterialTheme.typography.labelMedium, color = Forge.Gold)
                            Spacer(Modifier.height(2.dp))
                            Text(e.name, style = MaterialTheme.typography.titleLarge, color = Forge.Text)
                            Text(e.region, style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                            Spacer(Modifier.height(6.dp))
                            Text(e.summary, style = MaterialTheme.typography.bodyMedium, color = Forge.Muted, maxLines = 3)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EraScreen(nav: Nav, id: String) {
    val codex = LocalCodex.current
    val e = codex.era(id) ?: return
    val techs = (e.techniques.mapNotNull { codex.technique(it) } +
        codex.techniques.filter { id in it.eras }).distinctBy { it.id }
    ScreenBox {
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            item { Header(e.name, e.period, accent = Forge.Gold, onBack = { nav.back() }) }
            item {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    e.figure?.let {
                        FigureView(it)
                        Spacer(Modifier.height(12.dp))
                    }
                    Text(e.region, style = MaterialTheme.typography.labelMedium, color = Forge.Muted)
                    Spacer(Modifier.height(10.dp))
                    Text(e.summary, style = MaterialTheme.typography.bodyLarge, color = Forge.Text)
                }
            }
            if (e.hallmarks.isNotEmpty()) item {
                Column(Modifier.padding(top = 20.dp)) {
                    Plate(Modifier.padding(horizontal = 16.dp), accent = Forge.Gold) {
                        Eyebrow("How to recognise it", color = Forge.Gold)
                        Spacer(Modifier.height(8.dp))
                        e.hallmarks.forEach { Bullet(it, Forge.Gold, "◆") }
                    }
                }
            }
            if (e.materials.isNotEmpty()) item {
                Eyebrow("Materials", Forge.Gold, Modifier.padding(start = 20.dp, top = 24.dp, bottom = 10.dp))
                Box(Modifier.padding(horizontal = 16.dp)) { TagRow(e.materials, Forge.Silver) }
            }
            if (e.iconic.isNotEmpty()) item {
                Column(Modifier.padding(top = 20.dp)) {
                    Plate(Modifier.padding(horizontal = 16.dp), accent = Forge.Mithril) {
                        Eyebrow("Iconic pieces & makers", color = Forge.Mithril)
                        Spacer(Modifier.height(8.dp))
                        e.iconic.forEach { Bullet(it, Forge.Mithril) }
                    }
                }
            }
            val styles = codex.stylesOf(id)
            if (styles.isNotEmpty()) {
                item { Eyebrow("Styles of this age", Forge.Gold, Modifier.padding(start = 20.dp, top = 24.dp, bottom = 10.dp)) }
                styles.forEach { st -> item(key = "style-" + st.id) { StyleRow(st, nav, Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) } }
            }
            if (techs.isNotEmpty()) {
                item { Eyebrow("Techniques of this age", Forge.Gold, Modifier.padding(start = 20.dp, top = 24.dp, bottom = 10.dp)) }
                item(key = "hands") {
                    // how many of this age's techniques your hands already know; all of them earns a line of identity
                    val mastered by com.telchar.codex.ui.LocalProgress.current.mastered
                    val got = techs.count { it.id in mastered }
                    Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp)) {
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = { got / techs.size.toFloat() },
                            modifier = Modifier.padding(bottom = 6.dp).fillMaxWidth().height(3.dp),
                            color = Forge.Gold, trackColor = Forge.Line, drawStopIndicator = {},
                        )
                        Text(
                            when {
                                got == techs.size -> "◆ You could have worked in a ${e.name} workshop"
                                got > 0 -> "Your hands know $got of ${techs.size}"
                                else -> "${techs.size} techniques · start with any of them"
                            }.uppercase(),
                            style = MaterialTheme.typography.labelSmall, color = Forge.Gold,
                        )
                    }
                }
                techs.forEach { t ->
                    item(key = t.id) { TechniqueRow(t, nav, Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) }
                }
            }
        }
    }
}
