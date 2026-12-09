package com.telchar.codex.ui.forge

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * A parametric piece builder: one set of choices (style, size, band, stone, setting, finish) becomes a full
 * Studio scene. The app can open the result in the Studio for free editing; the web preview runs the same code.
 */
data class Config(
    val style: String = "solitaire",      // solitaire, halo, trilogy, eternity, band, pendant
    val us: Double = 7.0,
    val profile: String = "comfort",
    val wTop: Double = 2.6, val wBot: Double = 2.0,
    val tTop: Double = 1.8, val tBot: Double = 1.5,
    val cut: String = "round", val size: Double = 6.5, val gem: Int = 0,
    val setting: String = "claws",        // claws, bezel, basket
    val claws: Int = 6, val clawR: Double = 0.0, val gallery: Boolean = true,
    val clawExtra: Double = 0.0,          // extra claw length over the stone, left on for trimming at the bench
    val lift: Double = 0.7,               // culet height over the band
    val sideCut: String = "round", val sideSize: Double = 4.0, val sideAngle: Double = 25.0, val sideGem: Int = 0,
    val eterSize: Double = 2.2, val eterSpread: Double = 360.0,
    val texture: String = "none",         // none, hammer, flutes, knurl, florentine, bark
    val textureDepth: Double = 0.09,
    val shapeOutline: String = "oval",    // pendant plate shape
    val inscription: String = "",         // engraved inside ring styles
    val alloy: Int = 4,
)

object Configurator {
    val STYLES = listOf("solitaire" to "Solitaire", "halo" to "Halo", "trilogy" to "Three-stone", "eternity" to "Eternity", "band" to "Band", "pendant" to "Bezel pendant")
    val TEXTURES = listOf("none" to "Polished", "hammer" to "Hammered", "flutes" to "Flutes", "knurl" to "Knurl", "florentine" to "Florentine", "bark" to "Bark")

    private fun textureMods(c: Config): List<Mod> = when (c.texture) {
        "hammer" -> listOf(Mod("hammer", c.textureDepth, 1.3))
        "flutes" -> listOf(Mod("texture", c.textureDepth, 0.7, 0.0))
        "knurl" -> listOf(Mod("texture", c.textureDepth, 0.8, 1.0))
        "florentine" -> listOf(Mod("texture", c.textureDepth, 0.6, 2.0))
        "bark" -> listOf(Mod("texture", c.textureDepth, 1.0, 3.0))
        else -> emptyList()
    }

    private fun shank(c: Config) = SObj(0, "Shank", "shank",
        mapOf("us" to c.us, "wTop" to c.wTop, "wBot" to c.wBot, "tTop" to c.tTop, "tBot" to c.tBot), s = c.profile)

    /** A stone with its setting, seated on whatever metal is already under it. */
    private fun setStone(s0: Scene, g: SObj, c: Config, claws: Int): Scene {
        var s = s0.add(g); val gs = s.selected!!
        s = when (c.setting) {
            "bezel" -> {
                // a bezel cup carried down into the band so it is one piece with it
                val d = Geo3D.gemDims(gs.s, gs.n("size")); val k = Studio.gemKit(gs, "bezel").first()
                val m = Studio.matrix(gs.copy(sx = 1.0, sy = 1.0, sz = 1.0))
                // reach the lowest point of the band under the cup's rim, so the whole wall sits in metal
                val rx = d.w / 2 + 0.3; val rz = d.l / 2 + 0.3
                val reach = listOf(0.0 to 0.0, rx to 0.0, -rx to 0.0, 0.0 to rz, 0.0 to -rz).mapNotNull { (a, b) -> Studio.depthBelow(s0, gs, a, b) }.maxOrNull()
                val sink = (reach ?: (d.pav + c.lift)) + 0.4
                val p = Studio.apply(m, doubleArrayOf(0.0, -sink, 0.0))
                s.add(k.copy(x = p[0], y = p[1], z = p[2], p = k.p + ("h" to sink + d.girdle + d.crown * 0.45)))
            }
            "basket" -> s.addAll(Studio.kitOn(s, gs, "basket", claws, extra = c.clawExtra))
            else -> s.addAll(Studio.kitOn(s, gs, "prongs", claws, c.clawR, c.clawExtra)).let { if (c.gallery) it.addAll(Studio.gemKit(gs, "gallery")) else it }
        }
        return s.select(gs.id)
    }

    fun build(c: Config): Scene {
        var s = Scene(metal = c.alloy.coerceIn(0, METALS.lastIndex))
        val rTop = Geo3D.ringId(c.us) / 2 + c.tTop
        when (c.style) {
            "solitaire", "halo" -> {
                s = s.add(shank(c))
                val d = Geo3D.gemDims(c.cut, c.size)
                val halo = c.style == "halo"
                val g = SObj(0, "Centre stone", "gem", mapOf("size" to c.size), s = c.cut, mat = "gem", gem = c.gem, y = rTop + d.pav + c.lift + (if (halo) 0.6 else 0.0))
                s = setStone(s, g, c, c.claws)
                if (halo) {
                    val gs = s.selected!!
                    val kit = Studio.gemKit(gs, "halo")
                    s = s.addAll(kit)
                    // four posts carry the halo frame down to the band
                    val frame = kit.first { it.kind == "wire" }; val wr = frame.n("wire")
                    val dd = Geo3D.gemDims(c.cut, c.size); val m = Studio.matrix(gs.copy(sx = 1.0, sy = 1.0, sz = 1.0))
                    val fr = frame.pts.maxOf { kotlin.math.hypot(it.first, it.second) }
                    val ly = -dd.girdle - 0.15 - (kit.first { it.kind == "gem" }.n("size")) * 0.5 - wr * 2
                    val posts = List(4) { i -> val a = PI / 4 + PI / 2 * i; val p = Studio.apply(m, doubleArrayOf(cos(a) * fr * 0.98, ly, sin(a) * fr * 0.98))
                        SObj(0, "Halo post ${i + 1}", "prong", mapOf("r" to max(0.35, wr), "h" to wr * 2.5, "lean" to 0.0, "tip" to 1.0), x = p[0], y = p[1], z = p[2], rx = gs.rx, ry = gs.ry, rz = gs.rz) }
                    s = s.addAll(Studio.seat(s, gs, posts)).select(gs.id)
                }
            }
            "trilogy" -> {
                s = s.add(shank(c))
                val d = Geo3D.gemDims(c.cut, c.size)
                s = setStone(s, SObj(0, "Centre stone", "gem", mapOf("size" to c.size), s = c.cut, mat = "gem", gem = c.gem, y = rTop + d.pav + c.lift), c, c.claws)
                val centre = s.selected!!
                val ds = Geo3D.gemDims(c.sideCut, c.sideSize)
                // keep the side stones clear of the centre stone whatever the sizes
                val rr = rTop + ds.pav + c.lift * 0.8
                val need = (d.w / 2 + ds.w / 2 + 0.6 + 2 * (if (c.setting == "claws") 0.5 else 0.6))
                val minAng = 2 * kotlin.math.asin((need / 2 / rr).coerceAtMost(0.99)) * 180 / PI
                val ang = max(c.sideAngle, minAng)
                for (side in listOf(-1, 1)) {
                    val deg = ang * side; val a = deg * PI / 180
                    val g = SObj(0, if (side < 0) "Left stone" else "Right stone", "gem", mapOf("size" to c.sideSize), s = c.sideCut, mat = "gem", gem = c.sideGem, x = rr * sin(a), y = rr * cos(a), rz = -deg)
                    s = setStone(s, g, c.copy(gallery = false), min(c.claws, 4))
                }
                s = s.select(centre.id)
            }
            "eternity" -> {
                s = s.add(shank(c.copy(wBot = c.wTop, tBot = c.tTop)))
                val rOut = Geo3D.ringId(c.us) / 2 + c.tTop
                val spread = c.eterSpread.coerceIn(30.0, 360.0)
                val arc = 2 * PI * rOut * spread / 360
                val count = max(1, floor(arc / (c.eterSize + 0.25)).toInt())
                val g = SObj(0, "Eternity stones", "gem", mapOf("size" to c.eterSize), s = c.cut.takeIf { it in setOf("round", "princess", "asscher", "cushion") } ?: "round", mat = "gem", gem = c.gem,
                    mods = listOf(Mod("polar", count.toDouble(), rOut - 0.2, if (spread >= 359.9) 360.0 else spread, 2)))
                s = s.add(g); val gs = s.selected!!
                s = s.addAll(Studio.gemKit(gs.copy(mods = emptyList()), "cutter").map { it.copy(mods = gs.mods) }).select(gs.id)
            }
            "band" -> {
                val t = c.tTop; val w = c.wTop
                val len = (Geo3D.ringId(c.us) + t) * PI
                s = s.add(SObj(0, "Band", "strip", mapOf("w" to len, "h" to t, "d" to w, "res" to 0.35),
                    mods = listOf(Mod("smooth", 2.0, 0.3)) + textureMods(c) + Mod("bend", (Geo3D.ringId(c.us) + t) / 2, -t / 2)))
            }
            "pendant" -> {
                val d = Geo3D.gemDims(c.cut, c.size)
                val l = d.l + 3.5; val wdt = d.w + 3.5
                s = s.add(SObj(0, "Back plate", "plate", mapOf("l" to l, "w" to wdt, "t" to 0.7, "bevel" to 0.2), s = c.shapeOutline))
                val gy = 0.7 + (if (c.cut == "cabochon") d.pav else d.pav + 0.4)
                s = s.add(SObj(0, "Stone", "gem", mapOf("size" to c.size), s = c.cut, mat = "gem", gem = c.gem, y = gy)); val g = s.selected!!
                val k = Studio.gemKit(g, "bezel").first()
                val h = gy - 0.6 + d.girdle + d.crown * 0.45
                s = s.add(k.copy(y = 0.6, p = k.p + ("h" to h)))
                s = s.add(SObj(0, "Bail", "jumpring", mapOf("id" to 3.0, "wire" to 0.9), z = -l / 2 - 2.4 + 0.6, y = 0.35, ry = 90.0))
                s = s.select(g.id)
            }
        }
        // a texture on a ring style goes on the shank
        if (c.style != "band" && c.texture != "none") s.objs.firstOrNull { it.kind == "shank" }?.let { sh ->
            s = s.replace(sh.copy(mods = listOf(Mod("subdiv", 1.0)) + textureMods(c)))
        }
        if (c.inscription.isNotBlank()) s.objs.firstOrNull { it.mat == "metal" && Studio.ringUs(it) != null }?.let { band ->
            Studio.inscription(band, c.inscription)?.let { s = s.add(it) }
        }
        return s
    }

    /** Casting-ready: every cutter (seats, lettering) cut from the band, then all metal fused into one solid. */
    fun cast(s: Scene): Scene = StudioLessons.unionMetal(StudioLessons.cutAll(s))
}
