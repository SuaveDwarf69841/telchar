package com.telchar.codex.ui.forge

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.telchar.codex.ui.components.Bullet
import com.telchar.codex.ui.components.Eyebrow
import com.telchar.codex.ui.components.FigureView
import com.telchar.codex.ui.components.Header
import com.telchar.codex.ui.components.Plate
import com.telchar.codex.ui.components.ScreenBox
import com.telchar.codex.ui.components.SmallPlate
import com.telchar.codex.ui.theme.Forge
import com.telchar.codex.ui.theme.Mono
import org.json.JSONArray
import org.json.JSONObject
import java.text.DateFormat
import java.util.Date
import kotlin.math.max
import kotlin.math.roundToInt

private data class SavedDesign(val name: String, val time: Long, val design: Design)

private class ForgeStore(context: Context) {
    private val prefs = context.getSharedPreferences("telchar_forge", Context.MODE_PRIVATE)
    fun current(): Design = prefs.getString("current", null)?.let { runCatching { Design.fromJson(JSONObject(it)) }.getOrNull() } ?: Design()
    fun saveCurrent(d: Design) = prefs.edit().putString("current", d.toJson().toString()).apply()
    fun saved(): List<SavedDesign> = runCatching {
        val arr = JSONArray(prefs.getString("saved", "[]"))
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            SavedDesign(o.getString("name"), o.getLong("time"), Design.fromJson(o.getJSONObject("design")))
        }
    }.getOrDefault(emptyList())
    fun writeSaved(list: List<SavedDesign>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("name", it.name).put("time", it.time).put("design", it.design.toJson())) }
        prefs.edit().putString("saved", arr.toString()).apply()
    }
}

@Composable
fun ForgeScreen() {
    val context = LocalContext.current
    val store = remember { ForgeStore(context.applicationContext) }
    var d by remember { mutableStateOf(store.current()) }
    val saved = remember { mutableStateListOf<SavedDesign>().apply { addAll(store.saved()) } }
    LaunchedEffect(d) { store.saveCurrent(d) }
    if (d.mode == "studio") {
        StudioScreen(onMode = { d = d.copy(mode = it) })
        return
    }
    val r = remember(d) { d.compute() }
    val fig = remember(d, r) { if (d.mode == "ring3d") null else d.draw(r) }
    val r3 = remember(d) { if (d.mode == "ring3d") d.compute3() else null }
    val cam = remember { mutableStateOf(Cam()) }
    // frame each piece when it changes
    LaunchedEffect(d.piece, d.mode) { cam.value = Cam() }
    // undo / redo: quick successive changes (a slider drag) coalesce into one step
    val hist = remember { mutableStateListOf<Design>() }
    val fut = remember { mutableStateListOf<Design>() }
    var lastChange by remember { mutableStateOf(0L) }
    fun change(n: Design) {
        if (n == d) return
        val now = System.currentTimeMillis()
        if (now - lastChange > 700) { hist.add(d); if (hist.size > 60) hist.removeAt(0) }
        fut.clear(); lastChange = now; d = n
    }
    val wire = remember { mutableStateOf(false) }
    val stlLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("model/stl")) { uri ->
        val res = r3 ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(Geo3D.stlBinary(res.scene.filter { m -> m.kind == "metal" }, d.piece, 1 + d.shrink / 100)) }
            }.isSuccess
            Toast.makeText(context, if (ok) "STL saved" else "Could not save STL", Toast.LENGTH_SHORT).show()
        }
    }

    ScreenBox {
        LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
            item { Header("The Forge", "Jewellery CAD", accent = Forge.Ember) }
            item {
                Box16 { Choices(listOf("ring3d", "studio", "ring", "pendant"), d.mode, labels = listOf("◉ Builder", "✦ Studio", "◯ Ring plan", "◇ Pendant plan")) { d = d.copy(mode = it, setting = if (it == "pendant" && d.setting == "channel") "bezel" else d.setting) } }
            }
            if (r3 != null) forge3dItems(
                d, r3, cam, wire, onChange = { change(it) },
                onExportStl = { stlLauncher.launch("telchar-${d.piece}${if (d.piece == "ring" || d.piece == "signet") "-us" + fmt(d.us) else ""}.stl") },
                canUndo = hist.isNotEmpty(), canRedo = fut.isNotEmpty(),
                onUndo = { if (hist.isNotEmpty()) { fut.add(d); d = hist.removeAt(hist.lastIndex); lastChange = 0L } },
                onRedo = { if (fut.isNotEmpty()) { hist.add(d); d = fut.removeAt(fut.lastIndex); lastChange = 0L } },
            )
            if (r3 != null) item {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    ActionChip("✦ Open this piece in Studio for free-form editing", Forge.Ember) {
                        val parts = r3.scene.filter { it.kind == "metal" || it.kind == "gem" || it.kind == "engrave" }
                        var sc = Scene(metal = d.metal)
                        parts.forEachIndexed { i, m ->
                            val gem = m.kind == "gem"
                            sc = sc.add(SObj(0, m.part.ifBlank { if (gem) "Stone ${i + 1}" else "Metal ${i + 1}" }.replaceFirstChar { it.uppercase() }, "mesh", baked = Baked(m.t), mat = if (gem) "gem" else if (m.kind == "engrave") "cutter" else "metal", gem = if (gem) (if (m.melee) d.meleeGem else d.stone) else 0))
                        }
                        StudioStore(context.applicationContext).save(Studio.settle(sc.copy(sel = null)))
                        d = d.copy(mode = "studio")
                    }
                    Text("Studio turns the built piece into editable meshes: add parts, booleans, textures and more.", color = Forge.Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                }
            }
            else {
            item { FigureView(fig!!, Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
            item {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Readout("Metal weight", "%.2f g".format(r.grams), big = true, modifier = Modifier.weight(1f))
                        Readout(
                            if (r.stone != null) "Stone weight" else "Wax model",
                            if (r.stone != null) "%.2f ct".format(r.stone.ct * r.count) else "%.2f g".format(r.waxGrams),
                            big = true, modifier = Modifier.weight(1f),
                        )
                    }
                    r.dims.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            pair.forEach { Readout(it.first, it.second, modifier = Modifier.weight(1f)) }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                    if (r.cost > 0) Readout("Quote estimate (metal +8% loss, stones, labour)", "%.2f".format(r.cost), big = true, modifier = Modifier.fillMaxWidth())
                }
            }
            if (r.notes.isNotEmpty()) item {
                Column(Modifier.padding(top = 12.dp)) {
                    Plate(Modifier.padding(horizontal = 16.dp), accent = Forge.Ember) {
                        Eyebrow("Smith's notes", color = Forge.Ember)
                        Spacer(Modifier.height(6.dp))
                        r.notes.forEach { Bullet(it, Forge.Ember, "!") }
                    }
                }
            }
            item { Sec(if (d.mode == "ring") "Band" else "Form") }
            item {
                Controls {
                    Label("Metal")
                    Choices(METALS.map { it.name }, METALS[d.metal].name) { n -> d = d.copy(metal = METALS.indexOfFirst { it.name == n }) }
                    if (d.mode == "ring") {
                        SliderRow("US size", d.us, 3.0, 13.0, 0.25, "") { d = d.copy(us = it) }
                        SliderRow("Band width", d.width, 1.5, 12.0, 0.1) { d = d.copy(width = it) }
                        SliderRow("Thickness", d.thick, 0.8, 3.0, 0.1) { d = d.copy(thick = it) }
                        Label("Profile")
                        Choices(PROFILES.keys.toList(), d.profile) { d = d.copy(profile = it) }
                    } else {
                        Label("Shape")
                        Choices(PENDANT_SHAPES, d.pShape) { d = d.copy(pShape = it) }
                        SliderRow("Width", d.pW, 8.0, 40.0, 0.5) { d = d.copy(pW = it) }
                        SliderRow("Height", d.pH, 8.0, 50.0, 0.5) { d = d.copy(pH = it) }
                        SliderRow("Sheet", d.pT, 0.5, 2.5, 0.1) { d = d.copy(pT = it) }
                        Label("Bail")
                        Choices(listOf("tube", "loop", "none"), d.bail) { d = d.copy(bail = it) }
                        Label("Border")
                        Choices(listOf("none", "twisted", "beaded"), d.border) { d = d.copy(border = it) }
                    }
                }
            }
            item { Sec("Stone") }
            item {
                Controls {
                    Label("Cut")
                    Choices(SHAPES.keys.toList(), d.shape) { d = d.copy(shape = it) }
                    if (d.shape != "none") {
                        Label("Gem")
                        Choices(GEMS.map { it.name }, GEMS[d.stone].name) { n -> d = d.copy(stone = GEMS.indexOfFirst { it.name == n }) }
                        SliderRow("Stone length", d.stoneMm, 1.0, if (d.mode == "ring") 14.0 else 30.0, 0.1) { d = d.copy(stoneMm = it) }
                        Label("Setting")
                        Choices(if (d.mode == "ring") SETTINGS else SETTINGS - "channel", d.setting) { d = d.copy(setting = it) }
                        if (d.setting == "channel" && d.mode == "ring") {
                            SliderRow("Stones in row", d.count.toDouble(), 1.0, 15.0, 1.0, "") { d = d.copy(count = it.roundToInt()) }
                        }
                    }
                }
            }
            item { Sec("Bill of materials") }
            item {
                Plate(Modifier.padding(horizontal = 16.dp), accent = Forge.Silver) {
                    r.bom.forEach { Bullet(it, Forge.Silver) }
                }
            }
            item { Sec("Quote") }
            item {
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MoneyField("Metal /g", d.price, Modifier.weight(1f)) { d = d.copy(price = it) }
                    MoneyField("Per stone", d.stonePrice, Modifier.weight(1f)) { d = d.copy(stonePrice = it) }
                    MoneyField("Labour", d.labour, Modifier.weight(1f)) { d = d.copy(labour = it) }
                }
            }
            }
            item { Sec("Designs") }
            item {
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionChip("Save design", Forge.Ember) {
                        saved.add(0, SavedDesign(d.name(), System.currentTimeMillis(), d))
                        while (saved.size > 30) saved.removeAt(saved.lastIndex)
                        store.writeSaved(saved)
                    }
                    ActionChip("Share spec", Forge.Mithril) {
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, r3?.let { d.spec3(it) } ?: d.specText(r))
                        context.startActivity(Intent.createChooser(send, "Share spec sheet"))
                    }
                    ActionChip("Reset", Forge.Muted) { change(Design()) }
                }
            }
            if (saved.isEmpty()) item {
                Text("Saved designs appear here.", color = Forge.Muted, modifier = Modifier.padding(20.dp))
            }
            itemsIndexed(saved, key = { _, s -> s.time }) { i, s ->
                Plate(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), accent = Forge.Ember, onClick = { change(s.design) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(s.name, style = MaterialTheme.typography.titleMedium, color = Forge.Text)
                            Text(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(s.time)), style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                        }
                        IconButton(onClick = { saved.removeAt(i); store.writeSaved(saved) }) {
                            Icon(Icons.Outlined.Close, "Delete design", tint = Forge.Muted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun Box16(content: @Composable () -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp)) { content() }
}

@Composable
internal fun Sec(title: String) {
    Eyebrow(title, Forge.Ember, Modifier.padding(start = 20.dp, top = 24.dp, bottom = 10.dp))
}

@Composable
internal fun Controls(content: @Composable () -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

@Composable
internal fun Label(text: String) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, color = Forge.Muted, modifier = Modifier.padding(top = 6.dp))
}

@Composable
internal fun Readout(label: String, value: String, modifier: Modifier = Modifier, big: Boolean = false) {
    Column(
        modifier
            .border(1.dp, Forge.Line, SmallPlate)
            .background(Forge.Panel, SmallPlate)
            .padding(10.dp),
    ) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
        Spacer(Modifier.height(3.dp))
        Text(value, style = if (big) MaterialTheme.typography.titleLarge.copy(fontFamily = Mono) else MaterialTheme.typography.bodyMedium.copy(fontFamily = Mono), color = Forge.Ember)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Choices(options: List<String>, selected: String, labels: List<String>? = null, onPick: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEachIndexed { i, o ->
            val on = o == selected
            Text(
                labels?.getOrNull(i) ?: o,
                style = MaterialTheme.typography.labelLarge,
                color = if (on) Forge.Ember else Forge.Muted,
                modifier = Modifier
                    .border(1.dp, if (on) Forge.Ember else Forge.Line, SmallPlate)
                    .background(if (on) Forge.Ember.copy(alpha = 0.1f) else Forge.Panel, SmallPlate)
                    .clickable { onPick(o) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
internal fun SliderRow(label: String, value: Double, min: Double, max: Double, step: Double, unit: String = "mm", enabled: Boolean = true, onChange: (Double) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Text(label.uppercase(), style = MaterialTheme.typography.labelMedium, color = Forge.Muted, modifier = Modifier.weight(1f))
            Text("${fmt(value)} $unit".trim(), style = MaterialTheme.typography.labelMedium, color = if (enabled) Forge.Ember else Forge.Mithril)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { v -> onChange((Math.round(v / step) * step).coerceIn(min, max)) },
            valueRange = min.toFloat()..max.toFloat(),
            enabled = enabled,
            colors = SliderDefaults.colors(thumbColor = Forge.Ember, activeTrackColor = Forge.Ember, inactiveTrackColor = Forge.Line),
        )
    }
}

@Composable
internal fun MoneyField(label: String, value: Double, modifier: Modifier, onChange: (Double) -> Unit) {
    var text by remember { mutableStateOf(if (value > 0) fmt(value) else "") }
    OutlinedTextField(
        value = text,
        onValueChange = { t ->
            text = t.filter { it.isDigit() || it == '.' || it == ',' }
            onChange(text.replace(',', '.').toDoubleOrNull() ?: 0.0)
        },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier,
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Forge.Ember, unfocusedBorderColor = Forge.Line, cursorColor = Forge.Ember),
    )
}

@Composable
internal fun TextRow(label: String, value: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    var text by remember { mutableStateOf(value) }
    OutlinedTextField(
        value = text,
        onValueChange = { t -> text = t.take(30); onChange(text) },
        label = { Text(label) },
        singleLine = true,
        modifier = modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Forge.Ember, unfocusedBorderColor = Forge.Line, cursorColor = Forge.Ember),
    )
}

@Composable
internal fun ActionChip(text: String, color: Color, onClick: () -> Unit) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = color,
        modifier = Modifier
            .border(1.dp, color.copy(alpha = 0.6f), SmallPlate)
            .background(color.copy(alpha = 0.08f), SmallPlate)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    )
}
