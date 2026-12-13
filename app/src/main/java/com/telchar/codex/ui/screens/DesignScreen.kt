package com.telchar.codex.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.telchar.codex.data.ForgeSpec
import com.telchar.codex.data.Technique
import com.telchar.codex.ui.LocalCodex
import com.telchar.codex.ui.Nav
import com.telchar.codex.ui.components.Eyebrow
import com.telchar.codex.ui.components.Header
import com.telchar.codex.ui.components.Plate
import com.telchar.codex.ui.components.ScreenBox
import com.telchar.codex.ui.components.Tag
import com.telchar.codex.ui.theme.Forge

private fun mm(v: Float) = "%.1f mm".format(v)

@Composable
private fun Choice(label: String, options: List<Pair<String, String>>, chosen: String, color: Color, onPick: (String) -> Unit) {
    Eyebrow(label, Forge.Silver, Modifier.padding(start = 20.dp, top = 14.dp, bottom = 6.dp))
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(options) { (value, name) -> Tag(name, if (value == chosen) color else Forge.Muted) { onPick(value) } }
    }
}

@Composable
private fun Measure(label: String, value: Float, range: ClosedFloatingPointRange<Float>, color: Color, text: String, onChange: (Float) -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Forge.Text, modifier = Modifier.weight(1f))
            Text(text, style = MaterialTheme.typography.labelLarge, color = color)
        }
        Slider(
            value = value, onValueChange = onChange, valueRange = range,
            colors = SliderDefaults.colors(thumbColor = color, activeTrackColor = color, inactiveTrackColor = Forge.Line),
        )
    }
}

/** On a ring or setting guide: a way to start the piece in the Telchar Forge for Blender. */
@Composable
fun DesignEntry(nav: Nav, t: Technique, color: Color, modifier: Modifier = Modifier) {
    if (ForgeSpec.forTechnique(t) == null) return
    Plate(modifier.testTag("design"), accent = color, onClick = { nav.design(t.id) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Design it in the Forge", style = MaterialTheme.typography.titleMedium, color = Forge.Text)
                Text("Set size, metal and stone, then send it to Blender", style = MaterialTheme.typography.labelMedium, color = Forge.Muted)
            }
            Text("Design ›", style = MaterialTheme.typography.labelLarge, color = color)
        }
    }
}

/** Sets up a starting piece from a guide and sends it to the Telchar Forge add-on as a .tpiece file. */
@Composable
fun DesignScreen(nav: Nav, id: String) {
    val codex = LocalCodex.current
    val ctx = LocalContext.current
    val t = codex.technique(id) ?: return
    val preset = remember(id) { ForgeSpec.forTechnique(t) } ?: return
    var spec by remember(id) { mutableStateOf(preset) }
    val color = codex.discipline(t.discipline)?.accent?.let(::Color) ?: Forge.Mithril

    ScreenBox {
        LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
            item { Header("Design in the Forge", t.title, accent = color, onBack = { nav.back() }) }
            item {
                Text(
                    "Start this piece in Telchar Forge for Blender. Set the basics here, send the file to your computer and open it from the Forge panel. Everything stays editable there.",
                    style = MaterialTheme.typography.bodyMedium, color = Forge.Muted, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }
            item {
                Plate(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), accent = color) {
                    Eyebrow("The piece", color = color)
                    Spacer(Modifier.height(6.dp))
                    Text("US ${"%.2f".format(spec.us).trimEnd('0').trimEnd('.')} · Ø ${mm(spec.diameter)} inside", style = MaterialTheme.typography.titleMedium, color = Forge.Text)
                    Text(
                        "${spec.metal} · about ${"%.1f".format(spec.shankGrams())} g of shank" + (spec.stone?.let { " · ${it.gem} ${it.shape} ${mm(it.size)}" } ?: ""),
                        style = MaterialTheme.typography.labelMedium, color = Forge.Muted,
                    )
                }
            }
            item { Measure("Ring size (US)", spec.us, 3f..13f, color, "%.2f".format(spec.us)) { spec = spec.copy(us = (it * 4).toInt() / 4f) } }
            item { Choice("Metal", ForgeSpec.metals.map { it to it }, spec.metal, color) { spec = spec.copy(metal = it) } }
            item { Choice("Profile", ForgeSpec.profiles, spec.profile, color) { spec = spec.copy(profile = it) } }
            item { Measure("Width at the top", spec.widthTop, 1f..12f, color, mm(spec.widthTop)) { spec = spec.copy(widthTop = it) } }
            item { Measure("Width at the back", spec.widthBottom, 1f..12f, color, mm(spec.widthBottom)) { spec = spec.copy(widthBottom = it) } }
            item { Measure("Thickness at the top", spec.thickTop, 0.8f..4f, color, mm(spec.thickTop)) { spec = spec.copy(thickTop = it) } }
            item { Measure("Thickness at the back", spec.thickBottom, 0.8f..4f, color, mm(spec.thickBottom)) { spec = spec.copy(thickBottom = it) } }
            spec.stone?.let { st ->
                item { Choice("Stone", ForgeSpec.gems.map { it to it }, st.gem, color) { spec = spec.copy(stone = st.copy(gem = it)) } }
                item { Choice("Shape", ForgeSpec.shapes.map { it to it.replaceFirstChar(Char::uppercase) }, st.shape, color) { spec = spec.copy(stone = st.copy(shape = it)) } }
                item { Measure("Stone width", st.size, 1f..15f, color, mm(st.size)) { spec = spec.copy(stone = st.copy(size = (it * 10).toInt() / 10f)) } }
                item { Choice("Setting", ForgeSpec.heads, st.head, color) { spec = spec.copy(stone = st.copy(head = it)) } }
            }
            item {
                Spacer(Modifier.height(16.dp))
                Plate(Modifier.padding(horizontal = 16.dp).testTag("send-forge"), accent = Forge.Mithril, onClick = { com.telchar.codex.ui.components.shareForgeSpec(ctx, spec) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Send to the Forge", style = MaterialTheme.typography.titleMedium, color = Forge.Text)
                            Text("Shares ${spec.from}.tpiece: email it, or save it to Drive", style = MaterialTheme.typography.labelMedium, color = Forge.Muted)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("Send ›", style = MaterialTheme.typography.labelLarge, color = Forge.Mithril)
                    }
                }
            }
        }
    }
}
