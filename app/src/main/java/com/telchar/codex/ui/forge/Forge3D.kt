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
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/* Forge 3D: parametric ring with a real mesh. Mirrors build3() / view3() in web/forge.js. */

/** A manufacturability check, with an optional one-tap fix. */
class Check(val text: String, val label: String? = null, val fix: ((Design) -> Design)? = null)

/** Apply every fix, keeping the larger size where two fixes size the same part, until the checks settle. */
fun Design.applyAllFixes(): Design {
    var d = this
    repeat(4) {
        val fx = d.compute3().notes.filter { it.fix != null }
        if (fx.isEmpty()) return d
        var n = d
        for (c in fx) {
            val f = c.fix!!(n)
            // fixes only ever grow band sizes, so keep the larger of each
            n = f.copy(wTop = max(f.wTop, n.wTop), wBot = max(f.wBot, n.wBot), tTop = max(f.tTop, n.tTop), tBot = max(f.tBot, n.tBot))
        }
        d = n
    }
    return d
}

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
    val notes: List<Check>,
    val bom: List<String>,
    val cost: Double,
    val dims: GemDims?,
    val headHeight: Double,
    val piece: String = "ring",
    val pair: Int = 1,
    val info: LayoutInfo = LayoutInfo(),
    val clear: Clearance? = null,
)

/** Typical casting shrinkage from resin or wax model to finished metal, per cent, by METALS index. */
val SHRINK = listOf(1.5, 1.5, 1.3, 1.3, 1.3, 1.3, 1.4, 1.3, 2.0, 1.8, 1.5, 1.5, 1.0)

private fun hexColor(s: String): Int = (0xFF shl 24) or s.removePrefix("#").toInt(16)
private fun f1(x: Double) = "%.1f".format(x)
private fun f2(x: Double) = "%.2f".format(x)

fun Design.ringSpec() = RingSpec(
    us, profile, wTop, wBot, tTop, tBot, cut3, stoneMm, head, setH, prongD,
    style, style != "eternity" && pave, paveDeg, meleeMm, sideRatio, etern, eternMm,
    piece, sigShape, sigL, sigW, sigT, sigStone, bId, bW, bT, cuffGap, pShape3, pL, pWd, plT, eType, hoopD, hoopT, bezelWall, cathedral, bridge, engr, engrH, engrMirror,
)

// ---------- auto-fit engine ----------
// Derives the sizes a bench jeweller would choose from the stone, the band and the metal.
// Returns the effective design and the values it set.
private fun floor05(x: Double) = kotlin.math.floor(x * 20 + 1e-9) / 20
private fun r1(x: Double) = (x * 10).roundToInt() / 10.0
private fun r2(x: Double) = (x * 100).roundToInt() / 100.0
/** Band thickness that leaves 0.45 mm of metal under a round stone of m mm set flush. */
fun seatNeed(m: Double): Double { val md = Geo3D.gemDims("round", m); return ceil((2 * md.girdle + 0.05 + md.pav + 0.45) * 10) / 10 }

fun Design.autoFit(): Pair<Design, Map<String, Double>> {
    if (!auto || mode != "ring3d") return this to emptyMap()
    val a = linkedMapOf<String, Double>(); var e = this
    val soft = metal in listOf(0, 1, 10, 11)
    val hasStone = (piece == "ring" && style != "eternity") || piece == "pendant" || (piece == "earring" && eType == "stud") || (piece == "signet" && sigStone)
    if (hasStone && cut3 != "none" && head != "none") {
        val gd = Geo3D.gemDims(cut3, stoneMm)
        // girdle just high enough for the culet to clear the band (a halo needs room for its gallery)
        val h = r1(gd.pav + if (piece == "ring") (if (style == "halo") 1.2 else 0.8) else 0.5)
        // prongs about 13% of the stone's width, thicker in soft metals
        val pd = r2((gd.w * 0.13 + if (soft) 0.1 else 0.0).coerceIn(0.8, 1.6))
        val bw = r2((if (gd.w < 5) 0.4 else if (gd.w < 9) 0.5 else 0.6) + if (soft) 0.1 else 0.0)
        a["setH"] = h; a["prongD"] = pd; a["bezelWall"] = bw
        e = e.copy(setH = h, prongD = pd, bezelWall = bw)
        if (piece == "ring") {
            val wMin = if (style == "solitaire") 1.8 else 2.2; val tMin = if (stoneMm >= 8 || style != "solitaire") 1.8 else 1.6
            if (wTop < wMin) { a["wTop"] = wMin; e = e.copy(wTop = wMin) }
            if (tTop < tMin) { a["tTop"] = tMin; e = e.copy(tTop = tMin) }
            if (style == "halo") { val m = floor05((gd.w * 0.18).coerceIn(0.9, 1.8)); a["meleeMm"] = m; e = e.copy(meleeMm = m) }
        }
    }
    if (piece == "ring" && style != "eternity" && pave) {
        // the largest melee that still fits one row with 0.35 mm of metal each side
        val fit = floor05((min(e.wTop, e.wBot) - 0.7).coerceIn(0.9, 1.8))
        val m = a["meleeMm"]?.let { min(it, fit) } ?: fit
        a["meleeMm"] = m; e = e.copy(meleeMm = m)
        if (e.tTop < 1.6) { a["tTop"] = 1.6; e = e.copy(tTop = 1.6) }
        // leave 0.45 mm of metal under every pavé seat
        val need = seatNeed(m)
        if (e.tTop < need) { a["tTop"] = need; e = e.copy(tTop = need) }
        if (paveDeg > 60 && e.tBot < need) { a["tBot"] = need; e = e.copy(tBot = need) }
    }
    // cathedral arches need a band at least 2.2 mm wide to root in
    if (piece == "ring" && cathedral && style != "three" && style != "eternity" && e.wTop < 2.2) { a["wTop"] = 2.2; e = e.copy(wTop = 2.2) }
    if (piece == "ring" && style == "eternity") {
        val m = floor05((min(wTop, wBot) - 0.6).coerceIn(1.0, 5.0)); a["eternMm"] = m; e = e.copy(eternMm = m)
        val need = seatNeed(m)
        if (e.tTop < need) { a["tTop"] = need; e = e.copy(tTop = need) }
        if (e.tBot < need) { a["tBot"] = need; e = e.copy(tBot = need) }
    }
    return e to a
}

/** Builds the design with auto-fit applied. */
fun Design.compute3(): Forge3Result = autoFit().first.computeRaw3()

fun Design.computeRaw3(): Forge3Result {
    val m = METALS[metal]; val st = GEMS[stone]; val ml = GEMS[meleeGem]; val spec = ringSpec()
    val build = Geo3D.buildPiece(spec, hexColor(m.color), hexColor(st.color), hexColor(ml.color))
    val scene = build.meshes; val info = build.info
    val rawVol = scene.filter { it.kind == "metal" }.sumOf { abs(Geo3D.volume(it.t)) }
    val metalVol = max(0.0, rawVol - info.seat)
    val groups = scene.filter { it.kind == "gem" }.map { g ->
        val gm = if (g.melee) ml else st
        StoneGroup(g.part, g.count, abs(Geo3D.volume(g.t)) / 1000 * gm.sg * 5 * 1.1, gm)
    }
    val ct = groups.firstOrNull { it.part == "Centre stone" }?.ct ?: 0.0
    val tcw = groups.sumOf { it.ct }; val stones = groups.sumOf { it.count }
    val isRing = piece == "ring"; val eter = isRing && style == "eternity"
    val hasStone = isRing || piece == "pendant" || (piece == "earring" && eType == "stud") || (piece == "signet" && sigStone)
    val gd = if (hasStone && !eter && cut3 != "none" && head != "none") Geo3D.gemDims(cut3, stoneMm) else null
    val pd = if (prongD > 0) prongD else gd?.let { Geo3D.autoProng(it) } ?: 0.0
    val notes = mutableListOf<Check>(); val bom = mutableListOf<String>()
    if ((isRing || piece == "signet") && tBot < 1.2) notes += Check("Shank under 1.2 mm thick at the base will bend out of round; 1.4 mm or more is safer.", "Thicken base to 1.4 mm", { it.copy(tBot = 1.4) })
    if (isRing && min(wTop, wBot) < 1.6) notes += Check("Bands under 1.6 mm wide are fragile and hard to size.", "Widen to 1.8 mm", { it.copy(wTop = max(it.wTop, 1.8), wBot = max(it.wBot, 1.8)) })
    if (gd != null && head.startsWith("prong") && pd < 0.8) notes += Check("Prongs of ${f1(pd)} mm are thin for a ring; 0.9 mm or more holds better and survives re-tipping.", "Use 0.9 mm prongs", { it.copy(prongD = 0.9) })
    if (gd != null && st.mohs < 7) notes += Check("${st.name} (Mohs ${fmt(st.mohs)}) is soft for a daily ring: a bezel protects it best.", "Switch to a bezel", { it.copy(head = "bezel") })
    if (gd != null && head != "bezel" && setH > gd.pav + 3.5) notes += Check("A tall head snags on clothing; lower the setting height or choose a basket head.", "Lower to ${f1(gd!!.pav + 2)} mm", { it.copy(setH = ((gd!!.pav + 2) * 10).roundToInt() / 10.0) })
    if (gd != null && st.name in listOf("Opal", "Emerald", "Tanzanite")) notes += Check("${st.name}: set after all soldering and never pickle or ultrasonic it.")
    val usesMelee = isRing && !eter && (style == "halo" || pave)
    if (usesMelee && meleeMm < 1.0) notes += Check("Melee under 1.0 mm is slow to set and hard to match; 1.1 to 1.5 mm is the trade standard.", "Use 1.1 mm melee", { it.copy(meleeMm = 1.1) })
    if (usesMelee && ml.mohs < 7.5) notes += Check("${ml.name} melee (Mohs ${fmt(ml.mohs)}) will scuff and chip in pavé; diamond, moissanite, sapphire or ruby wear far better.", "Use diamond melee", { it.copy(meleeGem = 0) })
    if (isRing && !eter && pave && info.paveCount == 0) notes += Check("The band is too narrow for ${f1(meleeMm)} mm pavé: widen the top to at least ${f1(meleeMm + 0.7)} mm or use smaller melee.", "Widen top to ${f1(ceil((meleeMm + 0.7) * 10) / 10)} mm", { it.copy(wTop = ceil((meleeMm + 0.7) * 10) / 10) })
    if (isRing && !eter && pave && info.paveCount > 0 && tTop < 1.6) notes += Check("Pavé needs depth for the seats: make the shank at least 1.6 mm thick at the top.", "Thicken top to 1.6 mm", { it.copy(tTop = 1.6) })
    if (eter) {
        if (info.eternCount == 0) notes += Check("Stones of ${f1(eternMm)} mm don't fit this band: widen it to ${f1(eternMm + 0.8)} mm.", "Widen band to ${f1(eternMm + 0.8)} mm", { it.copy(wTop = ceil((eternMm + 0.8) * 10) / 10, wBot = ceil((eternMm + 0.8) * 10) / 10) })
        else if (eternMm > min(wTop, wBot) - 0.6) notes += Check("Leave at least 0.3 mm of metal each side of eternity stones.", "Widen band to ${f1(eternMm + 0.6)} mm", { it.copy(wTop = ceil((eternMm + 0.6) * 10) / 10, wBot = ceil((eternMm + 0.6) * 10) / 10) })
        if (etern == "full") notes += Check("A full eternity cannot be resized: confirm the finger size with a sizing gauge before casting.")
    }
    if (isRing && tcw > 1.2 && tTop < 1.8) notes += Check("${f2(tcw)} ct on top is heavy: thicken the top of the shank to 1.8 mm or more so it does not spin or bend.", "Thicken top to 1.8 mm", { it.copy(tTop = 1.8) })
    when (piece) {
        "signet" -> {
            if (sigT < 1.5) notes += Check("A face under 1.5 mm deep is too shallow for a seal; allow 2 mm or more for deep intaglio engraving.", "Deepen face to 2 mm", { it.copy(sigT = 2.0) })
            if (sigW > sigL * 1.25) notes += Check("A face much wider than it is long overhangs the finger; most signets are as long as or longer than they are wide.", "Match width to length", { it.copy(sigW = it.sigL) })
            notes += Check("Seals are engraved in reverse (mirror image) so the impression reads correctly in wax.")
            bom += "Signet face: $sigShape ${f1(sigL)} × ${f1(sigW)} mm, ${f1(sigT)} mm deep, ${f1(info.faceArea)} mm² to engrave"
        }
        "bangle" -> {
            if (bT < 1.6) notes += Check("Bangles under 1.6 mm thick dent and go oval in wear; 2 mm or more is safer.", "Thicken to 2 mm", { it.copy(bT = 2.0) })
            if (cuffGap > 0 && cuffGap < 25) notes += Check("A cuff opening under 25° is hard to slip over the wrist; most cuffs open 25° to 40°.", "Open to 30°", { it.copy(cuffGap = 30.0) })
            if (cuffGap == 0.0 && bId < 58) notes += Check("A closed bangle must pass over the knuckles: measure the hand at its widest with the fingers together.")
            if (cuffGap > 0) notes += Check("Work-harden a cuff after shaping (planish or tumble) so it keeps its spring.")
            bom += "${if (cuffGap > 0) "Cuff" else "Bangle"}: ${m.name} $profile stock ${f1(bW)} × ${f1(bT)} mm, cut ${f1(PI * (bId + bT) * (1 - cuffGap / 360) + if (cuffGap > 0) 0.0 else 0.5)} mm"
        }
        "pendant" -> {
            if (plT < 0.8) notes += Check("Plates under 0.8 mm flex and dent; use 1.0 mm or more.", "Thicken to 1 mm", { it.copy(plT = 1.0) })
            if (gd != null && gd.w > pWd - 2) notes += Check("The stone nearly fills the plate: leave at least 1 mm of metal around the setting.", "Widen the plate", { it.copy(pWd = ceil(gd!!.w + 2.5)) })
            bom += "Plate: ${m.name} $pShape3 ${f1(pL)} × ${f1(pWd)} mm, ${f1(plT)} mm thick"
            bom += "Bail: 1.1 mm wire jump ring, 4.2 mm OD, soldered closed"
        }
        "earring" -> {
            if (eType == "hoop") {
                if (hoopT < 1.2) notes += Check("Hoops under 1.2 mm wire bend easily; use 1.5 mm or more, or hollow tube for big hoops.", "Use 1.5 mm wire", { it.copy(hoopT = 1.5) })
                bom += "2 × hoop ${f1(hoopD)} mm Ø in ${f1(hoopT)} mm wire, ${f1(PI * hoopD * 0.94)} mm each"
                bom += "2 × 0.8 mm latch posts"
            } else bom += "2 × 0.8 mm (20 ga) posts, 10 mm long, with friction or screw backs"
            if (gd != null && gd.l > 9) notes += Check("Studs over 9 mm tip forward on the ear: add a larger back or a post nearer the top.")
        }
    }
    if (isRing || piece == "signet") bom += "Shank: ${m.name} $profile, ${f1(wTop)}→${f1(wBot)} mm wide, ${f1(tTop)}→${f1(tBot)} mm thick, US ${fmt(us)}"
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
    if (info.cathArches > 0 || info.bridgeRails > 0) bom += listOfNotNull(
        if (info.cathArches > 0) "Cathedral: ${info.cathArches} arches rising from the shoulders to the head" else null,
        if (info.bridgeRails > 0) "under-bridge: ${info.bridgeRails} rails joining the prongs" else null).joinToString("; ")
    if (info.engrWhere.isNotEmpty()) {
        bom += "Engraving \"${engr.trim().uppercase()}\" ${info.engrWhere}: ${f1(info.engrH)} mm letters over ${f1(info.engrLen)} mm; cut after casting and polishing"
        if (!info.engrFit) notes += Check("The engraving is too long for its space, so the letters were shrunk to ${f1(info.engrH)} mm.")
        if (info.engrH < 0.8) notes += Check("Letters under 0.8 mm are hard to read and wear away quickly; shorten the text, or a laser engraver can manage down to about 0.5 mm.")
    }
    bom += "Wax / resin model ≈ ${f2(metalVol / 1000)} g · cast ≈ ${f2(metalVol / 1000 * m.density * 1.4)} g metal with sprue"
    // fit and clearance, measured from the real stone positions
    val clear = if (isRing) Geo3D.clearance(spec, info) else null
    var shown = scene
    if (clear != null) {
        for (pb in clear.problems) when (pb.kind) {
            "clash" -> {
                val (a, b) = pb.parts
                val txt = "$a and ${b.lowercase()} " + (if (pb.value < 0) "overlap by ${f2(-pb.value)} mm" else "are only ${f2(pb.value)} mm apart") + ": stones and prongs need at least 0.05 mm, and 0.2 mm is safer for setting."
                notes += when {
                    "Side stones" in pb.parts -> Check(txt, "Smaller side stones") { it.copy(sideRatio = max(0.3, r2(it.sideRatio - 0.1))) }
                    "Pavé melee" in pb.parts -> Check(txt, "Smaller melee") { it.copy(meleeMm = max(0.8, floor05(it.meleeMm - 0.2)), auto = false) }
                    else -> Check(txt)
                }
            }
            "floor" -> {
                val et = pb.parts[0] == "Eternity stones"; val need = seatNeed(if (et) eternMm else meleeMm); val both = et || paveDeg > 60
                notes += Check("The ${pb.parts[0].lowercase()} seats leave " + (if (pb.value <= 0) "no" else "only ${f2(pb.value)} mm of") + " metal inside the band; 0.4 mm is the minimum before the seats break through.",
                    "Thicken band to ${f1(need)} mm") { if (both) it.copy(tTop = max(it.tTop, need), tBot = max(it.tBot, need)) else it.copy(tTop = max(it.tTop, need)) }
            }
            "culet" -> notes += if (pb.parts[0] == "Centre stone" && gd != null) Check("The centre stone culet sits " + (if (pb.value < 0) "${f2(-pb.value)} mm inside" else "only ${f2(pb.value)} mm above") + " the band; it needs clearance or the stone will rock and chip.", "Raise head to ${f1(gd.pav + 0.8)} mm") { it.copy(setH = r1(gd.pav + 0.8)) }
                else Check("The ${pb.parts[0].lowercase()} culet sits too close to the band; it needs clearance or the stone will rock and chip.")
            "gallery" -> notes += if (gd != null) Check("The halo gallery sits on the band: raise the head so it clears.", "Raise head to ${f1(gd.pav + 1.2)} mm") { it.copy(setH = r1(gd.pav + 1.2)) } else Check("The halo gallery sits on the band: raise the head so it clears.")
        }
        if (clear.problems.isNotEmpty()) shown = scene + clear.problems.map { Mesh("marker", "Problem", Geo3D.sphere(it.at, 0.9, 6), hexColor("#FF4D4D")) }
    }
    val pair = if (info.pair) 2 else 1
    val grams = metalVol / 1000 * m.density * pair
    val cost = if (price > 0 || stonePrice > 0 || labour > 0) grams * 1.08 * price + (if (gd != null) stonePrice * pair else 0.0) + labour else 0.0
    val headH = gd?.let { Geo3D.lift(spec, it) + it.crown } ?: 0.0
    return Forge3Result(shown, m, st, Geo3D.ringId(us), metalVol * pair, ct, tcw * pair, stones * pair, groups, scene.sumOf { it.t.size / 9 }, grams, notes, bom, cost, gd, headH, piece, pair, info, clear)
}

/** Weight of this design across a range of sizes, in the chosen metal. */
fun Design.sizeRange(r: Forge3Result): List<Pair<String, Double>> {
    fun vol(spec: RingSpec): Double { val b = Geo3D.buildPiece(spec, 0, 0, 0); return b.meshes.filter { it.kind == "metal" }.sumOf { abs(Geo3D.volume(it.t)) } - b.info.seat }
    val spec = autoFit().first.ringSpec(); val cur = vol(spec); val base = r.metalVol / r.pair; val dens = r.metal.density
    return when (piece) {
        "ring", "signet" -> (4..12).map { u -> "US $u · ${f1(Geo3D.ringId(u.toDouble()))} mm" to (base + vol(spec.copy(us = u.toDouble())) - cur) / 1000 * dens }
        "bangle" -> listOf(54, 57, 60, 63, 66, 69, 72).map { dd -> "$dd mm ID" to (base + vol(spec.copy(bId = dd.toDouble())) - cur) / 1000 * dens }
        else -> emptyList()
    }
}

fun Design.spec3(r: Forge3Result): String = buildList {
    add("TELCHAR FORGE · 3D $piece spec")
    add("Metal: ${r.metal.name}")
    if (piece == "ring" || piece == "signet") add("US ${fmt(us)} · ID ${f2(r.id)} mm")
    if (shrink > 0) add("STL scaled ${f2(100 + shrink)}% for casting shrinkage")
    add("Metal volume ${f1(r.metalVol)} mm³ · weight ${f2(r.grams)} g")
    r.bom.forEach { add(" - $it") }
    if (r.notes.isNotEmpty()) { add("Checks:"); r.notes.forEach { add(" - ${it.text}") } }
    if (r.cost > 0) add("Quote estimate: ${f2(r.cost)}")
}.joinToString("\n")

/** The 3D ring section of the Forge screen. */
fun LazyListScope.forge3dItems(
    d: Design, r: Forge3Result, cam: MutableState<Cam>, wire: MutableState<Boolean>,
    onChange: (Design) -> Unit, onExportStl: () -> Unit,
    canUndo: Boolean = false, canRedo: Boolean = false, onUndo: () -> Unit = {}, onRedo: () -> Unit = {},
) {
    item {
        Box(Modifier.padding(horizontal = 16.dp)) {
            Choices(Geo3D.PIECES.map { it.first }, d.piece, labels = Geo3D.PIECES.map { it.second }) { onChange(d.copy(piece = it)) }
        }
    }
    item {
        val auto = d.autoFit().second
        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            Choices(listOf("on", "off"), if (d.auto) "on" else "off", labels = listOf("⚙ Auto-fit on", "Manual sizes")) { onChange(d.copy(auto = it == "on")) }
            if (d.auto && auto.isNotEmpty()) Text(
                "Auto-fit is setting " + auto.keys.joinToString(", ") { AUTO_NAMES[it] ?: it } + ". Switch to manual to set them yourself.",
                color = Forge.Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
    item {
        Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().aspectRatio(1f).border(1.dp, Forge.Line)) {
            Viewport3D(r.scene, cam, wire.value, r.info.floorY ?: (-r.id / 2 - d.tBot - 0.5), Modifier.fillMaxWidth().aspectRatio(1f))
            Text("${"%,d".format(r.tris)} TRIS · DRAG TO ORBIT · PINCH TO ZOOM", style = MaterialTheme.typography.labelSmall, fontFamily = Mono, color = Forge.Muted, modifier = Modifier.padding(8.dp))
            Row(Modifier.align(Alignment.BottomStart).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Render3D.PRESETS.forEach { (k, v) -> ViewChip(k, false) { cam.value = cam.value.copy(yaw = v.first, pitch = v.second) } }
                ViewChip("wire", wire.value) { wire.value = !wire.value }
            }
            Row(Modifier.align(Alignment.TopEnd).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ViewChip("↶", false, enabled = canUndo) { onUndo() }
                ViewChip("↷", false, enabled = canRedo) { onRedo() }
            }
        }
    }
    item {
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Readout(if (r.pair > 1) "Metal weight · pair" else "Metal weight", "${f2(r.grams)} g", big = true, modifier = Modifier.weight(1f))
                Readout(
                    if (r.stones > 1) "Total carat · ${r.stones} stones" else if (r.dims != null) "Centre stone" else "Metal volume",
                    if (r.stones > 0) "≈ ${f2(r.tcw)} ct" else "${f1(r.metalVol)} mm³", big = true, modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                when (r.piece) {
                    "ring", "signet" -> {
                        Readout("Inner Ø · US ${fmt(d.us)}", "${f2(r.id)} mm", modifier = Modifier.weight(1f))
                        val uk = UK.getOrElse(((r.id * PI - 37.8) / 0.625).roundToInt()) { "?" }
                        Readout("UK / EU", "$uk / ${(r.id * PI).roundToInt()}", modifier = Modifier.weight(1f))
                    }
                    "bangle" -> {
                        Readout("Inner Ø", "${f1(d.bId)} mm", modifier = Modifier.weight(1f))
                        Readout("Inner circumference", "${f1(d.bId * PI)} mm", modifier = Modifier.weight(1f))
                    }
                    "pendant" -> {
                        Readout("Size", "${f1(d.pL)} × ${f1(d.pWd)} mm", modifier = Modifier.weight(1f))
                        Readout("Plate", "${f1(d.plT)} mm", modifier = Modifier.weight(1f))
                    }
                    else -> {
                        Readout("Per earring", "${f2(r.grams / 2)} g", modifier = Modifier.weight(1f))
                        Readout(if (d.eType == "hoop") "Hoop" else "Post", if (d.eType == "hoop") "${f1(d.hoopD)} mm Ø" else "0.8 × 10 mm", modifier = Modifier.weight(1f))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (r.stones > 1 && r.dims != null) Readout("Centre stone", "≈ ${f2(r.ct)} ct", modifier = Modifier.weight(1f))
                else Readout("Metal volume", "${f1(r.metalVol)} mm³", modifier = Modifier.weight(1f))
                if (r.dims != null) Readout("Head height", "${f1(r.headHeight)} mm", modifier = Modifier.weight(1f))
                else Readout("Wax model", "${f2(r.metalVol / 1000)} g", modifier = Modifier.weight(1f))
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
                r.notes.forEach { c ->
                    Bullet(c.text, Forge.Ember, "!")
                    if (c.fix != null && c.label != null) Box(Modifier.padding(start = 22.dp, bottom = 6.dp)) { ActionChip(c.label, Forge.Mithril) { onChange(c.fix.invoke(d)) } }
                }
                if (r.notes.count { it.fix != null } > 1) Box(Modifier.padding(top = 6.dp)) { ActionChip("Apply all fixes", Forge.Mithril) { onChange(d.applyAllFixes()) } }
            }
        }
    }
    r.clear?.let { c ->
        item { Sec("Fit & clearance") }
        item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                fun mm(x: Double?) = if (x == null || x.isInfinite()) "—" else "${f2(x)} mm"
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Readout("Closest stones", mm(c.minGap), modifier = Modifier.weight(1f))
                    Readout("Thinnest seat floor", mm(c.minFloor), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Readout("Culet above band", mm(c.minCulet), modifier = Modifier.weight(1f))
                    Readout("Halo gallery clearance", mm(c.gallery), modifier = Modifier.weight(1f))
                }
                Text(if (c.problems.isNotEmpty()) "Red markers in the 3D view show where to look." else "Measured from the real stone and seat positions: everything clears.", color = Forge.Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    when (d.piece) {
        "ring" -> {
        item { Sec("Shank") }
        item {
            Controls {
                Label("Metal")
                Choices(METALS.map { it.name }, METALS[d.metal].name) { n -> onChange(d.copy(metal = METALS.indexOfFirst { it.name == n })) }
                SliderRow("US size", d.us, 3.0, 13.0, 0.25, "") { onChange(d.copy(us = it)) }
                Label("Profile")
                Choices(Geo3D.PROFILES3.keys.toList(), d.profile) { onChange(d.copy(profile = it)) }
                AutoSlider("Width at top", d, "wTop", d.wTop, 1.4, 8.0, 0.1) { onChange(d.copy(wTop = it)) }
                SliderRow("Width at base", d.wBot, 1.4, 8.0, 0.1) { onChange(d.copy(wBot = it)) }
                AutoSlider("Thickness at top", d, "tTop", d.tTop, 1.0, 3.5, 0.1) { onChange(d.copy(tTop = it)) }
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
                    AutoSlider("Stone size", d, "eternMm", d.eternMm, 1.0, 5.0, 0.05) { onChange(d.copy(eternMm = it)) }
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
                        if (d.head == "bezel") AutoSlider("Bezel wall", d, "bezelWall", d.bezelWall, 0.3, 1.2, 0.05) { onChange(d.copy(bezelWall = it)) }
                        if (d.head != "bezel" && d.head != "none") {
                            AutoSlider("Setting height", d, "setH", d.setH, 2.0, 8.0, 0.1) { onChange(d.copy(setH = it)) }
                            AutoSlider("Prong Ø (0 = auto)", d, "prongD", d.prongD, 0.0, 1.8, 0.05) { onChange(d.copy(prongD = it)) }
                        }
                        if (d.style == "three") SliderRow("Side stones (× centre)", d.sideRatio, 0.3, 0.9, 0.05, "") { onChange(d.copy(sideRatio = it)) }
                    }
                }
            }
            if (d.style != "three" && d.cut3 != "none" && d.head != "none") {
                item { Sec("Shoulders & gallery") }
                item {
                    Controls {
                        Label("Cathedral shoulders")
                        Choices(listOf("off", "on"), if (d.cathedral) "on" else "off", labels = listOf("Off", "On")) { onChange(d.copy(cathedral = it == "on")) }
                        Label("Under-bridge")
                        Choices(listOf("off", "on"), if (d.bridge) "on" else "off", labels = listOf("Off", "On")) { onChange(d.copy(bridge = it == "on")) }
                        Text("Arches and bridge rails are grown from the head you set: they start inside the shank and end on the prongs or bezel, whatever the stone or height.", color = Forge.Muted, style = MaterialTheme.typography.bodySmall)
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
                        AutoSlider("Melee size", d, "meleeMm", d.meleeMm, 0.8, 2.5, 0.05) { onChange(d.copy(meleeMm = it)) }
                    }
                }
            }
        }
        }
        "signet" -> {
            item { Sec("Shank") }
            item {
                Controls {
                    MetalChoice(d, onChange)
                    SliderRow("US size", d.us, 3.0, 13.0, 0.25, "") { onChange(d.copy(us = it)) }
                    Label("Profile")
                    Choices(Geo3D.PROFILES3.keys.toList(), d.profile) { onChange(d.copy(profile = it)) }
                    SliderRow("Width at base", d.wBot, 1.4, 8.0, 0.1) { onChange(d.copy(wBot = it)) }
                    AutoSlider("Thickness at top", d, "tTop", d.tTop, 1.0, 3.5, 0.1) { onChange(d.copy(tTop = it)) }
                    SliderRow("Thickness at base", d.tBot, 1.0, 3.5, 0.1) { onChange(d.copy(tBot = it)) }
                }
            }
            item { Sec("Signet face") }
            item {
                Controls {
                    Label("Shape")
                    Choices(Geo3D.SIGNETS, d.sigShape) { onChange(d.copy(sigShape = it)) }
                    SliderRow("Face length", d.sigL, 6.0, 22.0, 0.5) { onChange(d.copy(sigL = it)) }
                    SliderRow("Face width", d.sigW, 6.0, 22.0, 0.5) { onChange(d.copy(sigW = it)) }
                    SliderRow("Face depth", d.sigT, 0.8, 5.0, 0.1) { onChange(d.copy(sigT = it)) }
                    Label("Set a stone in the face")
                    Choices(listOf("no", "yes"), if (d.sigStone) "yes" else "no", labels = listOf("No", "Yes")) { onChange(d.copy(sigStone = it == "yes")) }
                }
            }
            if (d.sigStone) stoneItems(d, onChange)
        }
        "bangle" -> {
            item { Sec("Bangle") }
            item {
                Controls {
                    MetalChoice(d, onChange)
                    Label("Profile")
                    Choices(Geo3D.PROFILES3.keys.toList(), d.profile) { onChange(d.copy(profile = it)) }
                    SliderRow("Inner diameter", d.bId, 45.0, 80.0, 0.5) { onChange(d.copy(bId = it)) }
                    SliderRow("Width", d.bW, 1.5, 30.0, 0.5) { onChange(d.copy(bW = it)) }
                    SliderRow("Thickness", d.bT, 1.0, 5.0, 0.1) { onChange(d.copy(bT = it)) }
                    SliderRow("Cuff opening (0 = closed)", d.cuffGap, 0.0, 90.0, 1.0, "°") { onChange(d.copy(cuffGap = it)) }
                }
            }
        }
        "pendant" -> {
            item { Sec("Pendant plate") }
            item {
                Controls {
                    MetalChoice(d, onChange)
                    Label("Shape")
                    Choices(Geo3D.PENDANTS, d.pShape3) { onChange(d.copy(pShape3 = it)) }
                    SliderRow("Length", d.pL, 8.0, 50.0, 0.5) { onChange(d.copy(pL = it)) }
                    SliderRow("Width", d.pWd, 8.0, 40.0, 0.5) { onChange(d.copy(pWd = it)) }
                    SliderRow("Thickness", d.plT, 0.5, 3.0, 0.1) { onChange(d.copy(plT = it)) }
                }
            }
            stoneItems(d, onChange)
        }
        else -> {
            item { Sec("Earring (pair)") }
            item {
                Controls {
                    MetalChoice(d, onChange)
                    Label("Type")
                    Choices(listOf("stud", "hoop"), d.eType, labels = listOf("Stud", "Hoop")) { onChange(d.copy(eType = it)) }
                    if (d.eType == "hoop") {
                        SliderRow("Hoop diameter", d.hoopD, 8.0, 60.0, 0.5) { onChange(d.copy(hoopD = it)) }
                        SliderRow("Wire thickness", d.hoopT, 0.8, 4.0, 0.1) { onChange(d.copy(hoopT = it)) }
                    }
                }
            }
            if (d.eType == "stud") stoneItems(d, onChange)
        }
    }
    if (d.piece != "earring") {
        item { Sec("Engraving") }
        item {
            Controls {
                val where = if (d.piece == "signet" && !d.sigStone) "monogram on the face" else if (d.piece == "pendant") "back of the plate" else "inside the band"
                TextRow("Text ($where)", d.engr) { onChange(d.copy(engr = it)) }
                SliderRow("Letter height (0 = auto)", d.engrH, 0.0, 6.0, 0.1) { onChange(d.copy(engrH = it)) }
                if (d.piece == "signet" && !d.sigStone) {
                    Label("Cut as")
                    Choices(listOf("mono", "seal"), if (d.engrMirror) "seal" else "mono", labels = listOf("Monogram", "Seal (mirror)")) { onChange(d.copy(engrMirror = it == "seal")) }
                }
                Text("Block capitals, numbers and . , - ' / + & ♥ ∞. Shown as a guide in the model; engraving is cut by hand or laser after casting, so it is not in the STL.", color = Forge.Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    val range = d.sizeRange(r)
    if (range.isNotEmpty()) {
        item { Sec(if (d.piece == "bangle") "Weight across sizes" else "Weight across ring sizes") }
        item {
            Plate(Modifier.padding(horizontal = 16.dp), accent = Forge.Mithril) {
                range.forEach { (label, g) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        Text(label, color = Forge.Text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text("${f2(g)} g", fontFamily = Mono, color = Forge.Muted, style = MaterialTheme.typography.bodyMedium)
                    }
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
    item { Sec("Casting shrinkage") }
    item {
        Controls {
            val typ = SHRINK.getOrElse(d.metal) { 1.5 }; val sc = 1 + d.shrink / 100
            SliderRow("Scale the STL up by", d.shrink, 0.0, 3.0, 0.05, "%") { onChange(d.copy(shrink = it)) }
            val ringish = d.piece == "ring" || d.piece == "signet"
            Text(
                "Metal shrinks as it cools in the flask. Typical for ${r.metal.name}: about ${fmt(typ)}%. " +
                    if (d.shrink > 0) "The STL is exported at ${f2(sc * 100)}%" + (if (ringish) ", so the print has an inner Ø of ${f2(r.id * sc)} mm and casts back to ${f2(r.id)} mm." else ".")
                    else "At 0% the STL is the finished size, for direct metal printing or a service that compensates for you.",
                color = Forge.Muted, style = MaterialTheme.typography.bodySmall,
            )
            if (d.shrink != typ) ActionChip("Use ${fmt(typ)}%", Forge.Mithril) { onChange(d.copy(shrink = typ)) }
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

private val AUTO_NAMES = mapOf("setH" to "head height", "prongD" to "prongs", "bezelWall" to "bezel wall", "wTop" to "band width", "tTop" to "band thickness", "tBot" to "base thickness", "meleeMm" to "melee", "eternMm" to "stone size")
private val MIN_KEYS = setOf("wTop", "tTop", "tBot")

/** A slider the auto-fit engine may drive: locked to the auto value, or (for minimum-only keys) raised to it. */
@Composable
private fun AutoSlider(label: String, d: Design, key: String, value: Double, min: Double, max: Double, step: Double, unit: String = "mm", onChange: (Double) -> Unit) {
    val a = d.autoFit().second[key]
    val locked = a != null && key !in MIN_KEYS
    SliderRow(if (a == null) label else "$label · ${if (locked) "auto" else "auto min"}", a ?: value, min, max, step, unit, enabled = !locked, onChange = onChange)
}

@Composable
private fun MetalChoice(d: Design, onChange: (Design) -> Unit) {
    Label("Metal")
    Choices(METALS.map { it.name }, METALS[d.metal].name) { n -> onChange(d.copy(metal = METALS.indexOfFirst { it.name == n })) }
}

private fun LazyListScope.stoneItems(d: Design, onChange: (Design) -> Unit) {
    item { Sec("Stone") }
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
                if (d.head == "bezel") AutoSlider("Bezel wall", d, "bezelWall", d.bezelWall, 0.3, 1.2, 0.05) { onChange(d.copy(bezelWall = it)) }
                if (d.head != "bezel" && d.head != "none") {
                    AutoSlider("Setting height", d, "setH", d.setH, 2.0, 8.0, 0.1) { onChange(d.copy(setH = it)) }
                    AutoSlider("Prong Ø (0 = auto)", d, "prongD", d.prongD, 0.0, 1.8, 0.05) { onChange(d.copy(prongD = it)) }
                }
            }
        }
    }
}

@Composable
private fun ViewChip(text: String, on: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Text(
        text, fontFamily = Mono, style = MaterialTheme.typography.labelMedium,
        color = if (!enabled) Forge.Faint else if (on) Forge.Ember else Forge.Text,
        modifier = Modifier
            .background(Color(0xCC0B1016))
            .border(1.dp, if (on) Forge.Ember else Forge.Line)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
    )
}
