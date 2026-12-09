package com.telchar.codex.ui.forge

import com.telchar.codex.data.FigItem
import com.telchar.codex.data.FigPath
import com.telchar.codex.data.FigText
import com.telchar.codex.data.Figure
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/* Parametric jewellery model. Mirrors web/forge.js so the preview and the app agree. */

data class Metal(val name: String, val density: Double, val color: String)
data class Gem(val name: String, val sg: Double, val mohs: Double, val color: String)
data class CutShape(val widthRatio: Double, val depthRatio: Double, val caratFactor: Double)

val METALS = listOf(
    Metal("Sterling silver", 10.36, "#C9D6E3"), Metal("Fine silver", 10.49, "#E3EAF0"), Metal("9k yellow", 11.2, "#D9B56A"),
    Metal("14k yellow", 13.1, "#E2BE62"), Metal("18k yellow", 15.5, "#E8C46A"), Metal("18k rose", 15.1, "#E9A58A"),
    Metal("18k white", 15.9, "#DCE3E8"), Metal("22k yellow", 17.8, "#F0C850"), Metal("Platinum 950", 21.0, "#C8D0D8"),
    Metal("Palladium 950", 12.0, "#C2C9CF"), Metal("Copper", 8.96, "#D9824F"), Metal("Brass", 8.5, "#D6B85A"), Metal("Titanium", 4.51, "#9AA4AE"),
)
val GEMS = listOf(
    Gem("Diamond", 3.52, 10.0, "#E8F4FF"), Gem("Moissanite", 3.21, 9.25, "#E8FFF8"), Gem("Sapphire", 4.0, 9.0, "#4A6CF0"), Gem("Ruby", 4.0, 9.0, "#E0315A"),
    Gem("Emerald", 2.72, 7.5, "#22B573"), Gem("Aquamarine", 2.69, 7.5, "#7FD8F0"), Gem("Garnet", 4.05, 7.0, "#9C1C2E"), Gem("Amethyst", 2.65, 7.0, "#9B5DE5"),
    Gem("Topaz", 3.53, 8.0, "#7EC8F2"), Gem("Peridot", 3.34, 6.5, "#A8D84A"), Gem("Tourmaline", 3.06, 7.0, "#E86FA0"), Gem("Tanzanite", 3.35, 6.0, "#6A5ACD"),
    Gem("Opal", 2.15, 5.5, "#BFE8E0"), Gem("Moonstone", 2.57, 6.0, "#D8E6F0"), Gem("Cubic zirconia", 5.8, 8.0, "#F2F2F2"),
)
val SHAPES = linkedMapOf(
    "none" to CutShape(1.0, 0.0, 0.0), "round" to CutShape(1.0, 0.61, 0.0018), "oval" to CutShape(0.75, 0.6, 0.002),
    "princess" to CutShape(1.0, 0.72, 0.0023), "emerald" to CutShape(0.72, 0.65, 0.0025), "pear" to CutShape(0.65, 0.6, 0.00175),
    "marquise" to CutShape(0.5, 0.6, 0.0016), "cabochon" to CutShape(0.75, 0.5, 0.0026),
)
val PROFILES = linkedMapOf("flat" to 1.0, "D-shape" to 0.785, "comfort" to 0.82, "knife" to 0.62)
val SETTINGS = listOf("bezel", "4-prong", "6-prong", "flush", "channel")
val PENDANT_SHAPES = listOf("circle", "oval", "teardrop", "shield", "hexagon", "marquise", "cushion")
internal val UK = listOf("A","A½","B","B½","C","C½","D","D½","E","E½","F","F½","G","G½","H","H½","I","I½","J","J½","K","K½","L","L½","M","M½","N","N½","O","O½","P","P½","Q","Q½","R","R½","S","S½","T","T½","U","U½","V","V½","W","W½","X","X½","Y","Y½","Z","Z½")

data class Design(
    val mode: String = "ring3d",
    val us: Double = 7.0,
    val width: Double = 4.0,
    val thick: Double = 1.6,
    val profile: String = "D-shape",
    val metal: Int = 4,
    val shape: String = "round",
    val stoneMm: Double = 6.5,
    val stone: Int = 0,
    val setting: String = "6-prong",
    val count: Int = 1,
    val pShape: String = "teardrop",
    val pW: Double = 18.0,
    val pH: Double = 26.0,
    val pT: Double = 1.2,
    val bail: String = "tube",
    val border: String = "twisted",
    val price: Double = 0.0,
    val stonePrice: Double = 0.0,
    val labour: Double = 0.0,
    val wTop: Double = 2.4,
    val wBot: Double = 2.0,
    val tTop: Double = 1.7,
    val tBot: Double = 1.5,
    val head: String = "prong6",
    val setH: Double = 4.2,
    val prongD: Double = 0.0,
    val cut3: String = "round",
    val style: String = "solitaire",
    val pave: Boolean = false,
    val paveDeg: Double = 50.0,
    val meleeMm: Double = 1.3,
    val meleeGem: Int = 0,
    val sideRatio: Double = 0.6,
    val etern: String = "half",
    val eternMm: Double = 2.5,
    val piece: String = "ring",
    val sigShape: String = "oval",
    val sigL: Double = 12.0,
    val sigW: Double = 10.0,
    val sigT: Double = 2.5,
    val sigStone: Boolean = false,
    val bId: Double = 62.0,
    val bW: Double = 6.0,
    val bT: Double = 2.2,
    val cuffGap: Double = 0.0,
    val pShape3: String = "oval",
    val pL: Double = 22.0,
    val pWd: Double = 16.0,
    val plT: Double = 1.5,
    val eType: String = "stud",
    val hoopD: Double = 14.0,
    val hoopT: Double = 1.6,
    val shrink: Double = 0.0,
    val auto: Boolean = true,
    val bezelWall: Double = 0.5,
    val cathedral: Boolean = false,
    val bridge: Boolean = false,
    val engr: String = "",
    val engrH: Double = 0.0,
    val engrMirror: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("mode", mode).put("us", us).put("width", width).put("thick", thick).put("profile", profile)
        .put("metal", metal).put("shape", shape).put("stoneMm", stoneMm).put("stone", stone).put("setting", setting)
        .put("count", count).put("pShape", pShape).put("pW", pW).put("pH", pH).put("pT", pT).put("bail", bail)
        .put("border", border).put("price", price).put("stonePrice", stonePrice).put("labour", labour)
        .put("wTop", wTop).put("wBot", wBot).put("tTop", tTop).put("tBot", tBot).put("head", head).put("setH", setH)
        .put("prongD", prongD).put("cut3", cut3).put("style", style).put("pave", pave).put("paveDeg", paveDeg)
        .put("meleeMm", meleeMm).put("meleeGem", meleeGem).put("sideRatio", sideRatio).put("etern", etern).put("eternMm", eternMm)
        .put("piece", piece).put("sigShape", sigShape).put("sigL", sigL).put("sigW", sigW).put("sigT", sigT).put("sigStone", sigStone)
        .put("bId", bId).put("bW", bW).put("bT", bT).put("cuffGap", cuffGap).put("pShape3", pShape3).put("pL", pL).put("pWd", pWd).put("plT", plT)
        .put("eType", eType).put("hoopD", hoopD).put("hoopT", hoopT).put("shrink", shrink).put("auto", auto).put("bezelWall", bezelWall).put("cathedral", cathedral).put("bridge", bridge).put("engr", engr).put("engrH", engrH).put("engrMirror", engrMirror)

    fun name(): String {
        val m = METALS[metal].name
        val g = if (shape != "none") " · ${GEMS[stone].name}" else ""
        if (mode == "ring3d" && piece != "ring") {
            val what = when (piece) {
                "signet" -> "US ${fmt(us)} $sigShape signet"
                "bangle" -> "${fmt(bId)} mm ${if (cuffGap > 0) "cuff" else "bangle"}"
                "pendant" -> "$pShape3 pendant ${fmt(pL)}×${fmt(pWd)}"
                else -> if (eType == "hoop") "${fmt(hoopD)} mm hoops" else "stud earrings"
            }
            return "$what · $m"
        }
        if (mode == "ring3d") {
            if (style == "eternity") return "US ${fmt(us)} $etern eternity · $m · ${GEMS[meleeGem].name} ${fmt(eternMm)} mm"
            val label = mapOf("solitaire" to "", "halo" to " halo", "three" to " three-stone")[style] ?: ""
            return "US ${fmt(us)}$label ${if (pave) "pavé " else ""}ring · $m${if (cut3 != "none") " · ${GEMS[stone].name} $cut3" else ""}"
        }
        return if (mode == "ring") "US ${fmt(us)} $profile ring · $m$g" else "$pShape pendant ${fmt(pW)}×${fmt(pH)} · $m$g"
    }

    companion object {
        fun fromJson(o: JSONObject): Design {
            val d = Design()
            return Design(
                mode = o.optString("mode", d.mode), us = o.optDouble("us", d.us), width = o.optDouble("width", d.width),
                thick = o.optDouble("thick", d.thick), profile = o.optString("profile", d.profile),
                metal = o.optInt("metal", d.metal).coerceIn(0, METALS.lastIndex), shape = o.optString("shape", d.shape),
                stoneMm = o.optDouble("stoneMm", d.stoneMm), stone = o.optInt("stone", d.stone).coerceIn(0, GEMS.lastIndex),
                setting = o.optString("setting", d.setting), count = o.optInt("count", d.count), pShape = o.optString("pShape", d.pShape),
                pW = o.optDouble("pW", d.pW), pH = o.optDouble("pH", d.pH), pT = o.optDouble("pT", d.pT), bail = o.optString("bail", d.bail),
                border = o.optString("border", d.border), price = o.optDouble("price", 0.0), stonePrice = o.optDouble("stonePrice", 0.0),
                labour = o.optDouble("labour", 0.0),
                wTop = o.optDouble("wTop", d.wTop), wBot = o.optDouble("wBot", d.wBot), tTop = o.optDouble("tTop", d.tTop),
                tBot = o.optDouble("tBot", d.tBot), head = o.optString("head", d.head), setH = o.optDouble("setH", d.setH),
                prongD = o.optDouble("prongD", 0.0), cut3 = o.optString("cut3", d.cut3),
                style = o.optString("style", d.style), pave = o.optBoolean("pave", false), paveDeg = o.optDouble("paveDeg", d.paveDeg),
                meleeMm = o.optDouble("meleeMm", d.meleeMm), meleeGem = o.optInt("meleeGem", 0).coerceIn(0, GEMS.lastIndex),
                sideRatio = o.optDouble("sideRatio", d.sideRatio), etern = o.optString("etern", d.etern), eternMm = o.optDouble("eternMm", d.eternMm),
                piece = o.optString("piece", d.piece), sigShape = o.optString("sigShape", d.sigShape), sigL = o.optDouble("sigL", d.sigL),
                sigW = o.optDouble("sigW", d.sigW), sigT = o.optDouble("sigT", d.sigT), sigStone = o.optBoolean("sigStone", false),
                bId = o.optDouble("bId", d.bId), bW = o.optDouble("bW", d.bW), bT = o.optDouble("bT", d.bT), cuffGap = o.optDouble("cuffGap", 0.0),
                pShape3 = o.optString("pShape3", d.pShape3), pL = o.optDouble("pL", d.pL), pWd = o.optDouble("pWd", d.pWd), plT = o.optDouble("plT", d.plT),
                eType = o.optString("eType", d.eType), hoopD = o.optDouble("hoopD", d.hoopD), hoopT = o.optDouble("hoopT", d.hoopT), shrink = o.optDouble("shrink", 0.0), auto = o.optBoolean("auto", true), bezelWall = o.optDouble("bezelWall", 0.5), cathedral = o.optBoolean("cathedral", false), bridge = o.optBoolean("bridge", false), engr = o.optString("engr", ""), engrH = o.optDouble("engrH", 0.0), engrMirror = o.optBoolean("engrMirror", false),
            )
        }
    }
}

data class StoneInfo(val l: Double, val w: Double, val d: Double, val ct: Double, val gem: Gem)

data class ForgeResult(
    val metal: Metal,
    val stone: StoneInfo?,
    val count: Int,
    val volume: Double,
    val grams: Double,
    val waxGrams: Double,
    val dims: List<Pair<String, String>>,
    val notes: List<String>,
    val bom: List<String>,
    val cost: Double,
)

fun fmt(x: Double): String = if (x == x.toLong().toDouble()) x.toLong().toString() else "%.2f".format(x).trimEnd('0').trimEnd('.')
private fun f1(x: Double) = "%.1f".format(x)
private fun f2(x: Double) = "%.2f".format(x)

typealias Pt = Pair<Double, Double>

fun outline(shape: String, len: Double, wid: Double, n: Int = 72): List<Pt> {
    val a = wid / 2; val b = len / 2
    val pts = mutableListOf<Pt>()
    when (shape) {
        "round", "circle", "oval", "cabochon" -> for (i in 0 until n) { val t = i.toDouble() / n * 2 * PI; pts += a * cos(t) to b * sin(t) }
        "princess" -> pts += listOf(-a to -b, a to -b, a to b, -a to b)
        "emerald" -> { val c = 0.18 * wid; pts += listOf(-a + c to -b, a - c to -b, a to -b + c, a to b - c, a - c to b, -a + c to b, -a to b - c, -a to -b + c) }
        "cushion" -> {
            val r = 0.28 * wid
            listOf(Triple(a - r, b - r, 0), Triple(-a + r, b - r, 1), Triple(-a + r, -b + r, 2), Triple(a - r, -b + r, 3)).forEach { (cx, cy, s) ->
                for (i in 0..8) { val t = (s + i / 8.0) * PI / 2; pts += cx + r * cos(t) to cy + r * sin(t) }
            }
        }
        "pear", "teardrop" -> {
            val r = a; val cy = b - r
            for (i in 0..36) { val t = i / 36.0 * PI; pts += r * cos(t) to cy + r * sin(t) }
            val ctrlY = cy - (b + cy) * 0.55
            for (i in 1 until 24) {
                val t = i / 24.0
                pts += (-r * (1 - t) * (1 - t) - r * 1.05 * 2 * t * (1 - t) * 0.9) to (cy * (1 - t) * (1 - t) + ctrlY * 2 * t * (1 - t) + (-b) * t * t)
            }
            pts += 0.0 to -b
            for (i in 23 downTo 1) {
                val t = i / 24.0
                pts += (r * (1 - t) * (1 - t) + r * 1.05 * 2 * t * (1 - t) * 0.9) to (cy * (1 - t) * (1 - t) + ctrlY * 2 * t * (1 - t) + (-b) * t * t)
            }
        }
        "marquise" -> {
            for (i in 0..30) { val t = -1 + i / 15.0; pts += a * (1 - t * t) to t * b }
            for (i in 29 downTo 1) { val t = -1 + i / 15.0; pts += -a * (1 - t * t) to t * b }
        }
        "hexagon" -> for (i in 0 until 6) { val t = Math.toRadians(i * 60.0 - 90); pts += a * cos(t) to b * sin(t) }
        "shield" -> pts += listOf(-a to -b, a to -b, a to -b * 0.1, a * 0.55 to b * 0.55, 0.0 to b, -a * 0.55 to b * 0.55, -a to -b * 0.1)
    }
    return pts
}

fun area(p: List<Pt>): Double = abs(p.indices.sumOf { i -> val q = p[(i + 1) % p.size]; p[i].first * q.second - q.first * p[i].second }) / 2
fun perimeter(p: List<Pt>): Double = p.indices.sumOf { i -> val q = p[(i + 1) % p.size]; hypot(q.first - p[i].first, q.second - p[i].second) }

fun resample(p: List<Pt>, n: Int): List<Pt> {
    if (p.isEmpty() || n <= 0) return emptyList()
    val segs = p.indices.map { i -> val q = p[(i + 1) % p.size]; Triple(p[i], q, hypot(q.first - p[i].first, q.second - p[i].second)) }
    val total = segs.sumOf { it.third }
    val out = mutableListOf<Pt>()
    var si = 0; var acc = 0.0
    for (i in 0 until n) {
        val d = i * total / n
        while (si < segs.size - 1 && acc + segs[si].third < d) { acc += segs[si].third; si++ }
        val (a, b, l) = segs[si]
        val t = if (l > 0) (d - acc) / l else 0.0
        out += a.first + (b.first - a.first) * t to a.second + (b.second - a.second) * t
    }
    return out
}

fun Design.stoneInfo(): StoneInfo? {
    if (shape == "none") return null
    val s = SHAPES[shape] ?: return null
    val g = GEMS[stone]
    val l = stoneMm; val w = stoneMm * s.widthRatio; val d = w * s.depthRatio
    return StoneInfo(l, w, d, s.caratFactor * l * w * d * g.sg, g)
}

fun Design.compute(): ForgeResult {
    val m = METALS[metal]; val st = stoneInfo()
    val notes = mutableListOf<String>(); val bom = mutableListOf<String>()
    var vol: Double; var head = 0.0
    val dims: List<Pair<String, String>>
    val n = if (setting == "channel") count else 1
    if (mode == "ring") {
        val id = 11.63 + 0.8128 * us; val od = id + 2 * thick; val blank = PI * (id + thick)
        vol = width * thick * (PROFILES[profile] ?: 1.0) * blank
        val ukIdx = ((id * PI - 37.8) / 0.625).roundToInt()
        dims = listOf("Inner Ø" to "${f2(id)} mm", "Outer Ø" to "${f2(od)} mm", "Blank length" to "${f1(blank)} mm", "UK / EU" to "${UK.getOrElse(ukIdx) { "?" }} / ${(id * PI).roundToInt()}")
        bom += "${m.name} $profile stock ${f1(width)} × ${f1(thick)} mm, cut ${f1(blank + 0.5)} mm"
        if (thick < 1.2) notes += "Bands under 1.2 mm thick bend out of round in daily wear; 1.5 mm or more is safer for rings."
        if (width > 6) notes += "Wide band: size up about half a size for comfort, or use a comfort profile."
        if (st != null && setting != "channel" && setting != "flush" && st.w > width + 2) notes += "Stone is much wider than the band: build a head or gallery so it sits securely."
        if (st != null && setting == "flush") {
            if (st.gem.mohs < 8) notes += "${st.gem.name} (Mohs ${fmt(st.gem.mohs)}) is too soft for flush setting; burnishing pressure will chip it. Use a bezel."
            if (thick < st.d * 0.9) notes += "Flush setting needs metal about as deep as the stone: thicken the band to ${f1(st.d * 0.9 + 0.3)} mm or more."
            if (st.w > width - 1) notes += "Flush-set stones need at least 0.5 mm of metal each side; widen the band."
        }
        if (st != null && setting == "channel") {
            if (st.w > width - 1.2) notes += "Channel walls need ≈ 0.6 mm each side: widen the band to ${f1(st.w + 1.2)} mm."
            if (n * st.l > PI * od * 0.5) notes += "That many stones covers more than half the ring: consider a half-eternity layout."
        }
    } else {
        val pts = outline(pShape, pH, pW)
        val a = area(pts); val p = perimeter(pts)
        vol = a * pT
        bom += "${m.name} sheet ${f1(pT)} mm, at least ${ceil(pW + 4).toInt()} × ${ceil(pH + 4).toInt()} mm"
        if (border == "twisted") { vol += p * 2 * PI * 0.25 * 0.25; bom += "Twisted border: 2 × 0.5 mm wire, ${f1(p * 1.15 + 5)} mm each" }
        if (border == "beaded") { vol += p * PI * 0.45 * 0.45; bom += "Beaded wire 0.9 mm, ${f1(p + 3)} mm" }
        if (bail == "tube") { vol += PI * (1.6 * 1.6 - 1.1 * 1.1) * 6; bom += "Tube bail: 3.2 mm OD tubing × 6 mm" }
        if (bail == "loop") { vol += PI * 0.25 * PI * 5; bom += "Jump ring bail: 1.0 mm wire, 4 mm ID" }
        dims = listOf("Outline" to "${f1(pW)} × ${f1(pH)} mm", "Face area" to "${f1(a)} mm²", "Perimeter" to "${f1(p)} mm", "Sheet" to "${f1(pT)} mm")
        if (st != null && st.w > pW - 3) notes += "Stone nearly fills the pendant: leave 1.5 mm of metal around the setting."
        if (pT < 0.8) notes += "Sheet under 0.8 mm flexes and dents; use 1.0 mm or back it with a frame."
    }
    if (st != null) {
        val per = PI * (st.w + st.l) / 2
        when {
            setting == "bezel" -> { val h = max(1.5, st.d * 0.45); head = per * h * 0.4 + st.w * st.l * 0.6; bom += "Fine silver bezel 0.4 × ${f1(h)} mm, ${f1(per + 0.4 * PI)} mm long" }
            setting.endsWith("prong") -> {
                val k = setting.first().digitToInt(); val pd = min(1.5, max(0.7, st.w * 0.14))
                head = k * PI * (pd / 2) * (pd / 2) * (st.d + 2.5) + per * 0.8 * 0.8
                bom += "$k prongs of ${f1(pd)} mm wire, ${f1(st.d + 3)} mm each, or a $k-claw ${f1(st.w)} mm head"
            }
            setting == "flush" -> bom += "Seat: ${f2(st.w - 0.15)} mm hart bur; pilot drill ${f1(st.w * 0.5)} mm"
            setting == "channel" -> bom += "Groove bur ≈ ${f1(st.w * 0.95)} mm bearing cutter"
        }
        bom += "$n × ${st.gem.name} $shape ${f1(st.l)}${if (st.l != st.w) " × " + f1(st.w) else ""} mm (≈ ${f2(st.ct)} ct each)"
        if (st.gem.mohs < 7 && mode == "ring") notes += "${st.gem.name} is soft (Mohs ${fmt(st.gem.mohs)}) for a ring worn daily: a protective bezel is recommended."
        if (st.gem.name in listOf("Opal", "Emerald", "Tanzanite")) notes += "${st.gem.name}: never heat, pickle or ultrasonic-clean once set."
    }
    vol += head
    val grams = vol / 1000 * m.density
    bom += if (mode == "ring") "Solder: hard (shank seam), medium (head)" else "Solder: medium (bezel), easy (bail)"
    val cost = if (price > 0 || stonePrice > 0 || labour > 0) grams * 1.08 * price + (if (st != null) stonePrice * n else 0.0) + labour else 0.0
    return ForgeResult(m, st, n, vol, grams, vol / 1000, dims, notes, bom, cost)
}

fun Design.specText(r: ForgeResult): String = buildList {
    add("TELCHAR FORGE · ${if (mode == "ring") "Ring" else "Pendant"} spec")
    add("Metal: ${r.metal.name}")
    r.dims.forEach { add("${it.first}: ${it.second}") }
    add("Est. metal weight: ${f2(r.grams)} g (volume ${f1(r.volume)} mm³)")
    add("Wax model ≈ ${f2(r.waxGrams)} g")
    add(r.stone?.let { "Stone: ${r.count} × ${it.gem.name} $shape ${f1(it.l)} mm, ≈ ${f2(it.ct * r.count)} ct total, $setting" } ?: "No stone")
    add("Bill of materials:"); r.bom.forEach { add(" - $it") }
    if (r.notes.isNotEmpty()) { add("Notes:"); r.notes.forEach { add(" - $it") } }
    if (r.cost > 0) add("Quote estimate: ${f2(r.cost)}")
}.joinToString("\n")

// ---------------- drawing: builds a Figure for FigureView ----------------

private val SCI = Regex("-?\\d+(\\.\\d+)?[eE]-?\\d+")

/** Path data must use plain decimals: Double.toString can emit scientific notation for tiny values. */
private fun clean(d: String) = SCI.replace(d) { String.format(java.util.Locale.ROOT, "%.4f", it.value.toDouble()) }

private class Fb {
    val items = mutableListOf<FigItem>()
    fun p(d: String, s: String? = null, f: String? = null, w: Double = 1.5, dash: Boolean = false, o: Double = 1.0) {
        items += FigPath(clean(d), s ?: if (f == null) "ink" else null, f, w.toFloat(), dash, o.toFloat())
    }
    fun t(text: String, x: Double, y: Double, c: String = "muted", a: String = "s", z: Double = 10.0) { items += FigText(text, x.toFloat(), y.toFloat(), c, a, z.toFloat()) }
    fun circle(cx: Double, cy: Double, r: Double) = "M${cx - r},$cy a$r,$r 0 1,0 ${2 * r},0 a$r,$r 0 1,0 ${-2 * r},0 Z"
    fun line(x1: Double, y1: Double, x2: Double, y2: Double, s: String, w: Double = 1.5, o: Double = 1.0) = p("M$x1,$y1 L$x2,$y2", s = s, w = w, o = o)
    fun dim(x1: Double, y1: Double, x2: Double, y2: Double, label: String, side: Int = -1) {
        line(x1, y1, x2, y2, "mith", 0.8)
        val a = atan2(y2 - y1, x2 - x1); val h = 4.0
        listOf(Triple(x1, y1, 1), Triple(x2, y2, -1)).forEach { (x, y, d) ->
            p("M${x + d * h * cos(a - 0.4)},${y + d * h * sin(a - 0.4)} L$x,$y L${x + d * h * cos(a + 0.4)},${y + d * h * sin(a + 0.4)}", s = "mith", w = 0.8)
        }
        if (label.isNotEmpty()) t(label, (x1 + x2) / 2, (y1 + y2) / 2 + if (side < 0) -4.0 else 11.0, "mith", "m", 9.0)
    }
}

private fun pathOf(pts: List<Pt>, ox: Double, oy: Double, k: Double) =
    "M" + pts.joinToString(" L") { (x, y) -> String.format(java.util.Locale.ROOT, "%.1f,%.1f", ox + x * k, oy + y * k) } + " Z"

fun Design.draw(r: ForgeResult): Figure {
    val b = Fb()
    val mc = r.metal.color; val st = r.stone; val sc = st?.gem?.color ?: "#FFFFFF"
    if (mode == "ring") {
        val id = 11.63 + 0.8128 * us; val od = id + 2 * thick
        val extra = if (st != null && setting != "flush" && setting != "channel") st.d + 4 else 2.0
        val k = min(185 / (od + extra), 165 / od); val cx = 92.0
        val ro = od / 2 * k; val ri = id / 2 * k; val cy = 209 - ro
        b.p("M${cx - ro},$cy a$ro,$ro 0 1,0 ${2 * ro},0 a$ro,$ro 0 1,0 ${-2 * ro},0 Z M${cx - ri},$cy a$ri,$ri 0 1,1 ${2 * ri},0 a$ri,$ri 0 1,1 ${-2 * ri},0 Z", f = mc, o = 0.85)
        b.p(b.circle(cx, cy, (ro + ri) / 2), s = "ember", w = 0.7, dash = true, o = 0.7)
        b.dim(cx - ri, cy, cx + ri, cy, "ID ${f2(id)}")
        b.dim(cx - ro, cy + ro + 12, cx + ro, cy + ro + 12, "OD ${f2(od)}", 1)
        if (st != null) {
            val top = cy - ro; val w = st.w * k; val crown = st.d * 0.28 * k; val pav = st.d * 0.72 * k; val gy = top - pav - 2
            when {
                setting == "flush" -> {
                    val g = top + 2
                    b.p("M${cx - w / 2},$g L${cx + w / 2},$g L$cx,${g + min(pav, (ro - ri) * 0.9)} Z", f = sc, o = 0.55)
                    b.p("M${cx - w / 2},$g L${cx + w / 2},$g", s = "ink", w = 0.8)
                }
                setting == "channel" -> b.p("M${cx - w / 2},${top + 1} L${cx - w * 0.35},${top - crown} L${cx + w * 0.35},${top - crown} L${cx + w / 2},${top + 1} Z", f = sc, o = 0.6)
                else -> {
                    val shp = if (shape == "cabochon")
                        "M${cx - w / 2},$gy Q${cx - w / 2},${gy - crown * 2.6} $cx,${gy - crown * 2.6} Q${cx + w / 2},${gy - crown * 2.6} ${cx + w / 2},$gy Z"
                    else "M${cx - w / 2},$gy L${cx - w * 0.28},${gy - crown} L${cx + w * 0.28},${gy - crown} L${cx + w / 2},$gy L$cx,${gy + pav} Z"
                    b.p(shp, f = sc, o = 0.6); b.p(shp, s = "ink", w = 0.8)
                    if (setting == "bezel") {
                        b.p("M${cx - w / 2 - 2},${top + 1} L${cx - w / 2 - 2},${gy - crown * 0.6} M${cx + w / 2 + 2},${top + 1} L${cx + w / 2 + 2},${gy - crown * 0.6}", s = mc, w = 3.0)
                        b.p("M${cx - w / 2 - 3},${gy + pav * 0.2} L${cx + w / 2 + 3},${gy + pav * 0.2} L${cx + w / 2 + 3},${top + 2} L${cx - w / 2 - 3},${top + 2} Z", f = mc, o = 0.55)
                    } else {
                        val kk = setting.first().digitToInt()
                        val xs = if (kk == 4) listOf(-0.5, 0.5) else listOf(-0.5, 0.0, 0.5)
                        xs.forEach { xx -> val x = cx + xx * (w + 3); b.p("M$x,${top + 1} L$x,${gy - crown * 0.8}", s = mc, w = 2.4) }
                        b.p("M${cx - w * 0.35},${top + 1} L${cx - w * 0.2},${gy + pav * 0.6} L${cx + w * 0.2},${gy + pav * 0.6} L${cx + w * 0.35},${top + 1}", s = mc, w = 1.6)
                    }
                }
            }
            b.t("${st.gem.name} ${f1(st.l)}${if (st.l != st.w) "×" + f1(st.w) else ""} mm", 255.0, 30.0, "ink", "m", 9.0)
        }
        b.t("FRONT", 8.0, 14.0, "faint", "s", 9.0)
        // top view
        val k2 = min(110 / max(od, 1.0), 150 / maxOf(width + 8, if (st != null) st.l + 4 else 0.0, 1.0))
        val tx = 255.0; val ty = 110.0; val half = od / 2 * k2; val wy = width / 2 * k2
        b.p("M${tx - half},${ty - wy} h${half * 2} v${wy * 2} h${-half * 2} Z", f = mc, o = 0.8)
        for (i in 1 until 6) b.line(tx - half + i * half / 3, ty - wy, tx - half + i * half / 3, ty + wy, "void", 0.6, 0.25)
        b.dim(tx + half + 10, ty - wy, tx + half + 10, ty + wy, "", 1)
        b.t(f1(width), tx + half + 14, ty + 3, "mith", "s", 9.0)
        if (st != null) {
            val nn = r.count
            val step = if (setting == "channel") st.l * k2 else 0.0
            val start = -(nn - 1) / 2.0 * step
            for (i in 0 until nn) {
                val ox = tx + start + i * step
                val pts = if (setting == "channel") outline(shape, st.w, st.l) else outline(shape, st.l, st.w)
                val pd = pathOf(pts, ox, ty, k2)
                if (setting == "bezel") b.p(pathOf(outline(shape, st.l + 1.4, st.w + 1.4), ox, ty, k2), s = "ink", f = mc, w = 0.6)
                b.p(pd, f = sc, o = 0.7); b.p(pd, s = "ink", w = 0.7)
                if (setting.endsWith("prong")) {
                    val kk = setting.first().digitToInt()
                    for (j in 0 until kk) {
                        val a = j.toDouble() / kk * 2 * PI + if (kk == 4) PI / 4 else 0.0
                        b.p(b.circle(ox + cos(a) * st.w / 2 * k2, ty + sin(a) * st.l / 2 * k2, max(2.0, st.w * 0.07 * k2)), s = "ink", f = mc, w = 0.5)
                    }
                }
            }
            if (setting == "channel") {
                b.line(tx - half, ty - st.l / 2 * k2 - 1, tx + half, ty - st.l / 2 * k2 - 1, mc, 2.0)
                b.line(tx - half, ty + st.l / 2 * k2 + 1, tx + half, ty + st.l / 2 * k2 + 1, mc, 2.0)
            }
        }
        b.t("TOP", 186.0, 14.0, "faint", "s", 9.0)
        // profile inset
        val pk = 7.0; val px = 255.0; val py = 198.0; val pw = width * pk / 2; val ph = thick * pk
        val prof = when (profile) {
            "flat" -> "M${px - pw},$py L${px + pw},$py L${px + pw},${py - ph} L${px - pw},${py - ph} Z"
            "comfort" -> "M${px - pw},${py - ph * 0.15} Q$px,${py + ph * 0.25} ${px + pw},${py - ph * 0.15} Q${px + pw},${py - ph * 1.25} $px,${py - ph * 1.25} Q${px - pw},${py - ph * 1.25} ${px - pw},${py - ph * 0.15} Z"
            "knife" -> "M${px - pw},$py L${px + pw},$py L$px,${py - ph * 1.4} Z"
            else -> "M${px - pw},$py L${px + pw},$py Q${px + pw},${py - ph * 1.3} $px,${py - ph * 1.3} Q${px - pw},${py - ph * 1.3} ${px - pw},$py Z"
        }
        b.p(prof, f = mc, o = 0.85)
        b.t("$profile ${f1(width)}×${f1(thick)}", px, py + 14, "muted", "m", 9.0)
    } else {
        val pts = outline(pShape, pH, pW)
        val k = min(190 / (pH + 10), 220 / (pW + 10)); val cx = 150.0; val cy = 128.0
        b.p(pathOf(pts, cx, cy, k), f = mc, o = 0.85)
        if (border == "twisted") b.p(pathOf(outline(pShape, pH - 1.2, pW - 1.2), cx, cy, k), s = "void", w = 2.2, dash = true, o = 0.5)
        if (border == "beaded") {
            val raw = outline(pShape, pH - 1.2, pW - 1.2)
            resample(raw, (perimeter(raw) / 1.2).roundToInt()).forEach { (x, y) -> b.p(b.circle(cx + x * k, cy + y * k, max(1.2, 0.45 * k)), f = "void", o = 0.45) }
        }
        val topY = pts.minOf { it.second } * k + cy
        if (bail == "tube") {
            b.p("M${cx - 3.2 * k / 2},${topY - 3.2 * k} h${3.2 * k} v${3.2 * k} h${-3.2 * k} Z", s = "ink", f = mc, w = 0.6)
            b.p(b.circle(cx, topY - 1.6 * k, 1.1 * k), f = "void")
        }
        if (bail == "loop") b.p(b.circle(cx, topY - 2.6 * k, 2.5 * k), s = mc, w = max(1.5, k))
        if (st != null) {
            if (setting == "bezel" || setting == "flush" || setting == "channel") b.p(pathOf(outline(shape, st.l + 1.4, st.w + 1.4), cx, cy, k), s = "ink", f = mc, w = 0.6)
            val sp = pathOf(outline(shape, st.l, st.w), cx, cy, k)
            b.p(sp, f = sc, o = 0.75); b.p(sp, s = "ink", w = 0.7)
            if (setting.endsWith("prong")) {
                val kk = setting.first().digitToInt()
                for (j in 0 until kk) {
                    val a = j.toDouble() / kk * 2 * PI + if (kk == 4) PI / 4 else 0.0
                    b.p(b.circle(cx + cos(a) * st.w / 2 * k, cy + sin(a) * st.l / 2 * k, max(2.0, st.w * 0.07 * k)), s = "ink", f = mc, w = 0.5)
                }
            }
        }
        val minX = pts.minOf { it.first } * k + cx; val maxX = pts.maxOf { it.first } * k + cx; val maxY = pts.maxOf { it.second } * k + cy
        b.dim(minX, maxY + 12, maxX, maxY + 12, "${f1(pW)} mm", 1)
        b.dim(maxX + 14, topY, maxX + 14, maxY, "", 1)
        b.t(f1(pH), maxX + 18, cy + 3, "mith", "s", 9.0)
    }
    return Figure("", 340f, 240f, b.items)
}
