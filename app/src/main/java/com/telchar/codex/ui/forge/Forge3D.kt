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
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/* Forge 3D: parametric ring with a real mesh. Mirrors build3() / view3() in web/forge.js. */

data class StoneGroup(val part: String, val count: Int, val ct: Double, val gem: Gem)

data class Forge3Result(
    val scene: List<Mesh>,
    val metal: Metal,
    val gem: Gem,
    val id: Double,
    val metalVol: Double,
    val ct: Double,
    val tcw: Double,
    val stones: Int,
    val groups: List<StoneGroup>,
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

fun Design.ringSpec() = RingSpec(
    us, profile, wTop, wBot, tTop, tBot, cut3, stoneMm, head, setH, prongD,
    style, style != "eternity" && pave, paveDeg, meleeMm, sideRatio, etern, eternMm,
)

fun Design.compute3(): Forge3Result {
    val m = METALS[metal]; val st = GEMS[stone]; val ml = GEMS[meleeGem]; val spec = ringSpec()
    val build = Geo3D.buildRing(spec, hexColor(m.color), hexColor(st.color), hexColor(ml.color))
    val scene = build.meshes; val info = build.info
    val rawVol = scene.filter { it.kind == "metal" }.sumOf { abs(Geo3D.volume(it.t)) }
    val metalVol = max(0.0, rawVol - info.seat)
    val groups = scene.filter { it.kind == "gem" }.map { g ->
        val gm = if (g.melee) ml else st
        StoneGroup(g.part, g.count, abs(Geo3D.volume(g.t)) / 1000 * gm.sg * 5 * 1.1, gm)
    }
    val ct = groups.firstOrNull { it.part == "Centre stone" }?.ct ?: 0.0
    val tcw = groups.sumOf { it.ct }; val stones = groups.sumOf { it.count }
    val eter = style == "eternity"
    val gd = if (!eter && cut3 != "none" && head != "none") Geo3D.gemDims(cut3, stoneMm) else null
    val pd = if (prongD > 0) prongD else gd?.let { Geo3D.autoProng(it) } ?: 0.0
    val notes = mutableListOf<String>(); val bom = mutableListOf<String>()
    if (tBot < 1.2) notes += "Shank under 1.2 mm thick at the base will bend out of round; 1.4 mm or more is safer."
    if (min(wTop, wBot) < 1.6) notes += "Bands under 1.6 mm wide are fragile and hard to size."
    if (gd != null && head.startsWith("prong") && pd < 0.8) notes += "Prongs of ${f1(pd)} mm are thin for a ring; 0.9 mm or more holds better and survives re-tipping."
    if (gd != null && st.mohs < 7) notes += "${st.name} (Mohs ${fmt(st.mohs)}) is soft for a daily ring: a bezel protects it best."
    if (gd != null && head != "bezel" && setH > gd.pav + 3.5) notes += "A tall head snags on clothing; lower the setting height or choose a basket head."
    if (gd != null && st.name in listOf("Opal", "Emerald", "Tanzanite")) notes += "${st.name}: set after all soldering and never pickle or ultrasonic it."
    val usesMelee = !eter && (style == "halo" || pave)
    if (usesMelee && meleeMm < 1.0) notes += "Melee under 1.0 mm is slow to set and hard to match; 1.1 to 1.5 mm is the trade standard."
    if (usesMelee && ml.mohs < 7.5) notes += "${ml.name} melee (Mohs ${fmt(ml.mohs)}) will scuff and chip in pavé; diamond, moissanite, sapphire or ruby wear far better."
    if (!eter && pave && info.paveCount == 0) notes += "The band is too narrow for ${f1(meleeMm)} mm pavé: widen the top to at least ${f1(meleeMm + 0.7)} mm or use smaller melee."
    if (!eter && pave && info.paveCount > 0 && tTop < 1.6) notes += "Pavé needs depth for the seats: make the shank at least 1.6 mm thick at the top."
    if (eter) {
        if (info.eternCount == 0) notes += "Stones of ${f1(eternMm)} mm don't fit this band: widen it to ${f1(eternMm + 0.8)} mm."
        else if (eternMm > min(wTop, wBot) - 0.6) notes += "Leave at least 0.3 mm of metal each side of eternity stones."
        if (etern == "full") notes += "A full eternity cannot be resized: confirm the finger size with a sizing gauge before casting."
    }
    if (tcw > 1.2 && tTop < 1.8) notes += "${f2(tcw)} ct on top is heavy: thicken the top of the shank to 1.8 mm or more so it does not spin or bend."
    bom += "Shank: ${m.name} $profile, ${f1(wTop)}→${f1(wBot)} mm wide, ${f1(tTop)}→${f1(tBot)} mm thick, US ${fmt(us)}"
    if (gd != null) {
        bom += "Centre: ${st.name} $cut3 ${f1(gd.l)}${if (gd.l != gd.w) " × " + f1(gd.w) else ""} mm, ≈ ${f2(ct)} ct"
        if (head.startsWith("prong") || head.startsWith("basket"))
            bom += "${if (head.endsWith("4")) 4 else 6} prongs Ø ${f1(pd)} mm${if (head.startsWith("basket")) " with 2 gallery rails" else ""}; seat bur ${f2(gd.w * 0.95)} mm"
        if (head == "bezel") bom += "Bezel wall 0.5 mm around ${f1(gd.l)} × ${f1(gd.w)} mm seat"
    }
    for (g in groups) if (g.part != "Centre stone") {
        val size = when (g.part) { "Side stones" -> info.sideL; "Eternity stones" -> eternMm; else -> meleeMm }
        val cut = if (g.part == "Side stones") info.sideCut else "round"
        bom += "${g.part}: ${g.count} × ${g.gem.name} $cut ${f1(size)} mm, ≈ ${f2(g.ct)} ct total; seat bur ${f2(size * 0.95)} mm"
    }
    if (stones > 1) bom += "Setting: $stones stones in total" +
        (if (info.paveCount > 0) ", pavé in ${info.paveRows} row${if (info.paveRows > 1) "s" else ""}" else "") +
        (if (info.haloCount > 0) ", halo of ${info.haloCount}" else "") + "; beads raised and bright-cut"
    bom += "Wax / resin model ≈ ${f2(metalVol / 1000)} g · cast ≈ ${f2(metalVol / 1000 * m.density * 1.4)} g metal with sprue"
    val grams = metalVol / 1000 * m.density
    val cost = if (price > 0 || stonePrice > 0 || labour > 0) grams * 1.08 * price + (if (gd != null) stonePrice else 0.0) + labour else 0.0
    val headH = gd?.let { Geo3D.lift(spec, it) + it.crown } ?: 0.0
    return Forge3Result(scene, m, st, Geo3D.ringId(us), metalVol, ct, tcw, stones, groups, scene.sumOf { it.t.size / 9 }, grams, notes, bom, cost, gd, headH)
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
                Readout(
                    if (r.stones > 1) "Total carat · ${r.stones} stones" else if (r.dims != null) "Centre stone" else "Metal volume",
                    if (r.stones > 0) "≈ ${f2(r.tcw)} ct" else "${f1(r.metalVol)} mm³", big = true, modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Readout("Inner Ø · US ${fmt(d.us)}", "${f2(r.id)} mm", modifier = Modifier.weight(1f))
                val uk = UK.getOrElse(((r.id * PI - 37.8) / 0.625).roundToInt()) { "?" }
                Readout("UK / EU", "$uk / ${(r.id * PI).roundToInt()}", modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (r.stones > 1 && r.dims != null) Readout("Centre stone", "≈ ${f2(r.ct)} ct", modifier = Modifier.weight(1f))
                else Readout("Metal volume", "${f1(r.metalVol)} mm³", modifier = Modifier.weight(1f))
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
    item { Sec("Style") }
    item {
        Controls {
            Label("Layout")
            Choices(Geo3D.STYLES.map { it.first }, d.style, labels = Geo3D.STYLES.map { it.second }) { onChange(d.copy(style = it)) }
        }
    }
    if (d.style == "eternity") {
        item { Sec("Eternity stones") }
        item {
            Controls {
                Label("Coverage")
                Choices(listOf("half", "full"), d.etern, labels = listOf("Half eternity", "Full eternity")) { onChange(d.copy(etern = it)) }
                Label("Gem")
                Choices(GEMS.map { it.name }, GEMS[d.meleeGem].name) { n -> onChange(d.copy(meleeGem = GEMS.indexOfFirst { it.name == n })) }
                SliderRow("Stone size", d.eternMm, 1.0, 5.0, 0.05) { onChange(d.copy(eternMm = it)) }
            }
        }
    } else {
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
                    if (d.style == "three") SliderRow("Side stones (× centre)", d.sideRatio, 0.3, 0.9, 0.05, "") { onChange(d.copy(sideRatio = it)) }
                }
            }
        }
        item { Sec("Accent melee") }
        item {
            Controls {
                Label("Pavé shoulders")
                Choices(listOf("off", "on"), if (d.pave) "on" else "off", labels = listOf("Off", "On")) { onChange(d.copy(pave = it == "on")) }
                if (d.pave) SliderRow("Pavé length", d.paveDeg, 15.0, 150.0, 5.0, "°") { onChange(d.copy(paveDeg = it)) }
                if (d.pave || d.style == "halo") {
                    Label("Melee gem")
                    Choices(GEMS.map { it.name }, GEMS[d.meleeGem].name) { n -> onChange(d.copy(meleeGem = GEMS.indexOfFirst { it.name == n })) }
                    SliderRow("Melee size", d.meleeMm, 0.8, 2.5, 0.05) { onChange(d.copy(meleeMm = it)) }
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
