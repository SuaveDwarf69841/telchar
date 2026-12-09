package com.telchar.codex.ui.forge

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.telchar.codex.ui.components.Bullet
import com.telchar.codex.ui.components.Eyebrow
import com.telchar.codex.ui.components.Plate
import com.telchar.codex.ui.theme.Forge
import com.telchar.codex.ui.theme.Mono
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/* Forge 3D: parametric ring with a real mesh. Mirrors build3() / view3() in web/forge.js. */

data class Forge3Result(
    val scene: List<Mesh>,
    val metal: Metal,
    val gem: Gem,
    val id: Double,
    val metalVol: Double,
    val ct: Double,
    val tris: Int,
    val grams: Double,
    val notes: List<String>,
    val bom: List<String>,
    val cost: Double,
    val dims: GemDims?,
    val headHeight: Double,
)

private fun hexColor(s: String): Int = (0xFF shl 24) or s.removePrefix("#").toInt(16)
private fun f1(x: Double) = "%.1f".format(x)
private fun f2(x: Double) = "%.2f".format(x)

fun Design.ringSpec() = RingSpec(us, profile, wTop, wBot, tTop, tBot, cut3, stoneMm, head, setH, prongD)

fun Design.compute3(): Forge3Result {
    val m = METALS[metal]; val st = GEMS[stone]; val spec = ringSpec()
    val scene = Geo3D.buildRing(spec, hexColor(m.color), hexColor(st.color))
    val metalVol = scene.filter { it.kind == "metal" }.sumOf { abs(Geo3D.volume(it.t)) }
    val gemVol = scene.filter { it.kind == "gem" }.sumOf { abs(Geo3D.volume(it.t)) }
    val gd = if (cut3 != "none" && head != "none") Geo3D.gemDims(cut3, stoneMm) else null
    val ct = gemVol / 1000 * st.sg * 5 * 1.1
    val pd = if (prongD > 0) prongD else gd?.let { Geo3D.autoProng(it) } ?: 0.0
    val notes = mutableListOf<String>(); val bom = mutableListOf<String>()
    if (tBot < 1.2) notes += "Shank under 1.2 mm thick at the base will bend out of round; 1.4 mm or more is safer."
    if (min(wTop, wBot) < 1.6) notes += "Bands under 1.6 mm wide are fragile and hard to size."
    if (gd != null && head.startsWith("prong") && pd < 0.8) notes += "Prongs of ${f1(pd)} mm are thin for a ring; 0.9 mm or more holds better and survives re-tipping."
    if (gd != null && st.mohs < 7) notes += "${st.name} (Mohs ${fmt(st.mohs)}) is soft for a daily ring: a bezel protects it best."
    if (gd != null && head != "bezel" && setH > gd.pav + 3.5) notes += "A tall head snags on clothing; lower the setting height or add a basket rail."
    if (gd != null && st.name in listOf("Opal", "Emerald", "Tanzanite")) notes += "${st.name}: set after all soldering and never pickle or ultrasonic it."
    bom += "Shank: ${m.name} $profile, ${f1(wTop)}→${f1(wBot)} mm wide, ${f1(tTop)}→${f1(tBot)} mm thick, US ${fmt(us)}"
    if (gd != null) {
        bom += "Stone: ${st.name} $cut3 ${f1(gd.l)}${if (gd.l != gd.w) " × " + f1(gd.w) else ""} mm, ≈ ${f2(ct)} ct"
        if (head.startsWith("prong") || head == "basket")
            bom += "${if (head == "prong4") 4 else 6} prongs Ø ${f1(pd)} mm${if (head == "basket") " with 2 gallery rails" else ""}; seat bur ${f2(gd.w * 0.95)} mm"
        if (head == "bezel") bom += "Bezel wall 0.5 mm around ${f1(gd.l)} × ${f1(gd.w)} mm seat"
    }
    bom += "Wax / resin model ≈ ${f2(metalVol / 1000)} g · cast ≈ ${f2(metalVol / 1000 * m.density * 1.4)} g metal with sprue"
    val grams = metalVol / 1000 * m.density
    val cost = if (price > 0 || stonePrice > 0 || labour > 0) grams * 1.08 * price + (if (gd != null) stonePrice else 0.0) + labour else 0.0
    val headH = gd?.let { Geo3D.lift(spec, it) + it.crown } ?: 0.0
    return Forge3Result(scene, m, st, Geo3D.ringId(us), metalVol, ct, scene.sumOf { it.t.size / 9 }, grams, notes, bom, cost, gd, headH)
}

fun Design.spec3(r: Forge3Result): String = buildList {
    add("TELCHAR FORGE · 3D ring spec")
    add("Metal: ${r.metal.name}")
    add("US ${fmt(us)} · ID ${f2(r.id)} mm")
    add("Metal volume ${f1(r.metalVol)} mm³ · weight ${f2(r.grams)} g")
    r.bom.forEach { add(" - $it") }
    if (r.notes.isNotEmpty()) { add("Checks:"); r.notes.forEach { add(" - $it") } }
    if (r.cost > 0) add("Quote estimate: ${f2(r.cost)}")
}.joinToString("\n")

/** The 3D ring section of the Forge screen. */
fun LazyListScope.forge3dItems(
    d: Design, r: Forge3Result, cam: MutableState<Cam>, wire: MutableState<Boolean>,
    onChange: (Design) -> Unit, onExportStl: () -> Unit,
) {
    item {
        Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().aspectRatio(1f).border(1.dp, Forge.Line)) {
            Viewport3D(r.scene, cam, wire.value, -r.id / 2 - d.tBot - 0.5, Modifier.fillMaxWidth().aspectRatio(1f))
            Text("${"%,d".format(r.tris)} TRIS · DRAG TO ORBIT · PINCH TO ZOOM", style = MaterialTheme.typography.labelSmall, fontFamily = Mono, color = Forge.Muted, modifier = Modifier.padding(8.dp))
            Row(Modifier.align(Alignment.BottomStart).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Render3D.PRESETS.forEach { (k, v) -> ViewChip(k, false) { cam.value = cam.value.copy(yaw = v.first, pitch = v.second) } }
                ViewChip("wire", wire.value) { wire.value = !wire.value }
            }
        }
    }
    item {
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Readout("Metal weight", "${f2(r.grams)} g", big = true, modifier = Modifier.weight(1f))
                Readout(if (r.dims != null) "Centre stone" else "Metal volume", if (r.dims != null) "≈ ${f2(r.ct)} ct" else "${f1(r.metalVol)} mm³", big = true, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Readout("Inner Ø · US ${fmt(d.us)}", "${f2(r.id)} mm", modifier = Modifier.weight(1f))
                val uk = UK.getOrElse(((r.id * PI - 37.8) / 0.625).roundToInt()) { "?" }
                Readout("UK / EU", "$uk / ${(r.id * PI).roundToInt()}", modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Readout("Metal volume", "${f1(r.metalVol)} mm³", modifier = Modifier.weight(1f))
                Readout("Head height", if (r.dims != null) "${f1(r.headHeight)} mm" else "—", modifier = Modifier.weight(1f))
            }
            if (r.cost > 0) Readout("Quote estimate", f2(r.cost), big = true, modifier = Modifier.fillMaxWidth())
        }
    }
    item {
        Column(Modifier.padding(top = 12.dp)) {
            Plate(Modifier.padding(horizontal = 16.dp), accent = if (r.notes.isEmpty()) Forge.Mithril else Forge.Ember) {
                Eyebrow("Manufacturability checks", color = if (r.notes.isEmpty()) Forge.Mithril else Forge.Ember)
                Spacer(Modifier.height(6.dp))
                if (r.notes.isEmpty()) Text("All checks pass: walls, prongs and stone choice look workable.", color = Forge.Text, style = MaterialTheme.typography.bodyMedium)
                r.notes.forEach { Bullet(it, Forge.Ember, "!") }
            }
        }
    }
    item { Sec("Shank") }
    item {
        Controls {
            Label("Metal")
            Choices(METALS.map { it.name }, METALS[d.metal].name) { n -> onChange(d.copy(metal = METALS.indexOfFirst { it.name == n })) }
            SliderRow("US size", d.us, 3.0, 13.0, 0.25, "") { onChange(d.copy(us = it)) }
            Label("Profile")
            Choices(Geo3D.PROFILES3.keys.toList(), d.profile) { onChange(d.copy(profile = it)) }
            SliderRow("Width at top", d.wTop, 1.4, 8.0, 0.1) { onChange(d.copy(wTop = it)) }
            SliderRow("Width at base", d.wBot, 1.4, 8.0, 0.1) { onChange(d.copy(wBot = it)) }
            SliderRow("Thickness at top", d.tTop, 1.0, 3.5, 0.1) { onChange(d.copy(tTop = it)) }
            SliderRow("Thickness at base", d.tBot, 1.0, 3.5, 0.1) { onChange(d.copy(tBot = it)) }
        }
    }
    item { Sec("Centre stone & head") }
    item {
        Controls {
            Label("Cut")
            Choices(Geo3D.CUTS3, d.cut3) { onChange(d.copy(cut3 = it)) }
            if (d.cut3 != "none") {
                Label("Gem")
                Choices(GEMS.map { it.name }, GEMS[d.stone].name) { n -> onChange(d.copy(stone = GEMS.indexOfFirst { it.name == n })) }
                SliderRow("Stone length", d.stoneMm, 2.0, 14.0, 0.1) { onChange(d.copy(stoneMm = it)) }
                Label("Head")
                Choices(Geo3D.HEADS.map { it.first }, d.head, labels = Geo3D.HEADS.map { it.second }) { onChange(d.copy(head = it)) }
                if (d.head != "bezel" && d.head != "none") {
                    SliderRow("Setting height", d.setH, 2.0, 8.0, 0.1) { onChange(d.copy(setH = it)) }
                    SliderRow("Prong Ø (0 = auto)", d.prongD, 0.0, 1.8, 0.05) { onChange(d.copy(prongD = it)) }
                }
            }
        }
    }
    item { Sec("Weight in every metal") }
    item {
        Plate(Modifier.padding(horizontal = 16.dp), accent = Forge.Gold) {
            METALS.forEach { m ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    Text(m.name, color = if (m == r.metal) Forge.Gold else Forge.Text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text("${f2(r.metalVol / 1000 * m.density)} g", fontFamily = Mono, color = if (m == r.metal) Forge.Gold else Forge.Muted, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
    item { Sec("Bill of materials") }
    item { Plate(Modifier.padding(horizontal = 16.dp), accent = Forge.Silver) { r.bom.forEach { Bullet(it, Forge.Silver) } } }
    item { Sec("Quote") }
    item {
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MoneyField("Metal /g", d.price, Modifier.weight(1f)) { onChange(d.copy(price = it)) }
            MoneyField("Stone", d.stonePrice, Modifier.weight(1f)) { onChange(d.copy(stonePrice = it)) }
            MoneyField("Labour", d.labour, Modifier.weight(1f)) { onChange(d.copy(labour = it)) }
        }
    }
    item { Sec("Export") }
    item {
        Column(Modifier.padding(horizontal = 16.dp)) {
            ActionChip("Export STL for printing", Forge.Mithril) { onExportStl() }
            Text(
                "Saves the metal as a watertight binary STL in millimetres, ready for a resin printer or a casting service.",
                color = Forge.Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun ViewChip(text: String, on: Boolean, onClick: () -> Unit) {
    Text(
        text, fontFamily = Mono, style = MaterialTheme.typography.labelMedium,
        color = if (on) Forge.Ember else Forge.Text,
        modifier = Modifier
            .background(Color(0xCC0B1016))
            .border(1.dp, if (on) Forge.Ember else Forge.Line)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
    )
}
