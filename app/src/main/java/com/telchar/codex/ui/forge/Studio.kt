package com.telchar.codex.ui.forge

import org.json.JSONArray
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/* Forge Studio: a free-form jewellery CAD scene in the spirit of JewelCAD, MatrixGold and Blender.
   Objects are parametric (a kind plus numbers), carry a stack of modifiers, a transform and a material.
   Booleans bake their result into a "mesh" object. Units are millimetres, Y is up, the floor is Y = 0.
   Everything in this file is plain Kotlin (org.json aside) so it can be tested off-device. */

private const val TAU = PI * 2

/** A modifier in an object's stack. a, b, c are its numbers; axis is 0 = X, 1 = Y, 2 = Z. */
data class Mod(val type: String, val a: Double = 0.0, val b: Double = 0.0, val c: Double = 0.0, val axis: Int = 1, val on: Boolean = true)

/** A baked triangle soup (boolean results, imports). Compared by identity. */
class Baked(val t: DoubleArray)

data class SObj(
    val id: Long,
    val name: String,
    val kind: String,
    val p: Map<String, Double> = emptyMap(),
    val s: String = "",
    val pts: List<Pair<Double, Double>> = emptyList(),
    val rail: List<Pair<Double, Double>> = emptyList(),
    val mat: String = "metal",
    val gem: Int = 0,
    val x: Double = 0.0, val y: Double = 0.0, val z: Double = 0.0,
    val rx: Double = 0.0, val ry: Double = 0.0, val rz: Double = 0.0,
    val sx: Double = 1.0, val sy: Double = 1.0, val sz: Double = 1.0,
    val mods: List<Mod> = emptyList(),
    val baked: Baked? = null,
    val hidden: Boolean = false,
    val locked: Boolean = false,
    val layer: Int = 0,
    /** Alloy for this part, or -1 to use the scene's metal (two-tone work). */
    val metal: Int = -1,
    /** Path (in the floor plane) for the Along curve and Flow modifiers. */
    val path: List<Pair<Double, Double>> = emptyList(),
) {
    fun n(key: String): Double = p[key] ?: Studio.defaults(kind)[key] ?: 0.0
    fun with(key: String, v: Double) = copy(p = p + (key to v))
}

data class Scene(val objs: List<SObj> = emptyList(), val sel: Long? = null, val metal: Int = 4, val nextId: Long = 1, val extra: Set<Long> = emptySet()) {
    val selected: SObj? get() = objs.firstOrNull { it.id == sel }
    /** The primary selection plus any objects added to it. */
    val group: List<SObj> get() = objs.filter { it.id == sel || it.id in extra }
    fun replace(o: SObj) = copy(objs = objs.map { if (it.id == o.id) o else it })
    fun add(o: SObj) = copy(objs = objs + o.copy(id = nextId), sel = nextId, nextId = nextId + 1, extra = emptySet())
    fun addAll(list: List<SObj>): Scene { var s = this; list.forEach { s = s.add(it) }; return s }
    fun remove(id: Long) = copy(objs = objs.filter { it.id != id }, sel = if (sel == id) null else sel, extra = extra - id)
    fun select(id: Long?) = copy(sel = id, extra = emptySet())
}

/** A world-space line for the viewport overlay: 6 numbers and an ARGB colour. */
class Seg(val a: DoubleArray, val color: Int)

object Studio {
    /** Kinds the Add menu offers, grouped. Each is (kind, label). */
    val PRIMITIVES = listOf("box" to "Box", "sphere" to "Sphere", "cylinder" to "Cylinder", "cone" to "Cone", "torus" to "Torus", "tube" to "Tube", "capsule" to "Capsule", "plate" to "Plate", "strip" to "Fine strip")
    val PARTS = listOf(
        "shank" to "Ring shank", "gem" to "Gem", "prong" to "Prong", "bezel" to "Bezel cup", "gallery" to "Gallery rail", "bead" to "Bead",
        "jumpring" to "Jump ring", "bail" to "Bail", "twist" to "Twisted wire", "scroll" to "Filigree scroll", "rope" to "Rope border",
        "beadwire" to "Beaded wire", "chain" to "Chain", "heart" to "Heart", "star" to "Star", "leaf" to "Leaf", "text" to "Lettering", "cutter" to "Seat cutter", "sprue" to "Casting sprue",
    )
    val CURVE_KINDS = listOf("revolve" to "Revolve", "extrude" to "Extrude", "wire" to "Wire on path", "sweepring" to "Ring from profile", "railsweep" to "Rail sweep", "loft" to "Loft A→B")
    val MODS = listOf(
        "array" to "Linear array", "polar" to "Polar array", "mirror" to "Mirror", "twist" to "Twist", "taper" to "Taper", "bend" to "Bend to ring",
        "subdiv" to "Subdivide", "smooth" to "Smooth", "hammer" to "Hammer texture", "texture" to "Surface pattern", "inflate" to "Inflate", "solidify" to "Shell", "alongpath" to "Array on curve", "flow" to "Flow along curve",
    )
    val CUTS = listOf("round", "oval", "princess", "cushion", "emerald", "asscher", "radiant", "baguette", "pear", "marquise", "heart", "trillion", "cabochon")
    val PLATES = listOf("circle", "oval", "square", "cushion", "hexagon", "octagon", "pear", "marquise", "heart", "shield")

    fun label(kind: String) = (PRIMITIVES + PARTS + CURVE_KINDS + listOf("mesh" to "Mesh")).firstOrNull { it.first == kind }?.second ?: kind

    fun defaults(kind: String): Map<String, Double> = when (kind) {
        "box" -> mapOf("w" to 10.0, "h" to 4.0, "d" to 6.0, "bevel" to 0.0)
        "sphere" -> mapOf("r" to 4.0, "seg" to 24.0)
        "strip" -> mapOf("w" to 59.7, "h" to 1.7, "d" to 4.0, "res" to 0.4)
        "cylinder" -> mapOf("r" to 3.0, "h" to 6.0, "seg" to 32.0)
        "cone" -> mapOf("r" to 4.0, "r2" to 0.0, "h" to 6.0, "seg" to 32.0)
        "torus" -> mapOf("R" to 9.0, "r" to 1.2, "seg" to 64.0, "arc" to 360.0)
        "tube" -> mapOf("r" to 4.0, "wall" to 0.8, "h" to 5.0, "seg" to 48.0)
        "capsule" -> mapOf("r" to 1.5, "len" to 8.0)
        "plate" -> mapOf("l" to 20.0, "w" to 15.0, "t" to 1.2, "bevel" to 0.35)
        "shank" -> mapOf("us" to 7.0, "wTop" to 3.0, "wBot" to 2.2, "tTop" to 1.8, "tBot" to 1.5, "gap" to 0.0)
        "gem" -> mapOf("size" to 6.5)
        "prong" -> mapOf("r" to 0.45, "h" to 5.0, "lean" to 0.0, "tip" to 0.85)
        "bezel" -> mapOf("size" to 6.5, "wall" to 0.5, "h" to 3.0)
        "gallery" -> mapOf("size" to 6.5, "wire" to 0.5, "drop" to 1.8)
        "bead" -> mapOf("r" to 0.6)
        "jumpring" -> mapOf("id" to 4.0, "wire" to 0.8)
        "bail" -> mapOf("w" to 3.0, "l" to 8.0, "wire" to 0.9)
        "twist" -> mapOf("len" to 20.0, "wire" to 0.5, "strands" to 2.0, "pitch" to 2.0)
        "scroll" -> mapOf("size" to 8.0, "turns" to 2.5, "wire" to 0.35)
        "rope" -> mapOf("R" to 9.0, "wire" to 0.4, "strands" to 2.0, "pitch" to 2.0)
        "beadwire" -> mapOf("R" to 9.0, "bead" to 0.5)
        "chain" -> mapOf("links" to 12.0, "l" to 5.0, "w" to 3.2, "wire" to 0.8, "curve" to 0.0)
        "heart" -> mapOf("size" to 12.0, "t" to 1.5, "dome" to 0.0)
        "star" -> mapOf("size" to 12.0, "t" to 1.5, "points" to 5.0, "inner" to 0.45)
        "leaf" -> mapOf("l" to 16.0, "w" to 7.0, "t" to 0.8, "veins" to 1.0)
        "text" -> mapOf("h" to 3.0, "wire" to 0.25)
        "cutter" -> mapOf("size" to 6.5, "hole" to 0.6, "depth" to 6.0)
        "sprue" -> mapOf("d" to 2.5, "h" to 6.0, "flare" to 1.6)
        "revolve" -> mapOf("seg" to 48.0, "angle" to 360.0)
        "extrude" -> mapOf("depth" to 1.5, "bevel" to 0.0)
        "wire" -> mapOf("wire" to 0.6, "closed" to 0.0)
        "sweepring" -> mapOf("us" to 7.0, "seg" to 96.0)
        "railsweep" -> mapOf("r" to 0.8, "flat" to 1.0, "end" to 1.0)
        "loft" -> mapOf("h" to 6.0, "twist" to 0.0, "bulge" to 0.0)
        else -> emptyMap()
    }

    /** Slider ranges for a kind's numbers: key, label, min, max, step. */
    fun params(kind: String): List<Param> = when (kind) {
        "box" -> listOf(Param("w", "Width", 0.5, 60.0, 0.1), Param("h", "Height", 0.5, 60.0, 0.1), Param("d", "Depth", 0.5, 60.0, 0.1), Param("bevel", "Bevel", 0.0, 5.0, 0.05))
        "strip" -> listOf(Param("w", "Length", 1.0, 120.0, 0.1), Param("h", "Thickness", 0.3, 10.0, 0.05), Param("d", "Width", 0.5, 40.0, 0.1), Param("res", "Mesh detail", 0.15, 3.0, 0.05))
        "sphere" -> listOf(Param("r", "Radius", 0.2, 30.0, 0.05), Param("seg", "Segments", 8.0, 64.0, 2.0))
        "cylinder" -> listOf(Param("r", "Radius", 0.1, 30.0, 0.05), Param("h", "Height", 0.1, 60.0, 0.1), Param("seg", "Segments", 3.0, 96.0, 1.0))
        "cone" -> listOf(Param("r", "Base radius", 0.1, 30.0, 0.05), Param("r2", "Top radius", 0.0, 30.0, 0.05), Param("h", "Height", 0.1, 60.0, 0.1), Param("seg", "Segments", 3.0, 96.0, 1.0))
        "torus" -> listOf(Param("R", "Ring radius", 1.0, 40.0, 0.1), Param("r", "Wire radius", 0.1, 8.0, 0.05), Param("arc", "Arc", 10.0, 360.0, 5.0), Param("seg", "Segments", 12.0, 128.0, 4.0))
        "tube" -> listOf(Param("r", "Outer radius", 0.5, 40.0, 0.05), Param("wall", "Wall", 0.1, 10.0, 0.05), Param("h", "Height", 0.2, 60.0, 0.1), Param("seg", "Segments", 6.0, 128.0, 2.0))
        "capsule" -> listOf(Param("r", "Radius", 0.1, 10.0, 0.05), Param("len", "Length", 0.0, 60.0, 0.1))
        "plate" -> listOf(Param("l", "Length", 2.0, 80.0, 0.5), Param("w", "Width", 2.0, 80.0, 0.5), Param("t", "Thickness", 0.3, 8.0, 0.05), Param("bevel", "Edge bevel", 0.0, 2.0, 0.05))
        "shank" -> listOf(Param("us", "US size", 2.0, 16.0, 0.25), Param("wTop", "Width at top", 1.0, 16.0, 0.1), Param("wBot", "Width at base", 1.0, 16.0, 0.1), Param("tTop", "Thick at top", 0.8, 5.0, 0.05), Param("tBot", "Thick at base", 0.8, 5.0, 0.05), Param("gap", "Open gap", 0.0, 120.0, 1.0, "°"))
        "gem" -> listOf(Param("size", "Length", 0.7, 25.0, 0.05))
        "prong" -> listOf(Param("r", "Radius", 0.2, 1.2, 0.05), Param("h", "Height", 1.0, 15.0, 0.1), Param("lean", "Lean in", 0.0, 30.0, 1.0, "°"), Param("tip", "Tip taper", 0.4, 1.3, 0.05, "×"))
        "bezel" -> listOf(Param("size", "Stone length", 1.0, 25.0, 0.05), Param("wall", "Wall", 0.2, 2.0, 0.05), Param("h", "Height", 0.5, 10.0, 0.1))
        "gallery" -> listOf(Param("size", "Stone length", 1.0, 25.0, 0.05), Param("wire", "Wire radius", 0.2, 1.2, 0.05), Param("drop", "Drop", 0.0, 8.0, 0.1))
        "bead" -> listOf(Param("r", "Radius", 0.1, 5.0, 0.05))
        "jumpring" -> listOf(Param("id", "Inside Ø", 1.0, 20.0, 0.1), Param("wire", "Wire Ø", 0.3, 3.0, 0.05))
        "bail" -> listOf(Param("w", "Width", 1.0, 10.0, 0.1), Param("l", "Length", 3.0, 20.0, 0.1), Param("wire", "Wire Ø", 0.4, 3.0, 0.05))
        "twist" -> listOf(Param("len", "Length", 2.0, 80.0, 0.5), Param("wire", "Strand radius", 0.1, 1.5, 0.05), Param("strands", "Strands", 2.0, 4.0, 1.0, ""), Param("pitch", "Twist pitch", 0.5, 10.0, 0.1))
        "scroll" -> listOf(Param("size", "Size", 2.0, 40.0, 0.5), Param("turns", "Turns", 0.5, 5.0, 0.25, ""), Param("wire", "Wire radius", 0.1, 1.5, 0.05))
        "rope" -> listOf(Param("R", "Radius", 2.0, 40.0, 0.1), Param("wire", "Strand radius", 0.1, 1.5, 0.05), Param("strands", "Strands", 2.0, 4.0, 1.0, ""), Param("pitch", "Twist pitch", 0.5, 10.0, 0.1))
        "chain" -> listOf(Param("links", "Links", 2.0, 80.0, 1.0, ""), Param("l", "Link length", 1.5, 20.0, 0.1), Param("w", "Link width", 1.0, 14.0, 0.1), Param("wire", "Wire Ø", 0.3, 3.0, 0.05), Param("curve", "Drape radius", 0.0, 60.0, 0.5))
        "beadwire" -> listOf(Param("R", "Radius", 2.0, 40.0, 0.1), Param("bead", "Bead radius", 0.15, 2.0, 0.05))
        "heart" -> listOf(Param("size", "Size", 3.0, 60.0, 0.5), Param("t", "Thickness", 0.3, 8.0, 0.05), Param("dome", "Dome", 0.0, 6.0, 0.1))
        "star" -> listOf(Param("size", "Size", 3.0, 60.0, 0.5), Param("t", "Thickness", 0.3, 8.0, 0.05), Param("points", "Points", 3.0, 12.0, 1.0, ""), Param("inner", "Inner ratio", 0.15, 0.9, 0.01, ""))
        "leaf" -> listOf(Param("l", "Length", 3.0, 60.0, 0.5), Param("w", "Width", 1.0, 30.0, 0.5), Param("t", "Thickness", 0.3, 4.0, 0.05), Param("veins", "Veins", 0.0, 1.0, 1.0, ""))
        "text" -> listOf(Param("h", "Letter height", 0.8, 20.0, 0.1), Param("wire", "Stroke radius", 0.08, 1.5, 0.02))
        "sprue" -> listOf(Param("d", "Diameter", 0.8, 6.0, 0.1), Param("h", "Length", 2.0, 20.0, 0.5), Param("flare", "Flare at the part", 1.0, 2.5, 0.05, "×"))
        "cutter" -> listOf(Param("size", "Stone length", 0.7, 25.0, 0.05), Param("hole", "Hole ratio", 0.0, 0.9, 0.05, ""), Param("depth", "Through depth", 1.0, 30.0, 0.5))
        "revolve" -> listOf(Param("seg", "Segments", 6.0, 128.0, 2.0, ""), Param("angle", "Angle", 10.0, 360.0, 5.0, "°"))
        "extrude" -> listOf(Param("depth", "Depth", 0.1, 40.0, 0.05), Param("bevel", "Bevel", 0.0, 2.0, 0.05))
        "wire" -> listOf(Param("wire", "Wire radius", 0.1, 4.0, 0.05), Param("closed", "Closed loop", 0.0, 1.0, 1.0, ""))
        "sweepring" -> listOf(Param("us", "US size", 2.0, 16.0, 0.25), Param("seg", "Segments", 24.0, 192.0, 8.0, ""))
        "loft" -> listOf(Param("h", "Height", 0.2, 40.0, 0.1), Param("twist", "Twist", -180.0, 180.0, 1.0, "°"), Param("bulge", "Belly", -0.5, 1.0, 0.01, ""))
        "railsweep" -> listOf(Param("r", "Section half-width", 0.1, 6.0, 0.05), Param("flat", "Section height ratio", 0.2, 2.0, 0.05, ""), Param("end", "End taper", 0.1, 1.0, 0.05, ""))
        else -> emptyList()
    }

    class Param(val key: String, val label: String, val min: Double, val max: Double, val step: Double, val unit: String = "mm")

    fun modParams(m: Mod): List<Triple<String, Pair<Double, Double>, Double>> = when (m.type) {
        "array" -> listOf(Triple("Count", 1.0 to 40.0, 1.0), Triple("Spacing", -40.0 to 40.0, 0.1), Triple("Rise", -10.0 to 10.0, 0.1))
        "polar" -> listOf(Triple("Count", 1.0 to 72.0, 1.0), Triple("Radius", 0.0 to 40.0, 0.1), Triple("Spread °", 10.0 to 360.0, 1.0))
        "mirror" -> listOf(Triple("Offset", -20.0 to 20.0, 0.1))
        "twist" -> listOf(Triple("Degrees", -1080.0 to 1080.0, 5.0))
        "taper" -> listOf(Triple("End scale", 0.0 to 3.0, 0.02))
        "bend" -> listOf(Triple("Ring radius", 3.0 to 60.0, 0.1), Triple("Lift", -10.0 to 10.0, 0.1))
        "subdiv" -> listOf(Triple("Levels", 1.0 to 3.0, 1.0))
        "smooth" -> listOf(Triple("Passes", 1.0 to 20.0, 1.0), Triple("Strength", 0.05 to 1.0, 0.05))
        "hammer" -> listOf(Triple("Depth", 0.01 to 0.6, 0.01), Triple("Facet size", 0.3 to 6.0, 0.1))
        "texture" -> listOf(Triple("Depth", 0.01 to 0.5, 0.01), Triple("Pitch", 0.2 to 4.0, 0.05), Triple("Pattern", 0.0 to 3.0, 1.0))
        "inflate" -> listOf(Triple("Amount", -2.0 to 2.0, 0.02))
        "solidify" -> listOf(Triple("Wall", 0.2 to 4.0, 0.05))
        "alongpath" -> listOf(Triple("Count", 1.0 to 120.0, 1.0), Triple("Lift", -10.0 to 10.0, 0.05))
        "flow" -> listOf(Triple("Stretch", 0.2 to 3.0, 0.01), Triple("Lift", -10.0 to 10.0, 0.05))
        else -> emptyList()
    }

    fun newMod(type: String) = when (type) {
        "array" -> Mod(type, 5.0, 3.0, 0.0, 0)
        "polar" -> Mod(type, 12.0, 0.0, 360.0, 2)
        "mirror" -> Mod(type, 0.0, axis = 0)
        "twist" -> Mod(type, 180.0, axis = 0)
        "taper" -> Mod(type, 0.6, axis = 1)
        "bend" -> Mod(type, 9.0, 0.0)
        "subdiv" -> Mod(type, 1.0)
        "smooth" -> Mod(type, 4.0, 0.5)
        "hammer" -> Mod(type, 0.12, 1.4)
        "texture" -> Mod(type, 0.08, 0.8, 0.0)
        "inflate" -> Mod(type, 0.2)
        "solidify" -> Mod(type, 0.8)
        "alongpath" -> Mod(type, 10.0, 0.0)
        "flow" -> Mod(type, 1.0, 0.0)
        else -> Mod(type)
    }

    // ---------------- mesh building ----------------
    private class Buf {
        var a = DoubleArray(1800); var n = 0
        fun put(q: DoubleArray) { if (n + 3 > a.size) a = a.copyOf(a.size * 2); a[n++] = q[0]; a[n++] = q[1]; a[n++] = q[2] }
        fun tri(x: DoubleArray, y: DoubleArray, z: DoubleArray) { put(x); put(y); put(z) }
        fun quad(x: DoubleArray, y: DoubleArray, z: DoubleArray, w: DoubleArray) { tri(x, y, z); tri(x, z, w) }
        fun band(A: List<DoubleArray>, B: List<DoubleArray>, closed: Boolean = true) {
            val m = A.size; for (i in 0 until if (closed) m else m - 1) { val j = (i + 1) % m; quad(A[i], A[j], B[j], B[i]) }
        }
        fun fan(ring: List<DoubleArray>, apex: DoubleArray, flip: Boolean = false) {
            val m = ring.size; for (i in 0 until m) { val j = (i + 1) % m; if (flip) tri(apex, ring[j], ring[i]) else tri(apex, ring[i], ring[j]) }
        }
        fun done(): DoubleArray = Geo3D.orient(Indexed.consistent(a.copyOf(n)))
    }

    private fun v(x: Double, y: Double, z: Double) = doubleArrayOf(x, y, z)
    private fun cat(parts: List<DoubleArray>): DoubleArray {
        val out = DoubleArray(parts.sumOf { it.size }); var o = 0
        for (a in parts) { System.arraycopy(a, 0, out, o, a.size); o += a.size }
        return out
    }
    private fun moved(t: DoubleArray, x: Double, y: Double, z: Double): DoubleArray {
        val o = t.copyOf(); var i = 0
        while (i < o.size) { o[i] += x; o[i + 1] += y; o[i + 2] += z; i += 3 }
        return o
    }
    /** Remaps every point; flips winding if the map mirrors. */
    private fun mapPts(t: DoubleArray, f: (Double, Double, Double, DoubleArray) -> Unit): DoubleArray {
        val o = DoubleArray(t.size); val q = DoubleArray(3); var i = 0
        while (i < t.size) { f(t[i], t[i + 1], t[i + 2], q); o[i] = q[0]; o[i + 1] = q[1]; o[i + 2] = q[2]; i += 3 }
        return o
    }
    private fun flipWinding(t: DoubleArray): DoubleArray {
        val o = t.copyOf(); var i = 0
        while (i < o.size) { for (k in 0 until 3) { val x = o[i + 3 + k]; o[i + 3 + k] = o[i + 6 + k]; o[i + 6 + k] = x }; i += 9 }
        return o
    }

    /** Closed polygon in XZ extruded along Y from 0 to h, with an optional bevel on the top edge. Works for concave outlines. */
    fun prism(outline: List<DoubleArray>, h: Double, bevel: Double = 0.0): DoubleArray {
        val o = Geo3D.ccw(outline); val b = Buf()
        val bv = min(bevel, h * 0.45)
        val ins = if (bv > 0) Geo3D.offset(o, -bv) else o
        val bot = o.map { v(it[0], 0.0, it[1]) }; val mid = o.map { v(it[0], h - bv, it[1]) }; val top = ins.map { v(it[0], h, it[1]) }
        b.band(mid, bot)
        if (bv > 0) b.band(top, mid)
        val tri = earcut(ins)
        for (k in tri.indices step 3) b.tri(top[tri[k]], top[tri[k + 1]], top[tri[k + 2]])
        val trb = earcut(o)
        for (k in trb.indices step 3) b.tri(bot[trb[k]], bot[trb[k + 2]], bot[trb[k + 1]])
        return b.done()
    }

    /** Ear-clipping triangulation of a simple polygon; returns index triples. */
    fun earcut(poly: List<DoubleArray>): IntArray {
        val n = poly.size; if (n < 3) return IntArray(0)
        var area = 0.0; for (i in 0 until n) { val a = poly[i]; val b = poly[(i + 1) % n]; area += a[0] * b[1] - b[0] * a[1] }
        val idx = if (area > 0) MutableList(n) { it } else MutableList(n) { n - 1 - it }
        val out = ArrayList<Int>()
        fun cross(a: DoubleArray, b: DoubleArray, c: DoubleArray) = (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0])
        fun inside(p: DoubleArray, a: DoubleArray, b: DoubleArray, c: DoubleArray) = cross(a, b, p) > 1e-12 && cross(b, c, p) > 1e-12 && cross(c, a, p) > 1e-12
        var guard = 0
        while (idx.size > 3 && guard++ < n * n) {
            var clipped = false
            for (i in idx.indices) {
                val i0 = idx[(i - 1 + idx.size) % idx.size]; val i1 = idx[i]; val i2 = idx[(i + 1) % idx.size]
                val a = poly[i0]; val b = poly[i1]; val c = poly[i2]
                if (cross(a, b, c) <= 1e-12) continue
                if (idx.any { it != i0 && it != i1 && it != i2 && inside(poly[it], a, b, c) }) continue
                out += i0; out += i1; out += i2; idx.removeAt(i); clipped = true; break
            }
            if (!clipped) break
        }
        if (idx.size == 3) { out += idx[0]; out += idx[1]; out += idx[2] }
        else if (idx.size > 3) for (k in 1 until idx.size - 1) { out += idx[0]; out += idx[k]; out += idx[k + 1] }
        return out.toIntArray()
    }

    private fun lathe(prof: List<DoubleArray>, seg: Int, angle: Double = TAU): DoubleArray {
        // prof: (radius, y) pairs, an open polyline; ends on the axis are capped by the revolution itself
        val full = angle >= TAU - 1e-6
        val m = if (full) seg else seg + 1
        val rings = List(m) { i -> val a = angle * i / seg; val c = cos(a); val s = sin(a); prof.map { v(c * max(0.0, it[0]), it[1], s * max(0.0, it[0])) } }
        val b = Buf()
        for (i in 0 until m - 1) b.band(rings[i], rings[i + 1], closed = false)
        if (full) b.band(rings[m - 1], rings[0], closed = false)
        // cap open ends of the profile with discs
        val first = prof.first(); val last = prof.last()
        if (first[0] > 1e-6) { val ring = rings.map { it.first() }; b.fan(ring, v(0.0, first[1], 0.0), true) }
        if (last[0] > 1e-6) { val ring = rings.map { it.last() }; b.fan(ring, v(0.0, last[1], 0.0)) }
        if (!full) {
            // close the wedge faces
            for (r in listOf(rings.first(), rings.last())) {
                val poly = r.map { doubleArrayOf(hypot(it[0], it[2]), it[1]) } + listOf(doubleArrayOf(0.0, last[1]), doubleArrayOf(0.0, first[1]))
                val pts = r + listOf(v(0.0, last[1], 0.0), v(0.0, first[1], 0.0))
                val tri = earcut(poly)
                for (k in tri.indices step 3) b.tri(pts[tri[k]], pts[tri[k + 1]], pts[tri[k + 2]])
            }
        }
        return b.done()
    }

    fun box(w: Double, h: Double, d: Double, bevel: Double): DoubleArray {
        if (bevel <= 0) {
            val x = w / 2; val z = d / 2; val b = Buf()
            val bot = listOf(v(-x, 0.0, -z), v(x, 0.0, -z), v(x, 0.0, z), v(-x, 0.0, z)); val top = bot.map { v(it[0], h, it[2]) }
            b.band(bot, top); b.quad(top[3], top[2], top[1], top[0]); b.quad(bot[0], bot[1], bot[2], bot[3])
            return b.done()
        }
        val bv = min(bevel, min(w, min(h, d)) * 0.45)
        val r = Geo3D.ccw(roundedRect(w, d, bv))
        val b = Buf()
        val levels = listOf(0.0 to -bv, bv * 0.3 to -bv * 0.29, bv to 0.0, h - bv to 0.0, h - bv * 0.3 to -bv * 0.29, h to -bv)
        val rings = levels.map { (y, off) -> (if (off == 0.0) r else Geo3D.offset(r, off)).map { v(it[0], y, it[1]) } }
        for (i in 0 until rings.size - 1) b.band(rings[i], rings[i + 1])
        b.fan(rings.last(), v(0.0, h, 0.0), true); b.fan(rings.first(), v(0.0, 0.0, 0.0))
        return b.done()
    }

    /** A box made of a fine grid on every face, so bends and textures have points to move. */
    fun gridBox(w: Double, h: Double, d: Double, res: Double): DoubleArray {
        val nx = ceil(w / res).toInt().coerceIn(1, 400); val ny = ceil(h / res).toInt().coerceIn(1, 100); val nz = ceil(d / res).toInt().coerceIn(1, 200)
        val b = Buf()
        fun X(i: Int) = -w / 2 + w * i / nx
        fun Y(j: Int) = h * j / ny
        fun Z(k: Int) = -d / 2 + d * k / nz
        for (i in 0 until nx) for (k in 0 until nz) {
            b.quad(v(X(i), h, Z(k)), v(X(i), h, Z(k + 1)), v(X(i + 1), h, Z(k + 1)), v(X(i + 1), h, Z(k)))
            b.quad(v(X(i), 0.0, Z(k)), v(X(i + 1), 0.0, Z(k)), v(X(i + 1), 0.0, Z(k + 1)), v(X(i), 0.0, Z(k + 1)))
        }
        for (i in 0 until nx) for (j in 0 until ny) {
            b.quad(v(X(i), Y(j), d / 2), v(X(i + 1), Y(j), d / 2), v(X(i + 1), Y(j + 1), d / 2), v(X(i), Y(j + 1), d / 2))
            b.quad(v(X(i), Y(j), -d / 2), v(X(i), Y(j + 1), -d / 2), v(X(i + 1), Y(j + 1), -d / 2), v(X(i + 1), Y(j), -d / 2))
        }
        for (k in 0 until nz) for (j in 0 until ny) {
            b.quad(v(w / 2, Y(j), Z(k)), v(w / 2, Y(j + 1), Z(k)), v(w / 2, Y(j + 1), Z(k + 1)), v(w / 2, Y(j), Z(k + 1)))
            b.quad(v(-w / 2, Y(j), Z(k)), v(-w / 2, Y(j), Z(k + 1)), v(-w / 2, Y(j + 1), Z(k + 1)), v(-w / 2, Y(j + 1), Z(k)))
        }
        return b.done()
    }

    private fun roundedRect(w: Double, d: Double, r: Double): List<DoubleArray> {
        val a = w / 2 - r; val c = d / 2 - r; val out = ArrayList<DoubleArray>()
        for ((k, cc) in listOf(doubleArrayOf(a, c), doubleArrayOf(-a, c), doubleArrayOf(-a, -c), doubleArrayOf(a, -c)).withIndex())
            for (i in 0..4) { val t = (k + i / 4.0) * PI / 2; out += doubleArrayOf(cc[0] + r * cos(t), cc[1] + r * sin(t)) }
        return out
    }

    private fun heartOutline(size: Double, n: Int = 72): List<DoubleArray> = List(n) { i ->
        val t = i.toDouble() / n * TAU
        val x = 16 * sin(t).let { it * it * it }; val y = 13 * cos(t) - 5 * cos(2 * t) - 2 * cos(3 * t) - cos(4 * t)
        doubleArrayOf(x / 34 * size, (y + 2) / 34 * size)
    }

    private fun starOutline(size: Double, points: Int, inner: Double) = List(points * 2) { i ->
        val r = if (i % 2 == 0) size / 2 else size / 2 * inner; val a = PI / 2 + i * PI / points
        doubleArrayOf(r * cos(a), r * sin(a))
    }

    private fun leafOutline(l: Double, w: Double, n: Int = 48): List<DoubleArray> = List(n) { i ->
        val t = i.toDouble() / n * TAU; val y = -cos(t) * l / 2; val k = (y / (l / 2) + 1) / 2
        doubleArrayOf(sin(t) * w / 2 * sin(PI * k).let { it.coerceAtLeast(0.0) } * (1.15 - 0.3 * k), y)
    }

    fun plateOutline(shape: String, l: Double, w: Double): List<DoubleArray> = when (shape) {
        "circle" -> Geo3D.outline("round", l, l, 72)
        "square" -> roundedRect(w, l, min(w, l) * 0.04)
        "hexagon" -> List(6) { i -> val a = i / 6.0 * TAU; doubleArrayOf(w / 2 * cos(a), l / 2 * sin(a)) }
        "octagon" -> List(8) { i -> val a = (i + 0.5) / 8 * TAU; doubleArrayOf(w / 2 * cos(a) / cos(PI / 8), l / 2 * sin(a) / cos(PI / 8)) }
        "heart" -> heartOutline(max(l, w)).map { doubleArrayOf(it[0] * w / max(l, w), it[1] * l / max(l, w)) }
        "shield" -> List(48) { i -> val t = i / 48.0 * TAU; val y = sin(t); val k = if (y < 0) 1 + y * 0.55 else 1.0; doubleArrayOf(cos(t) * w / 2 * k, y * l / 2) }
        else -> Geo3D.outline(shape, l, w, 72)
    }

    /** Helix strands twisted round the Z axis (centre line along Z from 0 to len). */
    private fun strands(path: (Double) -> DoubleArray, frame: (Double) -> Pair<DoubleArray, DoubleArray>, len: Double, k: Int, wire: Double, pitch: Double): DoubleArray {
        val steps = max(16, (len / pitch * 16).toInt().coerceAtMost(1600))
        val off = wire * 0.92
        return cat(List(k) { s ->
            val pts = List(steps + 1) { i ->
                val u = i.toDouble() / steps; val c = path(u); val (n1, n2) = frame(u)
                val a = TAU * (u * len / pitch) + s * TAU / k
                v(c[0] + (n1[0] * cos(a) + n2[0] * sin(a)) * off, c[1] + (n1[1] * cos(a) + n2[1] * sin(a)) * off, c[2] + (n1[2] * cos(a) + n2[2] * sin(a)) * off)
            }
            Geo3D.tube(pts, List(pts.size) { wire }, 8)
        })
    }

    private fun closedTube(pts: List<DoubleArray>, r: Double, n: Int = 10): DoubleArray {
        // a closed loop: Geo3D.tube caps the ends, so overlap the seam slightly; volume error is negligible
        val loop = pts + listOf(pts[0], pts[1])
        return Geo3D.tube(loop, List(loop.size) { r }, n)
    }

    /** Smooths a sketched polyline into a dense curve (Catmull–Rom). */
    fun spline(pts: List<DoubleArray>, closed: Boolean, per: Int = 8): List<DoubleArray> {
        if (pts.size < 3) return pts
        val n = pts.size; val out = ArrayList<DoubleArray>()
        val segs = if (closed) n else n - 1
        fun at(i: Int) = if (closed) pts[(i + n) % n] else pts[i.coerceIn(0, n - 1)]
        for (i in 0 until segs) {
            val p0 = at(i - 1); val p1 = at(i); val p2 = at(i + 1); val p3 = at(i + 2)
            for (k in 0 until per) {
                val t = k.toDouble() / per; val t2 = t * t; val t3 = t2 * t
                out += DoubleArray(p1.size) { d -> 0.5 * (2 * p1[d] + (-p0[d] + p2[d]) * t + (2 * p0[d] - 5 * p1[d] + 4 * p2[d] - p3[d]) * t2 + (-p0[d] + 3 * p1[d] - 3 * p2[d] + p3[d]) * t3) }
            }
        }
        if (!closed) out += pts.last()
        return out
    }

    /** The object's mesh in its own space, before modifiers. */
    fun base(o: SObj): DoubleArray {
        val k = o.kind
        fun n(key: String) = o.n(key)
        val sketch = o.pts.map { doubleArrayOf(it.first, it.second) }
        return when (k) {
            "mesh" -> o.baked?.t ?: DoubleArray(0)
            "box" -> box(n("w"), n("h"), n("d"), n("bevel"))
            "strip" -> gridBox(n("w"), n("h"), n("d"), max(0.1, n("res")))
            "sphere" -> { val seg = n("seg").toInt().coerceAtLeast(6); val prof = List(seg / 2 + 1) { i -> val a = PI * i / (seg / 2); doubleArrayOf(sin(a) * n("r"), n("r") - cos(a) * n("r")) }; lathe(prof, seg) }
            "cylinder" -> lathe(listOf(doubleArrayOf(0.0, 0.0), doubleArrayOf(n("r"), 0.0), doubleArrayOf(n("r"), n("h")), doubleArrayOf(0.0, n("h"))), n("seg").toInt().coerceAtLeast(3))
            "cone" -> lathe(listOf(doubleArrayOf(0.0, 0.0), doubleArrayOf(n("r"), 0.0), doubleArrayOf(n("r2"), n("h")), doubleArrayOf(0.0, n("h"))), n("seg").toInt().coerceAtLeast(3))
            "torus" -> Geo3D.torus(n("R"), n("r"), 0.0, n("arc") * PI / 180, n("seg").toInt().coerceAtLeast(8), 14)
            "tube" -> { val r = n("r"); tubeFix(r, max(0.05, r - n("wall")), n("h"), n("seg").toInt().coerceAtLeast(6)) }
            "capsule" -> { val r = n("r"); val l = n("len"); val prof = ArrayList<DoubleArray>()
                for (i in 0..8) { val a = PI / 2 * i / 8; prof += doubleArrayOf(sin(a) * r, r - cos(a) * r) }
                for (i in 0..8) { val a = PI / 2 * i / 8; prof += doubleArrayOf(cos(a) * r, r + l + sin(a) * r) }
                lathe(prof, 24) }
            "plate" -> prism(plateOutline(o.s.ifEmpty { "oval" }, n("l"), n("w")), n("t"), n("bevel"))
            "shank" -> {
                val us = n("us"); val rin = Geo3D.ringId(us) / 2
                val spec = RingSpec(us, o.s.ifEmpty { "D-shape" }, n("wTop"), n("wBot"), n("tTop"), n("tBot"), "none", 0.0, "none", 0.0, 0.0)
                Geo3D.shank(spec, 96, gapDeg = n("gap")).also { rin }
            }
            "gem" -> Geo3D.gem(o.s.ifEmpty { "round" }, n("size"))
            "prong" -> {
                val r = n("r"); val h = n("h"); val lean = n("lean") * PI / 180
                val tip = n("tip"); val foot = o.p["foot"] ?: 0.0
                if (foot > 0.01) {
                    // a claw that sweeps down and in to a foot on the metal below, the way a cast head meets its shank
                    val fx = o.p["fx"] ?: 0.0; val fz = o.p["fz"] ?: 0.0
                    val pts = ArrayList<DoubleArray>(); val rad = ArrayList<Double>()
                    for (i in 0 until 10) { val u = i / 10.0; val a = (1 - u) * (1 - u); val b = 2 * u * (1 - u)
                        pts += v(a * fx + b * fx * 0.1, a * -foot + b * -foot * 0.35, a * fz + b * fz * 0.1); rad += r * (1.15 - 0.15 * u) }
                    val m = 12; val rt = r * tip
                    for (i in 0..m) { val u = i.toDouble() / m; pts += v(-sin(lean) * h * u, cos(lean) * h * u, 0.0); rad += r * (1 + (tip - 1) * u) }
                    for (i in 1..4) { val a = PI / 2 * i / 4.5; pts += v(-sin(lean) * (h + rt * sin(a)), cos(lean) * (h + rt * sin(a)), 0.0); rad += rt * cos(a) }
                    Geo3D.tube(pts, rad, 10)
                }
                else if (abs(tip - 1.0) < 1e-3) Geo3D.rod(v(0.0, 0.0, 0.0), v(-sin(lean) * h, cos(lean) * h, 0.0), r, 10)
                else {
                    // tapered claw: radius runs from r at the base to r × tip, finished with a domed end
                    val m = 14; val pts = ArrayList<DoubleArray>(); val rad = ArrayList<Double>()
                    for (i in 0..m) { val u = i.toDouble() / m; pts += v(-sin(lean) * h * u, cos(lean) * h * u, 0.0); rad += r * (1 + (tip - 1) * u) }
                    val rt = r * tip
                    for (i in 1..4) { val a = PI / 2 * i / 4.5; pts += v(-sin(lean) * (h + rt * sin(a)), cos(lean) * (h + rt * sin(a)), 0.0); rad += rt * cos(a) }
                    Geo3D.tube(pts, rad, 10)
                }
            }
            "bezel" -> {
                val cut = o.s.ifEmpty { "round" }; val d = Geo3D.gemDims(cut, n("size"))
                val inner = Geo3D.ccw(Geo3D.outline(if (cut == "cabochon") "oval" else cut, d.l, d.w, 48).let { Geo3D.resample(it, 48) })
                val outer = Geo3D.offset(inner, n("wall"))
                moved(Geo3D.extrude(outer, 0.0, n("h"), inner), 0.0, 0.0, 0.0)
            }
            "gallery" -> {
                val cut = o.s.ifEmpty { "round" }; val d = Geo3D.gemDims(cut, n("size"))
                val ring = Geo3D.resample(Geo3D.ccw(Geo3D.outline(if (cut == "cabochon") "oval" else cut, d.l * 0.92, d.w * 0.92, 64)), 64)
                val top = ring.map { v(it[0], 0.0, it[1]) }
                val low = ring.map { v(it[0] * 0.7, -n("drop"), it[1] * 0.7) }
                cat(listOf(closedTube(top, n("wire")), if (n("drop") > 0.05) closedTube(low, n("wire")) else DoubleArray(0)))
            }
            "bead" -> { val r = n("r"); val prof = List(9) { i -> val a = PI * i / 8; doubleArrayOf(sin(a) * r, r - cos(a) * r) }; lathe(prof, 16) }
            "jumpring" -> { val w = n("wire") / 2; Geo3D.torus(n("id") / 2 + w, w, segs = 40, n = 10) }
            "bail" -> {
                // U-shaped wire loop in the YZ plane, open at the bottom where it is soldered on
                val w = n("w"); val l = n("l"); val r = n("wire") / 2; val pts = ArrayList<DoubleArray>()
                val legs = max(0.0, l - w / 2)
                for (i in 0..6) pts += v(0.0, legs * i / 6, -w / 2)
                for (i in 1 until 20) { val a = PI * i / 20; pts += v(0.0, legs + sin(a) * w / 2, -cos(a) * w / 2) }
                for (i in 6 downTo 0) pts += v(0.0, legs * i / 6, w / 2)
                Geo3D.tube(pts, List(pts.size) { r }, 10)
            }
            "twist" -> strands({ u -> v(0.0, n("wire") * 2, u * n("len") - n("len") / 2) }, { v(1.0, 0.0, 0.0) to v(0.0, 1.0, 0.0) }, n("len"), n("strands").toInt(), n("wire"), n("pitch"))
            "rope" -> { val R = n("R"); val len = TAU * R
                strands({ u -> v(cos(u * TAU) * R, sin(u * TAU) * R, 0.0) }, { u -> v(cos(u * TAU), sin(u * TAU), 0.0) to v(0.0, 0.0, 1.0) }, len, n("strands").toInt(), n("wire"), n("pitch")) }
            "beadwire" -> { val R = n("R"); val b = n("bead"); val count = max(6, floor(TAU * R / (b * 2.05)).toInt())
                cat(List(count) { i -> val a = TAU * i / count; moved(base(SObj(0, "", "bead", mapOf("r" to b))), cos(a) * R, sin(a) * R - b, 0.0) }) }
            "chain" -> {
                // cable chain: oval links alternating flat and upright, laid along X or draped round a circle
                val k = n("links").toInt().coerceIn(1, 120); val l = n("l"); val w = n("w"); val r = n("wire") / 2; val R = n("curve")
                val pitch = l - 2 * r * 1.6
                val link = run {
                    val a = max(0.0, (l - w) / 2); val rr = max(r * 1.2, w / 2 - r); val pts = ArrayList<DoubleArray>()
                    for (i in 0 until 16) { val t = -PI / 2 + PI * i / 16; pts += v(a + cos(t) * rr, 0.0, sin(t) * rr) }
                    for (i in 0 until 16) { val t = PI / 2 + PI * i / 16; pts += v(-a + cos(t) * rr, 0.0, sin(t) * rr) }
                    closedTube(pts, r, 8)
                }
                val upright = Geo3D.orient(mapPts(link) { x, y, z, q -> q[0] = x; q[1] = z; q[2] = y })
                cat(List(k) { i ->
                    val base0 = if (i % 2 == 0) link else upright
                    val xLin = (i - (k - 1) / 2.0) * pitch
                    Geo3D.orient(if (R <= 0.5) moved(base0, xLin, 0.0, 0.0)
                    else { val ang = xLin / R; mapPts(base0) { x, y, z, q -> val a = ang + x / R; q[0] = sin(a) * (R + y); q[1] = -cos(a) * (R + y) + R; q[2] = z } })
                })
            }
            "scroll" -> {
                val turns = n("turns"); val size = n("size"); val m = max(24, (turns * 48).toInt())
                val pts = List(m + 1) { i -> val u = i.toDouble() / m; val a = u * turns * TAU; val r = size / 2 * (0.12 + 0.88 * u); v(cos(a) * r, n("wire"), sin(a) * r) }
                Geo3D.tube(pts, List(pts.size) { n("wire") }, 8)
            }
            "heart" -> domed(heartOutline(n("size")), n("t"), n("dome"))
            "star" -> prism(starOutline(n("size"), n("points").toInt().coerceAtLeast(3), n("inner")), n("t"), min(0.3, n("t") * 0.3))
            "leaf" -> {
                val body = domed(leafOutline(n("l"), n("w")), n("t"), n("t") * 0.6)
                if (n("veins") < 0.5) body else {
                    val vr = n("t") * 0.18; val top = n("t") + n("t") * 0.6
                    val mid = Geo3D.tube(List(12) { i -> v(0.0, top * 0.95, -n("l") / 2 * 0.85 + n("l") * 0.85 * i / 11) }, List(12) { vr }, 6)
                    val sides = (1..3).flatMap { j -> listOf(-1.0, 1.0).map { sgn -> val z0 = -n("l") / 2 + n("l") * j / 4.5
                        Geo3D.tube(List(6) { i -> v(sgn * n("w") * 0.32 * i / 5, top * (0.95 - 0.25 * i / 5), z0 + n("l") * 0.12 * i / 5) }, List(6) { vr * (1 - 0.5 * it / 5) }, 6) } }
                    cat(listOf(body, mid) + sides)
                }
            }
            "text" -> {
                val (strokes, width) = Geo3D.strokeText(o.s.ifEmpty { "TELCHAR" }); val kk = n("h") / 6; val r = n("wire")
                // a stroke that turns sharply (E, M, W…) is split at the corner, with a ball in the joint: one tube
                // folding back over itself is not a valid solid and spoils booleans on lettering
                val runs = ArrayList<List<DoubleArray>>(); val joints = ArrayList<DoubleArray>()
                for (st in strokes) {
                    var cur = arrayListOf(st[0])
                    for (i in 1 until st.size) {
                        cur += st[i]
                        if (i < st.size - 1) {
                            val ax = st[i][0] - st[i - 1][0]; val ay = st[i][1] - st[i - 1][1]; val bx = st[i + 1][0] - st[i][0]; val by = st[i + 1][1] - st[i][1]
                            val cosT = (ax * bx + ay * by) / max(1e-9, hypot(ax, ay) * hypot(bx, by))
                            if (cosT < 0.6) { runs += cur; joints += st[i]; cur = arrayListOf(st[i]) }
                        }
                    }
                    runs += cur
                }
                val ball = run { val prof = List(7) { i -> val a = PI * i / 6; doubleArrayOf(sin(a) * r, -cos(a) * r) }; lathe(prof, 8) }
                cat(joints.map { j -> val x = (j[0] - width / 2) * kk; val y = j[1] * kk + r; mapPts(ball) { px, py, pz, o -> o[0] = px + x; o[1] = py + y; o[2] = pz } } + runs.map { st ->
                    val dense = ArrayList<DoubleArray>()
                    for (i in 0 until st.size - 1) { val a = st[i]; val b = st[i + 1]; val c = max(1, ceil(hypot(b[0] - a[0], b[1] - a[1]) * kk / 0.2).toInt()); for (j in 0 until c) dense += doubleArrayOf(a[0] + (b[0] - a[0]) * j / c, a[1] + (b[1] - a[1]) * j / c) }
                    dense += st.last()
                    val P = dense.map { v((it[0] - width / 2) * kk, it[1] * kk + r, 0.0) }.toMutableList()
                    if (P.size == 1) P += v(P[0][0] + r, P[0][1], 0.0)
                    Geo3D.tube(P, List(P.size) { r }, 6)
                })
            }
            "sprue" -> {
                // a feed sprue: plain rod from the tree (y = 0) flaring where it meets the piece (y = h)
                val r = n("d") / 2; val h = n("h"); val fl = n("flare")
                lathe(listOf(doubleArrayOf(0.0, 0.0), doubleArrayOf(r, 0.0), doubleArrayOf(r, h * 0.7), doubleArrayOf(r * (1 + (fl - 1) * 0.4), h * 0.88), doubleArrayOf(r * fl, h), doubleArrayOf(0.0, h)), 24)
            }
            "cutter" -> {
                // gem-shaped seat cutter: girdle cylinder, crown clearance, pavilion cone and a through-hole
                val cut = o.s.ifEmpty { "round" }; val d = Geo3D.gemDims(cut, n("size"))
                val ring = Geo3D.resample(Geo3D.ccw(Geo3D.outline(if (cut == "cabochon") "oval" else cut, d.l * 1.02, d.w * 1.02, 48)), 48)
                fun lv(s: Double, y: Double) = ring.map { v(it[0] * s, y, it[1] * s) }
                val b = Buf(); val hole = n("hole"); val depth = n("depth")
                val levels = listOf(lv(1.0, d.crown + d.girdle + 3.0), lv(1.0, -d.girdle), lv(max(hole, 0.12), -d.girdle - d.pav * (1 - max(hole, 0.12))), lv(max(hole, 0.12), -depth))
                for (i in 0 until levels.size - 1) b.band(levels[i + 1], levels[i])
                b.fan(levels.first(), v(0.0, d.crown + d.girdle + 3.0, 0.0), true); b.fan(levels.last(), v(0.0, -depth, 0.0))
                b.done()
            }
            "revolve" -> {
                if (sketch.size < 2) DoubleArray(0) else {
                    val prof = spline(sketch, false).map { doubleArrayOf(abs(it[0]), it[1]) }
                    lathe(prof, n("seg").toInt().coerceAtLeast(6), n("angle") * PI / 180)
                }
            }
            "extrude" -> if (sketch.size < 3) DoubleArray(0) else prism(spline(sketch, true, 4), n("depth"), n("bevel"))
            "wire" -> if (sketch.size < 2) DoubleArray(0) else {
                val closed = n("closed") > 0.5; val c = spline(sketch, closed, 10).map { v(it[0], n("wire"), it[1]) }
                if (closed) closedTube(c, n("wire")) else Geo3D.tube(c, List(c.size) { n("wire") }, 10)
            }
            "sweepring" -> if (sketch.size < 3) DoubleArray(0) else {
                // closed profile (x across the finger, y outward from the finger) swept round the ring size
                val prof = Geo3D.ccw(spline(sketch, true, 4)); val rin = Geo3D.ringId(n("us")) / 2; val seg = n("seg").toInt()
                val minY = prof.minOf { it[1] }
                val rings = List(seg) { i -> val a = TAU * i / seg; prof.map { q -> val r = rin + (q[1] - minY); v(cos(a) * r, sin(a) * r, q[0]) } }
                val b = Buf(); for (i in 0 until seg) b.band(rings[i], rings[(i + 1) % seg])
                b.done()
            }
            "loft" -> if (sketch.size < 3 || o.rail.size < 3) DoubleArray(0) else {
                // blends closed profile A (floor) into profile B (top), with optional twist and a belly
                val m = 64; val steps = 16
                val A = Geo3D.resample(Geo3D.ccw(spline(sketch, true, 6)), m); val B0 = Geo3D.resample(Geo3D.ccw(spline(o.rail.map { doubleArrayOf(it.first, it.second) }, true, 6)), m)
                // start B at the point nearest A's start so the blend doesn't corkscrew
                val sh = (0 until m).minByOrNull { k -> val q = B0[k]; (q[0] - A[0][0]) * (q[0] - A[0][0]) + (q[1] - A[0][1]) * (q[1] - A[0][1]) } ?: 0
                val B = List(m) { B0[(it + sh) % m] }
                val h = n("h"); val tw = n("twist") * PI / 180; val bel = n("bulge")
                val rings = List(steps + 1) { i -> val u = i.toDouble() / steps; val a = tw * u; val c = cos(a); val sn = sin(a); val k = 1 + bel * sin(PI * u)
                    List(m) { j -> val x = (A[j][0] * (1 - u) + B[j][0] * u) * k; val z = (A[j][1] * (1 - u) + B[j][1] * u) * k; v(x * c - z * sn, h * u, x * sn + z * c) } }
                val b = Buf(); for (i in 0 until steps) b.band(rings[i], rings[i + 1])
                val ta = earcut(A); for (q in ta.indices step 3) b.tri(rings[0][ta[q]], rings[0][ta[q + 2]], rings[0][ta[q + 1]])
                val top = rings[steps]; val tb = earcut(List(m) { doubleArrayOf(top[it][0], top[it][2]) }); for (q in tb.indices step 3) b.tri(top[tb[q]], top[tb[q + 1]], top[tb[q + 2]])
                b.done()
            }
            "railsweep" -> if (sketch.size < 2) DoubleArray(0) else {
                // an elliptical section swept along the drawn rail (in XZ), tapering to the ends
                val rail = spline(sketch, false, 10); val m = rail.size; val r = n("r"); val fl = n("flat"); val endK = n("end")
                val b = Buf(); val sec = 12
                val rings = List(m) { i ->
                    val a = rail[min(m - 1, i + 1)]; val c = rail[max(0, i - 1)]; var tx = a[0] - c[0]; var tz = a[1] - c[1]; val l = hypot(tx, tz).takeIf { it > 0 } ?: 1.0; tx /= l; tz /= l
                    val u = i.toDouble() / (m - 1); val k = endK + (1 - endK) * sin(PI * u)
                    List(sec) { j -> val th = TAU * j / sec; val px = -tz * cos(th) * r * k; val pz = tx * cos(th) * r * k; v(rail[i][0] + px, r * fl + sin(th) * r * fl * k, rail[i][1] + pz) }
                }
                for (i in 0 until m - 1) b.band(rings[i], rings[i + 1])
                b.fan(rings[0], v(rail[0][0], r * fl, rail[0][1]), true); b.fan(rings[m - 1], v(rail[m - 1][0], r * fl, rail[m - 1][1]))
                b.done()
            }
            else -> DoubleArray(0)
        }
    }

    private fun tubeFix(r: Double, ri: Double, h: Double, seg: Int): DoubleArray {
        val outer = List(seg) { i -> val a = TAU * i / seg; doubleArrayOf(cos(a) * r, sin(a) * r) }
        val inner = List(seg) { i -> val a = TAU * i / seg; doubleArrayOf(cos(a) * ri, sin(a) * ri) }
        return Geo3D.extrude(outer, 0.0, h, inner)
    }

    /** A flat outline with a domed top (pillow), like a die-struck charm. */
    private fun domed(outline: List<DoubleArray>, t: Double, dome: Double): DoubleArray {
        if (dome <= 0.01) return prism(outline, t, min(0.3, t * 0.3))
        val o = Geo3D.ccw(Geo3D.resample(outline, 72)); val b = Buf()
        val cx = o.sumOf { it[0] } / o.size; val cz = o.sumOf { it[1] } / o.size
        val steps = 6
        val rings = (0..steps).map { i -> val f = 1 - i.toDouble() / steps * 0.94; val y = t + dome * sin(acos(f.coerceIn(-1.0, 1.0)))
            o.map { v(cx + (it[0] - cx) * f, y, cz + (it[1] - cz) * f) } }
        val bot = o.map { v(it[0], 0.0, it[1]) }; val rim = o.map { v(it[0], t, it[1]) }
        b.band(bot, rim); b.band(rim, rings[0])
        for (i in 0 until steps) b.band(rings[i], rings[i + 1])
        b.fan(rings.last(), v(cx, t + dome, cz), true)
        val tri = earcut(o); for (kk in tri.indices step 3) b.tri(bot[tri[kk]], bot[tri[kk + 2]], bot[tri[kk + 1]])
        return b.done()
    }

    // ---------------- modifiers ----------------
    private fun bounds(t: DoubleArray): DoubleArray {
        val r = doubleArrayOf(Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE)
        var i = 0; while (i < t.size) { for (k in 0 until 3) { val x = t[i + k]; if (x < r[k]) r[k] = x; if (x > r[k + 3]) r[k + 3] = x }; i += 3 }
        if (t.isEmpty()) for (k in 0 until 6) r[k] = 0.0
        return r
    }
    fun boundsOf(t: DoubleArray) = bounds(t)

    /** Arc-length table for a path: dense points and cumulative lengths. */
    private class PathTable(raw: List<Pair<Double, Double>>) {
        val p: List<DoubleArray> = spline(raw.map { doubleArrayOf(it.first, it.second) }, false, 12)
        val len = DoubleArray(p.size).also { for (i in 1 until p.size) it[i] = it[i - 1] + hypot(p[i][0] - p[i - 1][0], p[i][1] - p[i - 1][1]) }
        val total get() = len.last()
        /** Point (x, z) and unit tangent (tx, tz) at arc length s, clamped to the ends. */
        fun at(s0: Double): DoubleArray {
            val s = s0.coerceIn(0.0, total); var i = 1; while (i < p.size - 1 && len[i] < s) i++
            val a = p[i - 1]; val b = p[i]; val seg = max(1e-9, len[i] - len[i - 1]); val f = ((s - len[i - 1]) / seg).coerceIn(0.0, 1.0)
            val tx = (b[0] - a[0]) / seg; val tz = (b[1] - a[1]) / seg
            return doubleArrayOf(a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f, tx, tz)
        }
    }

    fun applyMod(t0: DoubleArray, m: Mod, path: List<Pair<Double, Double>> = emptyList()): DoubleArray {
        if (!m.on || t0.isEmpty()) return t0
        val ax = m.axis.coerceIn(0, 2)
        return when (m.type) {
            "array" -> { val c = m.a.toInt().coerceIn(1, 60)
                cat(List(c) { i -> val d = DoubleArray(3); d[ax] = m.b * i; d[(ax + 1) % 3] += m.c * i; moved(t0, d[0], d[1], d[2]) }) }
            "polar" -> { val c = m.a.toInt().coerceIn(1, 120); val spread = m.c.coerceIn(1.0, 360.0) * PI / 180
                val step = if (spread >= TAU - 1e-6) spread / c else spread / max(1, c - 1)
                cat(List(c) { i -> val a = i * step - (if (spread >= TAU - 1e-6) 0.0 else spread / 2); rotAxis(moved(t0, if (ax == 1) m.b else 0.0, if (ax == 1) 0.0 else m.b, 0.0), ax, a) }) }
            "mirror" -> { val off = m.a
                val mir = flipWinding(mapPts(t0) { x, y, z, q -> q[0] = x; q[1] = y; q[2] = z; q[ax] = 2 * off - q[ax] }); cat(listOf(t0, mir)) }
            "twist" -> { val bb = bounds(t0); val lo = bb[ax]; val span = max(1e-6, bb[ax + 3] - lo); val deg = m.a * PI / 180
                val a1 = (ax + 1) % 3; val a2 = (ax + 2) % 3
                mapPts(t0) { x, y, z, q -> val p = doubleArrayOf(x, y, z); val ang = (p[ax] - lo) / span * deg; val c = cos(ang); val s = sin(ang)
                    q[ax] = p[ax]; q[a1] = p[a1] * c - p[a2] * s; q[a2] = p[a1] * s + p[a2] * c } }
            "taper" -> { val bb = bounds(t0); val lo = bb[ax]; val span = max(1e-6, bb[ax + 3] - lo)
                val ctr = doubleArrayOf((bb[0] + bb[3]) / 2, (bb[1] + bb[4]) / 2, (bb[2] + bb[5]) / 2)
                val out = mapPts(t0) { x, y, z, q -> val p = doubleArrayOf(x, y, z); val k = 1 + (m.a - 1) * (p[ax] - lo) / span
                    for (d in 0 until 3) q[d] = if (d == ax) p[d] else ctr[d] + (p[d] - ctr[d]) * k }
                Geo3D.orient(out) }
            "bend" -> {
                // wraps the X axis round a ring of radius a in the XY plane (finger along Z): flat strips become bands
                val R = max(0.5, m.a); val lift = m.b
                Geo3D.orient(mapPts(t0) { x, y, z, q -> val ang = x / R; val rr = R + y + lift; q[0] = sin(ang) * rr; q[1] = cos(ang) * rr; q[2] = z })
            }
            "subdiv" -> { var t = t0; repeat(m.a.toInt().coerceIn(1, 3)) { if (t.size / 9 < 40000) t = Indexed.of(t).loop() }; t }
            "smooth" -> Indexed.of(t0).smooth(m.a.toInt().coerceIn(1, 30), m.b.coerceIn(0.0, 1.0))
            "hammer" -> Indexed.of(t0).hammer(m.a, max(0.2, m.b))
            "texture" -> Indexed.of(t0).pattern(m.a, max(0.1, m.b), m.c.toInt())
            "inflate" -> Indexed.of(t0).inflate(m.a)
            "solidify" -> Indexed.of(t0).shell(m.a)
            "alongpath" -> if (path.size < 2) t0 else {
                // copies spaced evenly along the path, each turned to follow it (local X runs along the curve)
                val pt = PathTable(path); val c = m.a.toInt().coerceIn(1, 200)
                cat(List(c) { i -> val q = pt.at(if (c == 1) pt.total / 2 else pt.total * i / (c - 1)); val tx = q[2]; val tz = q[3]
                    mapPts(t0) { x, y, z, o -> o[0] = q[0] + x * tx - z * tz; o[1] = y + m.b; o[2] = q[1] + x * tz + z * tx } })
            }
            "flow" -> if (path.size < 2) t0 else {
                // bends the object along the path: local X becomes distance along the curve, Z the sideways offset
                val pt = PathTable(path); val bb = bounds(t0); val x0 = bb[0]
                Geo3D.orient(mapPts(t0) { x, y, z, o -> val q = pt.at((x - x0) * m.a); val tx = q[2]; val tz = q[3]
                    o[0] = q[0] - z * tz; o[1] = y + m.b; o[2] = q[1] + z * tx })
            }
            else -> t0
        }
    }

    private fun rotAxis(t: DoubleArray, ax: Int, a: Double): DoubleArray {
        val c = cos(a); val s = sin(a)
        return mapPts(t) { x, y, z, q ->
            when (ax) {
                0 -> { q[0] = x; q[1] = y * c - z * s; q[2] = y * s + z * c }
                1 -> { q[0] = x * c + z * s; q[1] = y; q[2] = -x * s + z * c }
                else -> { q[0] = x * c - y * s; q[1] = x * s + y * c; q[2] = z }
            }
        }
    }

    // ---------------- transforms ----------------
    /** 3x4 matrix: rotate X, then Y, then Z (degrees), scale first, then translate. */
    fun matrix(o: SObj): DoubleArray {
        val ax = o.rx * PI / 180; val ay = o.ry * PI / 180; val az = o.rz * PI / 180
        val cx = cos(ax); val sx = sin(ax); val cy = cos(ay); val sy = sin(ay); val cz = cos(az); val sz = sin(az)
        // R = Rz * Ry * Rx, columns are images of the unit axes
        val r00 = cz * cy; val r01 = cz * sy * sx - sz * cx; val r02 = cz * sy * cx + sz * sx
        val r10 = sz * cy; val r11 = sz * sy * sx + cz * cx; val r12 = sz * sy * cx - cz * sx
        val r20 = -sy; val r21 = cy * sx; val r22 = cy * cx
        return doubleArrayOf(r00 * o.sx, r10 * o.sx, r20 * o.sx, r01 * o.sy, r11 * o.sy, r21 * o.sy, r02 * o.sz, r12 * o.sz, r22 * o.sz, o.x, o.y, o.z)
    }

    fun apply(m: DoubleArray, p: DoubleArray) = v(m[9] + p[0] * m[0] + p[1] * m[3] + p[2] * m[6], m[10] + p[0] * m[1] + p[1] * m[4] + p[2] * m[7], m[11] + p[0] * m[2] + p[1] * m[5] + p[2] * m[8])

    /** Euler angles (degrees, X then Y then Z) that turn local +Y onto direction n. */
    fun alignY(n: DoubleArray): Triple<Double, Double, Double> {
        val l = sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2]).takeIf { it > 0 } ?: 1.0
        val nx = n[0] / l; val ny = n[1] / l; val nz = n[2] / l
        val a = acos(ny.coerceIn(-1.0, 1.0)); val b = if (abs(sin(a)) < 1e-9) 0.0 else atan2(nx, nz)
        return Triple(a * 180 / PI, b * 180 / PI, 0.0)
    }

    /** Local mesh with modifiers applied. */
    fun local(o: SObj): DoubleArray = o.mods.fold(base(o)) { t, m -> applyMod(t, m, o.path) }

    /** World-space mesh. Mirroring scales flip the winding back so the mesh stays outward-facing. */
    fun world(o: SObj, localMesh: DoubleArray = local(o)): DoubleArray {
        val t = Geo3D.transform(localMesh, matrix(o))
        return if (o.sx * o.sy * o.sz < 0) flipWinding(t) else t
    }

    // ---------------- analysis ----------------
    class Stats(val metalMm3: Double, val gemCt: Double, val gemCount: Int, val bounds: DoubleArray, val tris: Int, val byMetal: Map<Int, Double> = emptyMap()) {
        val grams: Double get() = byMetal.entries.sumOf { (k, v) -> v / 1000 * METALS[k].density }
    }

    /**
     * A cutter that engraves [text] round the inside of a ring, centred at the bottom of the band and reading
     * from inside the ring. Letters are sized to the band's width and cut [depth] mm into the metal.
     */
    fun inscription(band: SObj, text: String, depth: Double = 0.3): SObj? {
        val us = ringUs(band) ?: return null
        val tag = ringTag(band); val cx = tag["ringCx"] ?: 0.0; val cy = tag["ringCy"] ?: 0.0
        val width = if (band.kind == "shank") band.n("wBot") else if (band.kind == "strip") band.n("d") else 2.0
        val h = (width - 0.6).coerceIn(0.8, 2.4); val stroke = (h * 0.09).coerceIn(0.1, 0.25)
        val raw = local(SObj(0, "t", "text", mapOf("h" to h, "wire" to stroke), s = text.uppercase()))
        if (raw.isEmpty()) return null
        val bb = bounds(raw); val mx = (bb[0] + bb[3]) / 2; val my = (bb[1] + bb[4]) / 2
        // lay the letters on the inside surface: up becomes the ring axis, the face turns toward the centre
        val laid = mapPts(raw) { x, y, z, o -> o[0] = x - mx; o[1] = -z; o[2] = y - my }
        val rIn = Geo3D.ringId(us) / 2
        // a comfort-fit band domes inward across its width, so the letters need extra reach at their edges
        val reach = depth + if (band.kind == "shank" && band.s == "comfort") 0.25 else 0.0
        val bent = applyMod(laid, Mod("bend", rIn, reach - stroke))
        // turn it to the bottom of the band, where it sits against the palm side and is easiest to read
        val turned = mapPts(bent) { x, y, z, o -> o[0] = -x + cx; o[1] = -y + cy; o[2] = z }
        return SObj(0, "Inscription", "mesh", baked = Baked(turned), mat = "cutter", layer = 1)
    }

    /** A plain-text spec sheet: what a supplier needs to quote stones and casting, and a client needs to approve. */
    fun specSheet(s: Scene, title: String = "Telchar design"): String {
        val sb = StringBuilder()
        fun f2(x: Double) = "%.2f".format(java.util.Locale.ROOT, x)
        sb.append(title).append('\n').append("=".repeat(title.length)).append("\n\n")
        val metal = s.objs.filter { !it.hidden && it.mat == "metal" }
        if (metal.isNotEmpty()) {
            sb.append("METAL\n")
            metal.groupBy { if (it.metal in METALS.indices) it.metal else s.metal }.forEach { (k, list) ->
                val mm3 = list.sumOf { abs(Geo3D.volume(world(it))) }
                sb.append("  ${METALS[k].name}: ${f2(mm3 / 1000 * METALS[k].density)} g (${f2(mm3)} mm³)\n")
            }
            val all = metal.map { world(it) }; val bb = boundsOf(DoubleArray(all.sumOf { it.size }).also { o -> var p = 0; all.forEach { m -> System.arraycopy(m, 0, o, p, m.size); p += m.size } })
            sb.append("  Size: ${f2(bb[3] - bb[0])} × ${f2(bb[4] - bb[1])} × ${f2(bb[5] - bb[2])} mm\n")
            metal.firstNotNullOfOrNull { ringUs(it) }?.let { us -> sb.append("  Ring size: US ${f2(us)} (inside Ø ${f2(Geo3D.ringId(us))} mm)\n") }
            sb.append('\n')
        }
        val sched = schedule(s)
        if (sched.isNotEmpty()) {
            sb.append("STONES\n")
            sched.forEach { l -> sb.append("  ${l.count} × ${GEMS[l.gem].name} ${l.cut} ${f2(l.size)} mm, ${f2(l.ct)} ct each, ${f2(l.ct * l.count)} ct total\n") }
            sb.append("  Total: ${sched.sumOf { it.count }} stones, ${f2(sched.sumOf { it.ct * it.count })} ct\n\n")
        }
        val cuts = cutList(s)
        if (cuts.isNotEmpty()) {
            sb.append("BENCH CUT LIST\n")
            cuts.forEach { c -> sb.append("  ${if (c.qty > 1) "${c.qty} × " else ""}${"%.1f".format(java.util.Locale.ROOT, c.length)} mm ${c.stock} (${c.part})\n") }
            sb.append('\n')
        }
        val warn = stoneClashes(s).size; val tight = fingerClearance(s).count { it.second < 0.5 }
        if (warn + tight > 0) sb.append("CHECKS\n").append(if (warn > 0) "  $warn stone pairs closer than 0.1 mm\n" else "").append(if (tight > 0) "  $tight stones under 0.5 mm from the finger\n" else "").append('\n')
        sb.append("Made in Telchar Forge Studio.\n")
        return sb.toString()
    }

    /** Grams of metal in the scene, each object in its own alloy. */
    fun metalGrams(scene: Scene, override: SObj? = null): Double = scene.objs.filter { !it.hidden && it.mat == "metal" }.sumOf { o0 ->
        val o = if (override != null && o0.id == override.id) override else o0
        abs(Geo3D.volume(world(o))) / 1000 * METALS[if (o.metal in METALS.indices) o.metal else scene.metal].density
    }

    /**
     * Scales a shank's thickness (top and bottom together) so the whole piece weighs [grams], the way a maker
     * thins a band to meet a price. Width is kept so stones still fit. Returns null when it can't be reached
     * without going under 1.0 mm or over 4 mm.
     */
    fun fitShankToWeight(scene: Scene, shank: SObj, grams: Double): SObj? {
        fun at(k: Double) = shank.with("tTop", shank.n("tTop") * k).with("tBot", shank.n("tBot") * k)
        val rest = metalGrams(scene.copy(objs = scene.objs.filter { it.id != shank.id }))
        val dens = METALS[if (shank.metal in METALS.indices) shank.metal else scene.metal].density
        fun total(k: Double) = rest + abs(Geo3D.volume(world(at(k)))) / 1000 * dens
        val minK = 1.0 / min(shank.n("tTop"), shank.n("tBot")); val maxK = 4.0 / max(shank.n("tTop"), shank.n("tBot"))
        var lo = minK; var hi = maxK
        if (total(lo) > grams || total(hi) < grams) return null
        repeat(24) { val mid = (lo + hi) / 2; if (total(mid) < grams) lo = mid else hi = mid }
        val k = (lo + hi) / 2
        return at(k).let { it.with("tTop", (it.n("tTop") * 100).roundToInt() / 100.0).with("tBot", (it.n("tBot") * 100).roundToInt() / 100.0) }
    }

    fun stats(scene: Scene, worlds: Map<Long, DoubleArray>): Stats {
        var vol = 0.0; var ct = 0.0; var count = 0; var tris = 0; val by = HashMap<Int, Double>()
        val all = ArrayList<DoubleArray>()
        for (o in scene.objs) {
            if (o.hidden) continue
            val w = worlds[o.id] ?: continue
            tris += w.size / 9; all += w
            when (o.mat) {
                "metal" -> { val vv = abs(Geo3D.volume(w)); vol += vv; val k = if (o.metal in METALS.indices) o.metal else scene.metal; by[k] = (by[k] ?: 0.0) + vv }
                "gem" -> { val g = GEMS[o.gem.coerceIn(0, GEMS.lastIndex)]; val pieces = gemPieces(o)
                    ct += if (o.kind == "gem" && o.mods.none { it.on && it.type !in setOf("array", "polar", "mirror") } && abs(o.sx - o.sy) + abs(o.sy - o.sz) < 1e-6)
                        carats(o.s.ifEmpty { "round" }, o.n("size") * abs(o.sx), o.gem) * pieces else abs(Geo3D.volume(w)) / 1000 * g.sg / 0.2
                    count += pieces }
            }
        }
        return Stats(vol, ct, count, bounds(cat(all)), tris, by)
    }

    fun gemPieces(o: SObj): Int = o.mods.filter { it.on }.fold(1) { n, m -> when (m.type) { "array", "polar" -> n * m.a.toInt().coerceAtLeast(1); "mirror" -> n * 2; else -> n } }

    class CutItem(val part: String, val stock: String, val length: Double, val qty: Int)

    /**
     * What to cut from stock to make the piece by hand: wire lengths and sheet blanks, with a little spare
     * where the bench needs it (vise grip for twists, solder overlap for bezels). Lengths are along the midline.
     */
    fun cutList(s: Scene): List<CutItem> = s.objs.filter { !it.hidden && it.mat == "metal" }.mapNotNull { o ->
        val q = (o.mods.filter { it.on }.fold(1) { n, m -> when (m.type) { "array", "polar", "alongpath" -> n * m.a.toInt().coerceAtLeast(1); "mirror" -> n * 2; else -> n } })
        fun f(x: Double) = "%.1f".format(java.util.Locale.ROOT, x)
        fun helix(len: Double, r: Double, pitch: Double) = len * sqrt(1 + (2 * PI * r / max(0.1, pitch)).let { it * it })
        when (o.kind) {
            "strip" -> CutItem(o.name, "sheet ${f(o.n("h"))} mm thick, ${f(o.n("d"))} mm wide", o.n("w"), q)
            "plate" -> CutItem(o.name, "sheet ${f(o.n("t"))} mm, blank ${f(o.n("l"))} × ${f(o.n("w"))} mm", o.n("l"), q)
            "shank" -> { val t = (o.n("tTop") + o.n("tBot")) / 2
                CutItem(o.name, "bar ${f(max(o.n("wTop"), o.n("wBot")))} × ${f(max(o.n("tTop"), o.n("tBot")))} mm, forge the taper", (Geo3D.ringId(o.n("us")) + t) * PI, q) }
            "bezel" -> { val bb = boundsOf(base(o)); val a = (bb[3] - bb[0] - o.n("wall")) / 2; val b = (bb[5] - bb[2] - o.n("wall")) / 2
                // midline perimeter of the cup (Ramanujan, exact for circles), plus a hair for the solder seam
                CutItem(o.name, "bezel strip ${f(o.n("h"))} mm high, ${f(o.n("wall"))} mm thick", PI * (3 * (a + b) - sqrt((3 * a + b) * (a + 3 * b))) + 0.3, q) }
            "gallery" -> CutItem(o.name, "round wire Ø${f(o.n("wire"))}", (o.n("size") + o.n("wire")) * PI, q)
            "jumpring" -> CutItem(o.name, "round wire Ø${f(o.n("wire"))}, coil on a ${f(o.n("id"))} mm mandrel", (o.n("id") + o.n("wire")) * PI, q)
            "prong" -> CutItem(o.name, "round wire Ø${f(o.n("r") * 2)}", o.n("h") + 2.0, q)
            "bead" -> { val r = o.n("r"); val wire = max(0.3, min(1.0, r)) // melt a short length of wire into a ball
                CutItem(o.name, "round wire Ø${f(wire)}, melt into a ${f(r * 2)} mm granule", 4.0 / 3 * r * r * r / ((wire / 2) * (wire / 2)), q) }
            "twist" -> { val n = o.n("strands").toInt().coerceAtLeast(1)
                CutItem(o.name, "$n × round wire Ø${f(o.n("wire"))}, twisted (+15 mm for the vise)", helix(o.n("len"), o.n("wire") / 2, o.n("pitch")) + 15, q * n) }
            "rope" -> { val n = o.n("strands").toInt().coerceAtLeast(1)
                CutItem(o.name, "$n × round wire Ø${f(o.n("wire"))}, twisted (+15 mm for the vise)", helix(2 * PI * o.n("R"), o.n("wire") / 2, o.n("pitch")) + 15, q * n) }
            "beadwire" -> CutItem(o.name, "beaded wire Ø${f(o.n("bead"))}", 2 * PI * o.n("R"), q)
            "scroll" -> CutItem(o.name, "round wire Ø${f(o.n("wire"))}, flattened for filigree", PI * o.n("size") / 2 * o.n("turns"), q)
            "chain" -> { val a = (o.n("l") - o.n("wire")) / 2; val b = (o.n("w") - o.n("wire")) / 2
                val per = PI * (3 * (a + b) - sqrt((3 * a + b) * (a + 3 * b))) // Ramanujan's ellipse perimeter
                CutItem(o.name, "round wire Ø${f(o.n("wire"))}, ${o.n("links").toInt()} links", per, q * o.n("links").toInt()) }
            "bail" -> CutItem(o.name, "round wire Ø${f(o.n("wire"))}", 2 * o.n("l") + o.n("w") * PI / 2, q)
            "tube" -> CutItem(o.name, "tube Ø${f(o.n("r") * 2)} × ${f(o.n("wall"))} wall", o.n("h"), q)
            else -> null
        }
    }.groupBy { Triple(it.part.replace(Regex("\\s*\\d+$"), ""), it.stock, (it.length * 10).roundToInt()) } // Prong 1…6 become 6 × Prong
        .map { (k, l) -> CutItem(if (l.size > 1) k.first + "s" else l[0].part, k.second, l[0].length, l.sumOf { it.qty }) }

    /** Wall thickness per triangle: ray from the centroid straight in, distance to the far side. NaN where no hit. */
    fun thickness(t: DoubleArray, limit: Int = 3500): DoubleArray {
        val n = t.size / 9; val out = DoubleArray(n) { Double.NaN }
        val stride = max(1, n / limit)
        // triangle bounding boxes for quick rejects
        val bb = DoubleArray(n * 6)
        for (i in 0 until n) { val o = i * 9; for (k in 0 until 3) { bb[i * 6 + k] = min(t[o + k], min(t[o + 3 + k], t[o + 6 + k])); bb[i * 6 + 3 + k] = max(t[o + k], max(t[o + 3 + k], t[o + 6 + k])) } }
        var i = 0
        while (i < n) {
            val o = i * 9
            val ux = t[o + 3] - t[o]; val uy = t[o + 4] - t[o + 1]; val uz = t[o + 5] - t[o + 2]
            val wx = t[o + 6] - t[o]; val wy = t[o + 7] - t[o + 1]; val wz = t[o + 8] - t[o + 2]
            var nx = uy * wz - uz * wy; var ny = uz * wx - ux * wz; var nz = ux * wy - uy * wx
            val l = sqrt(nx * nx + ny * ny + nz * nz)
            if (l > 0) {
                nx = -nx / l; ny = -ny / l; nz = -nz / l
                val cx = (t[o] + t[o + 3] + t[o + 6]) / 3 + nx * 1e-4; val cy = (t[o + 1] + t[o + 4] + t[o + 7]) / 3 + ny * 1e-4; val cz = (t[o + 2] + t[o + 5] + t[o + 8]) / 3 + nz * 1e-4
                var best = Double.MAX_VALUE
                for (j in 0 until n) {
                    if (j == i) continue
                    // slab test against the triangle's box, limited to 6 mm of travel
                    var tmin = 0.0; var tmax = min(best, 6.0); var miss = false
                    for (k in 0 until 3) {
                        val oc = if (k == 0) cx else if (k == 1) cy else cz; val dd = if (k == 0) nx else if (k == 1) ny else nz
                        val lo = bb[j * 6 + k]; val hi = bb[j * 6 + 3 + k]
                        if (abs(dd) < 1e-12) { if (oc < lo || oc > hi) { miss = true; break } }
                        else { var t1 = (lo - oc) / dd; var t2 = (hi - oc) / dd; if (t1 > t2) { val s = t1; t1 = t2; t2 = s }; if (t1 > tmin) tmin = t1; if (t2 < tmax) tmax = t2; if (tmin > tmax) { miss = true; break } }
                    }
                    if (miss) continue
                    val h = rayTri(cx, cy, cz, nx, ny, nz, t, j * 9)
                    if (h > 0 && h < best) best = h
                }
                if (best < Double.MAX_VALUE) { for (s in i until min(n, i + stride)) out[s] = best }
            }
            i += stride
        }
        return out
    }

    /** Möller–Trumbore; returns distance or -1. Double-sided. */
    fun rayTri(ox: Double, oy: Double, oz: Double, dx: Double, dy: Double, dz: Double, t: DoubleArray, o: Int): Double {
        val e1x = t[o + 3] - t[o]; val e1y = t[o + 4] - t[o + 1]; val e1z = t[o + 5] - t[o + 2]
        val e2x = t[o + 6] - t[o]; val e2y = t[o + 7] - t[o + 1]; val e2z = t[o + 8] - t[o + 2]
        val px = dy * e2z - dz * e2y; val py = dz * e2x - dx * e2z; val pz = dx * e2y - dy * e2x
        val det = e1x * px + e1y * py + e1z * pz
        if (abs(det) < 1e-12) return -1.0
        val inv = 1 / det
        val sx = ox - t[o]; val sy = oy - t[o + 1]; val sz = oz - t[o + 2]
        val u = (sx * px + sy * py + sz * pz) * inv; if (u < 0 || u > 1) return -1.0
        val qx = sy * e1z - sz * e1y; val qy = sz * e1x - sx * e1z; val qz = sx * e1y - sy * e1x
        val vv = (dx * qx + dy * qy + dz * qz) * inv; if (vv < 0 || u + vv > 1) return -1.0
        val d = (e2x * qx + e2y * qy + e2z * qz) * inv
        return if (d > 1e-7) d else -1.0
    }

    class Hit(val id: Long, val dist: Double, val p: DoubleArray, val n: DoubleArray)

    fun pick(ox: Double, oy: Double, oz: Double, dx: Double, dy: Double, dz: Double, scene: Scene, worlds: Map<Long, DoubleArray>, metalOnly: Boolean = false): Hit? {
        var best: Hit? = null
        for (o in scene.objs) {
            if (o.hidden || (metalOnly && o.mat != "metal")) continue
            val t = worlds[o.id] ?: continue
            val bb = bounds(t)
            if (!rayBox(ox, oy, oz, dx, dy, dz, bb)) continue
            var j = 0
            while (j < t.size) {
                val h = rayTri(ox, oy, oz, dx, dy, dz, t, j)
                if (h > 0 && (best == null || h < best.dist)) {
                    val e1 = v(t[j + 3] - t[j], t[j + 4] - t[j + 1], t[j + 5] - t[j + 2]); val e2 = v(t[j + 6] - t[j], t[j + 7] - t[j + 1], t[j + 8] - t[j + 2])
                    var nn = v(e1[1] * e2[2] - e1[2] * e2[1], e1[2] * e2[0] - e1[0] * e2[2], e1[0] * e2[1] - e1[1] * e2[0])
                    val l = sqrt(nn[0] * nn[0] + nn[1] * nn[1] + nn[2] * nn[2]).takeIf { it > 0 } ?: 1.0; nn = v(nn[0] / l, nn[1] / l, nn[2] / l)
                    best = Hit(o.id, h, v(ox + dx * h, oy + dy * h, oz + dz * h), nn)
                }
                j += 9
            }
        }
        return best
    }

    private fun rayBox(ox: Double, oy: Double, oz: Double, dx: Double, dy: Double, dz: Double, b: DoubleArray): Boolean {
        var tmin = -1e9; var tmax = 1e9
        val o = doubleArrayOf(ox, oy, oz); val d = doubleArrayOf(dx, dy, dz)
        for (k in 0 until 3) {
            if (abs(d[k]) < 1e-12) { if (o[k] < b[k] - 1e-6 || o[k] > b[k + 3] + 1e-6) return false; continue }
            var t1 = (b[k] - o[k]) / d[k]; var t2 = (b[k + 3] - o[k]) / d[k]; if (t1 > t2) { val s = t1; t1 = t2; t2 = s }
            tmin = max(tmin, t1); tmax = min(tmax, t2); if (tmin > tmax) return false
        }
        return tmax > 0
    }

    // ---------------- gem tools ----------------
    /** Builds prongs, a bezel, a gallery or a seat cutter that fit a gem object, in the gem's frame. */
    /**
     * The kit for a stone, with every claw given a foot that reaches down to the metal under the stone (the shank
     * or a plate), so the head is one piece with the ring instead of floating above it.
     */
    fun kitOn(scene: Scene, g: SObj, what: String, prongs: Int = 4, prongR: Double = 0.0, extra: Double = 0.0): List<SObj> = seat(scene, g, gemKit(g, what, prongs, prongR, extra))

    /** How far below the stone's centre the metal is, straight down its own axis from a point offset (lx, lz) in its frame. */
    fun depthBelow(scene: Scene, g: SObj, lx: Double = 0.0, lz: Double = 0.0): Double? {
        val metal = scene.objs.filter { !it.hidden && it.mat == "metal" }
        if (metal.isEmpty()) return null
        val worlds = metal.associate { it.id to world(it) }
        val m = matrix(g.copy(sx = 1.0, sy = 1.0, sz = 1.0)); val o = apply(m, v(lx, 0.0, lz))
        return pick(o[0], o[1], o[2], -m[3], -m[4], -m[5], scene.copy(objs = metal), worlds, metalOnly = true)?.dist
    }

    /** Gives each claw in [kit] a foot reaching down to the metal under stone [g]. */
    fun seat(scene: Scene, g: SObj, kit: List<SObj>): List<SObj> {
        val metal = scene.objs.filter { !it.hidden && it.mat == "metal" && it.kind != "prong" && it.kind != "gallery" }
        if (metal.isEmpty()) return kit
        val worlds = metal.associate { it.id to world(it) }
        val m = matrix(g.copy(sx = 1.0, sy = 1.0, sz = 1.0)); val ux = m[3]; val uy = m[4]; val uz = m[5]
        val xx = m[0]; val xy = m[1]; val xz = m[2]; val zx = m[6]; val zy = m[7]; val zz = m[8]
        val down = scene.copy(objs = metal)
        val hit = pick(g.x, g.y, g.z, -ux, -uy, -uz, down, worlds, metalOnly = true) ?: return kit
        return kit.map { k ->
            if (k.kind != "prong") return@map k
            val dx = k.x - g.x; val dy = k.y - g.y; val dz = k.z - g.z
            val lx = dx * xx + dy * xy + dz * xz; val lz = dx * zx + dy * zy + dz * zz; val ly = dx * ux + dy * uy + dz * uz
            val drop = ly + hit.dist + 0.6 // from the claw's base down to just inside the metal
            if (drop <= 0.05) return@map k
            val rr = hypot(lx, lz).takeIf { it > 1e-6 } ?: return@map k
            val land = min(rr, 0.9) // feet gather into a tight cluster over the shank
            k.copy(p = k.p + mapOf("foot" to drop, "fx" to -lx / rr * (rr - land), "fz" to -lz / rr * (rr - land)))
        }
    }

    private val FACETED = setOf("princess", "cushion", "emerald", "asscher", "radiant", "baguette")
    private val TWO_MIRRORS = FACETED + setOf("round", "oval", "cabochon", "marquise")

    /** Where the claws sit round a stone's girdle, mirrored about the stone's axes the way a setter lays them out:
     *  corners first on square and step cuts, a claw on every point of pears, hearts, marquises and trillions,
     *  and even spacing round the outline otherwise. */
    fun clawSpots(cut: String, len: Double, wid: Double, k: Int): List<DoubleArray> {
        val n = 1440
        val pts = Geo3D.resample(Geo3D.ccw(Geo3D.outline(if (cut == "cabochon") "oval" else cut, len, wid, 192)), n)
        val per = (0 until n).sumOf { i -> val b = pts[(i + 1) % n]; hypot(b[0] - pts[i][0], b[1] - pts[i][1]) }
        fun at(i: Int) = pts[((i % n) + n) % n]
        fun nearest(x: Double, y: Double) = pts.indices.minByOrNull { hypot(pts[it][0] - x, pts[it][1] - y) }!!
        fun extreme(dx: Double, dy: Double): Int { // middle of the flat or point that sticks out furthest that way
            val best = pts.maxOf { it[0] * dx + it[1] * dy }
            val c = pts.filter { it[0] * dx + it[1] * dy > best - 1e-3 * per }
            return nearest(c.sumOf { it[0] } / c.size, c.sumOf { it[1] } / c.size)
        }
        fun even(start: Int, offsetHalf: Boolean) = List(k) { j -> at(start + ((j + if (offsetHalf) 0.5 else 0.0) * n / k).roundToInt()) }
        // where the outline crosses each axis
        fun axis(dx: Double, dy: Double) = pts.indices.filter { pts[it][0] * dx + pts[it][1] * dy > 0 }.minByOrNull { abs(pts[it][0] * dy - pts[it][1] * dx) }!!
        val top = axis(0.0, 1.0); val bottom = axis(0.0, -1.0)
        val raw: List<DoubleArray> = when {
            cut in FACETED && k == 4 -> listOf(extreme(1.0, 1.0), extreme(-1.0, 1.0), extreme(-1.0, -1.0), extreme(1.0, -1.0)).map { at(it) }
            cut in FACETED && k == 8 && min(len, wid) < 5.0 -> // too narrow for paired claws: corners plus the middle of every side
                listOf(extreme(1.0, 1.0), extreme(-1.0, 1.0), extreme(-1.0, -1.0), extreme(1.0, -1.0), axis(1.0, 0.0), axis(-1.0, 0.0), top, bottom).map { at(it) }
            cut in FACETED && k == 8 -> { val off = (0.09 * min(len, wid) / per * n).roundToInt()
                listOf(extreme(1.0, 1.0), extreme(-1.0, 1.0), extreme(-1.0, -1.0), extreme(1.0, -1.0)).flatMap { listOf(at(it - off), at(it + off)) } }
            cut in FACETED && k == 6 -> listOf(extreme(1.0, 1.0), extreme(-1.0, 1.0), extreme(-1.0, -1.0), extreme(1.0, -1.0), axis(1.0, 0.0), axis(-1.0, 0.0)).map { at(it) }
            cut in FACETED && k == 3 -> listOf(at(top), at(extreme(-1.0, -1.0)), at(extreme(1.0, -1.0)))
            cut == "trillion" && k == 3 -> List(3) { j -> val a = PI / 2 + j * TAU / 3; at(extreme(cos(a), sin(a))) }
            cut == "trillion" && k == 6 -> List(6) { j -> val a = PI / 2 + j * TAU / 6; at(extreme(cos(a), sin(a))) }
            cut == "pear" -> even(bottom, false)             // the point always gets a claw
            cut == "heart" || cut == "trillion" || cut == "marquise" -> even(top, false)
            else -> even(top, k % 2 == 0)                      // rounds and ovals: none on the axis when the count is even
        }
        // pair each claw with its mirror image and meet in the middle, so both sides match exactly
        fun mirror(l: List<DoubleArray>, mx: Double, my: Double) = l.map { q ->
            val m = l.minByOrNull { hypot(it[0] - q[0] * mx, it[1] - q[1] * my) }!!
            doubleArrayOf((q[0] + m[0] * mx) / 2, (q[1] + m[1] * my) / 2)
        }
        var out = mirror(raw, -1.0, 1.0)
        if (cut in TWO_MIRRORS && k % 2 == 0) out = mirror(out, 1.0, -1.0)
        return out
    }


    /** [extra] leaves the claws that much longer than finished, for a setter who prefers to cut them down at the bench. */
    fun gemKit(g: SObj, what: String, prongs: Int = 4, prongR: Double = 0.0, extra: Double = 0.0): List<SObj> {
        val cut = g.s.ifEmpty { "round" }; val size = g.n("size"); val d = Geo3D.gemDims(cut, size)
        val m = matrix(g.copy(sx = 1.0, sy = 1.0, sz = 1.0))
        fun at(lx: Double, ly: Double, lz: Double) = apply(m, v(lx, ly, lz))
        fun child(kind: String, name: String, lx: Double, ly: Double, lz: Double, p: Map<String, Double>, extraRy: Double = 0.0, mat: String = "metal"): SObj {
            val c = at(lx, ly, lz)
            return SObj(0, name, kind, p, s = cut, mat = mat, x = c[0], y = c[1], z = c[2], rx = g.rx, ry = g.ry, rz = g.rz, layer = g.layer).let {
                if (extraRy == 0.0) it else rotateLocalY(it, g, extraRy)
            }
        }
        val pr = if (prongR > 0) prongR else Geo3D.autoProng(d) / 2
        return when (what) {
            "prongs" -> {
                val k = prongs.coerceIn(2, 8)
                clawSpots(cut, d.l, d.w, k).mapIndexed { i, q ->
                    val rr = hypot(q[0], q[1]); val ox = q[0] / rr * (rr + pr * 0.35); val oz = q[1] / rr * (rr + pr * 0.35)
                    // a real claw stops just over the bezel facets: about a third of the crown above the girdle, dome included
                    val tipR = pr * 0.85; val top = d.girdle + max(0.3, d.crown * 0.35)
                    child("prong", "Prong ${i + 1}", ox, -d.pav - 0.5, oz, mapOf("r" to pr, "h" to top + d.pav + 0.5 - tipR + extra.coerceIn(0.0, 5.0), "lean" to 0.0, "tip" to 0.85))
                }
            }
            "bezel" -> listOf(child("bezel", "Bezel", 0.0, -d.pav * 0.6, 0.0, mapOf("size" to size * 1.01, "wall" to 0.5, "h" to d.pav * 0.6 + d.girdle + d.crown * 0.45)))
            "gallery" -> listOf(child("gallery", "Gallery", 0.0, -d.girdle - d.pav * 0.25, 0.0, mapOf("size" to size, "wire" to pr * 0.8, "drop" to d.pav * 0.5)))
            "halo" -> {
                // melee round the girdle, a frame under them, and cutters for each
                val m = max(0.8, min(1.6, d.w * 0.2)); val outline = Geo3D.ccw(Geo3D.outline(if (cut == "cabochon") "oval" else cut, d.l, d.w, 96))
                val path = Geo3D.offset(Geo3D.resample(outline, 96), m / 2 + 0.25)
                val per = Geo3D.perimeter(path); val k = max(6, kotlin.math.floor(per / (m + 0.18)).toInt())
                val pts = Geo3D.resample(path, k)
                val gems = pts.mapIndexed { i, q -> child("gem", "Halo ${i + 1}", q[0], -d.girdle - 0.15, q[1], mapOf("size" to m), mat = "gem").copy(s = "round", gem = g.gem) }
                val wr = m * 0.42
                val frame = child("wire", "Halo frame", 0.0, -d.girdle - 0.15 - m * 0.5 - wr, 0.0, mapOf("wire" to wr, "closed" to 1.0)).copy(s = "", pts = Geo3D.resample(path, 24).map { it[0] to it[1] })
                gems + frame
            }
            "basket" -> gemKit(g, "prongs", prongs, prongR, extra) + listOf(
                child("gallery", "Upper rail", 0.0, -d.girdle - d.pav * 0.2, 0.0, mapOf("size" to size, "wire" to pr * 0.75, "drop" to 0.0)),
                child("gallery", "Lower rail", 0.0, -d.girdle - d.pav * 0.75, 0.0, mapOf("size" to size * 0.6, "wire" to pr * 0.75, "drop" to 0.0)),
            )
            "cutter" -> listOf(child("cutter", "Seat cutter", 0.0, 0.0, 0.0, mapOf("size" to size, "hole" to 0.5, "depth" to d.pav + 4.0), mat = "cutter"))
            else -> emptyList()
        }
    }

    private fun rotateLocalY(o: SObj, g: SObj, deg: Double) = o.copy(ry = o.ry + deg)

    /** Gems laid along a sketched rail on the floor plane (pavé line), spaced by size plus gap. */
    fun gemsAlongRail(rail: List<Pair<Double, Double>>, cut: String, size: Double, gap: Double, gem: Int, endSize: Double = size): List<SObj> {
        if (rail.size < 2) return emptyList()
        val c = spline(rail.map { doubleArrayOf(it.first, it.second) }, false, 12)
        val lens = DoubleArray(c.size); for (i in 1 until c.size) lens[i] = lens[i - 1] + hypot(c[i][0] - c[i - 1][0], c[i][1] - c[i - 1][1])
        val total = lens.last()
        // stations: (arc position, stone size). Even rows are spaced by pitch; graduated rows grow out from the centre stone.
        val stations = ArrayList<Pair<Double, Double>>()
        if (abs(endSize - size) < 0.01) {
            val pitch = size + gap; val count = max(1, floor(total / pitch).toInt()); val start = (total - (count - 1) * pitch) / 2
            for (k in 0 until count) stations += (start + k * pitch) to size
        } else {
            val mid = total / 2
            fun sizeAt(p: Double) = size + (endSize - size) * (abs(p - mid) / mid).coerceIn(0.0, 1.0)
            stations += mid to size
            for (dir in listOf(1, -1)) {
                var cur = mid; var cs = size
                while (true) {
                    var ns = sizeAt(cur + dir * (cs / 2 + gap + cs / 2)); ns = sizeAt(cur + dir * (cs / 2 + gap + ns / 2))
                    val next = cur + dir * (cs / 2 + gap + ns / 2)
                    if (next - ns / 2 < -1e-6 || next + ns / 2 > total + 1e-6) break
                    stations += next to ns; cur = next; cs = ns
                }
            }
            stations.sortBy { it.first }
        }
        return stations.mapIndexed { k, (s, sz) ->
            val d = Geo3D.gemDims(cut, sz)
            var i = 1; while (i < c.size - 1 && lens[i] < s) i++
            val f = ((s - lens[i - 1]) / max(1e-9, lens[i] - lens[i - 1])).coerceIn(0.0, 1.0)
            val x = c[i - 1][0] + (c[i][0] - c[i - 1][0]) * f; val z = c[i - 1][1] + (c[i][1] - c[i - 1][1]) * f
            val ang = atan2(c[i][0] - c[i - 1][0], c[i][1] - c[i - 1][1]) * 180 / PI
            SObj(0, "Pavé ${k + 1}", "gem", mapOf("size" to (sz * 100).roundToInt() / 100.0), s = cut, mat = "gem", gem = gem, x = x, y = d.pav + 0.3, z = z, ry = ang)
        }
    }

    /**
     * Beads raised between neighbouring stones, the way a setter cuts them up from the metal with a graver and
     * rounds them with a beading tool. One bead for each pair of stones closer than 0.6 mm at the girdle, sitting
     * in the gap and lapping over both girdles.
     */
    fun paveBeads(gems: List<SObj>, lift: Double = 0.1): List<SObj> {
        val g = gems.filter { it.mat == "gem" && it.kind == "gem" && it.mods.isEmpty() }
        val out = ArrayList<SObj>(); val placed = ArrayList<DoubleArray>()
        for (i in g.indices) for (j in i + 1 until g.size) {
            val a = g[i]; val b = g[j]
            val ra = a.n("size") * abs(a.sx) / 2; val rb = b.n("size") * abs(b.sx) / 2
            val dx = b.x - a.x; val dy = b.y - a.y; val dz = b.z - a.z; val d = sqrt(dx * dx + dy * dy + dz * dz)
            if (d < 1e-6 || d - ra - rb > 0.6) continue
            // the gap's middle, weighted toward the smaller stone so the bead sits in the actual gap
            val f = (ra + (d - ra - rb) / 2) / d
            val ma = matrix(a); val mb = matrix(b)
            var ux = ma[3] + mb[3]; var uy = ma[4] + mb[4]; var uz = ma[5] + mb[5]; val ul = sqrt(ux * ux + uy * uy + uz * uz).takeIf { it > 1e-9 } ?: 1.0
            ux /= ul; uy /= ul; uz /= ul
            val r = (0.2 * (ra + rb)).coerceIn(0.2, 0.6); val sink = lift + 0.15
            val p = v(a.x + dx * f - ux * sink, a.y + dy * f - uy * sink, a.z + dz * f - uz * sink)
            if (placed.any { q -> (q[0] - p[0]).let { it * it } + (q[1] - p[1]).let { it * it } + (q[2] - p[2]).let { it * it } < 0.35 * 0.35 }) continue
            placed += p
            val (rx, ry, rz) = alignY(v(ux, uy, uz))
            out += SObj(0, "Bead ${out.size + 1}", "bead", mapOf("r" to (r * 100).roundToInt() / 100.0), x = p[0], y = p[1], z = p[2], rx = rx, ry = ry, rz = rz, layer = 1)
        }
        return out
    }

    /**
     * Pavé field: shoots rays along dir over a hexagonal grid covering the target's silhouette and sets a stone
     * square to the surface at every hit. Stones closer than the gap to an earlier one are skipped.
     */
    fun paveField(target: DoubleArray, dir: DoubleArray, cut: String, size: Double, gap: Double, gem: Int, lift: Double, maxStones: Int = 400): List<SObj> {
        if (target.isEmpty()) return emptyList()
        val dl = sqrt(dir[0] * dir[0] + dir[1] * dir[1] + dir[2] * dir[2]); val d = v(dir[0] / dl, dir[1] / dl, dir[2] / dl)
        // grid plane basis
        val ref = if (abs(d[1]) < 0.9) v(0.0, 1.0, 0.0) else v(1.0, 0.0, 0.0)
        var u = v(ref[1] * d[2] - ref[2] * d[1], ref[2] * d[0] - ref[0] * d[2], ref[0] * d[1] - ref[1] * d[0]); val ul = sqrt(u[0] * u[0] + u[1] * u[1] + u[2] * u[2]); u = v(u[0] / ul, u[1] / ul, u[2] / ul)
        val w = v(d[1] * u[2] - d[2] * u[1], d[2] * u[0] - d[0] * u[2], d[0] * u[1] - d[1] * u[0])
        val b = bounds(target); val c = v((b[0] + b[3]) / 2, (b[1] + b[4]) / 2, (b[2] + b[5]) / 2)
        val half = sqrt((b[3] - b[0]) * (b[3] - b[0]) + (b[4] - b[1]) * (b[4] - b[1]) + (b[5] - b[2]) * (b[5] - b[2])) / 2 + size
        val pitch = size + gap; val rowH = pitch * sqrt(3.0) / 2
        val dims = Geo3D.gemDims(cut, size)
        val out = ArrayList<SObj>(); val centres = ArrayList<DoubleArray>()
        var row = 0; var yy = -half
        while (yy <= half && out.size < maxStones) {
            var xx = -half + (if (row % 2 == 1) pitch / 2 else 0.0)
            while (xx <= half && out.size < maxStones) {
                val o = v(c[0] + u[0] * xx + w[0] * yy - d[0] * half * 2, c[1] + u[1] * xx + w[1] * yy - d[1] * half * 2, c[2] + u[2] * xx + w[2] * yy - d[2] * half * 2)
                var best = -1.0; var bi = -1; var j = 0
                while (j < target.size) { val h = rayTri(o[0], o[1], o[2], d[0], d[1], d[2], target, j); if (h > 0 && (best < 0 || h < best)) { best = h; bi = j }; j += 9 }
                if (bi >= 0) {
                    val t = target; val e1 = v(t[bi + 3] - t[bi], t[bi + 4] - t[bi + 1], t[bi + 5] - t[bi + 2]); val e2 = v(t[bi + 6] - t[bi], t[bi + 7] - t[bi + 1], t[bi + 8] - t[bi + 2])
                    var nn = v(e1[1] * e2[2] - e1[2] * e2[1], e1[2] * e2[0] - e1[0] * e2[2], e1[0] * e2[1] - e1[1] * e2[0]); val nl = sqrt(nn[0] * nn[0] + nn[1] * nn[1] + nn[2] * nn[2]).takeIf { it > 0 } ?: 1.0
                    nn = v(nn[0] / nl, nn[1] / nl, nn[2] / nl); if (nn[0] * d[0] + nn[1] * d[1] + nn[2] * d[2] > 0) nn = v(-nn[0], -nn[1], -nn[2])
                    // keep only stones facing the viewer reasonably square, and away from edges
                    if (-(nn[0] * d[0] + nn[1] * d[1] + nn[2] * d[2]) > 0.5) {
                        val off = dims.girdle + lift
                        val p = v(o[0] + d[0] * best + nn[0] * off, o[1] + d[1] * best + nn[1] * off, o[2] + d[2] * best + nn[2] * off)
                        if (centres.none { q -> (q[0] - p[0]) * (q[0] - p[0]) + (q[1] - p[1]) * (q[1] - p[1]) + (q[2] - p[2]) * (q[2] - p[2]) < (pitch * 0.92) * (pitch * 0.92) }) {
                            centres += p
                            val (rx, ry, rz) = alignY(nn)
                            out += SObj(0, "Pavé ${out.size + 1}", "gem", mapOf("size" to size), s = cut, mat = "gem", gem = gem, x = p[0], y = p[1], z = p[2], rx = rx, ry = ry, rz = rz, layer = 1)
                        }
                    }
                }
                xx += pitch
            }
            yy += rowH; row++
        }
        return out
    }

    /** Keeps only the triangles on the near side of a section plane (axis, offset), for looking inside. */
    fun section(t: DoubleArray, axis: Int, at: Double): DoubleArray {
        val out = ArrayList<Double>(t.size); var i = 0
        while (i < t.size) { val cc = (t[i + axis] + t[i + 3 + axis] + t[i + 6 + axis]) / 3; if (cc <= at) for (k in 0 until 9) out += t[i + k]; i += 9 }
        return out.toDoubleArray()
    }

    /**
     * Sculpt brush on a world-space soup: every point within radius of the centre moves along the brush normal with a
     * smooth falloff. The move depends only on position, so welded seams stay closed. "smooth" relaxes instead.
     */
    fun sculpt(t: DoubleArray, c: DoubleArray, n: DoubleArray, radius: Double, amount: Double, brush: String): DoubleArray {
        val r2 = radius * radius
        if (brush == "smooth") {
            val ix = Indexed.of(t); val p = ix.p; val out = p.copyOf()
            val nb = Array(ix.nv) { HashSet<Int>() }
            for (i in ix.f.indices step 3) for (k in 0 until 3) { val a = ix.f[i + k]; val b = ix.f[i + (k + 1) % 3]; if (a != b) { nb[a] += b; nb[b] += a } }
            for (i in 0 until ix.nv) {
                val dx = p[i * 3] - c[0]; val dy = p[i * 3 + 1] - c[1]; val dz = p[i * 3 + 2] - c[2]; val d2 = dx * dx + dy * dy + dz * dz
                if (d2 >= r2 || nb[i].isEmpty()) continue
                val w = (1 - d2 / r2).let { it * it } * amount.coerceIn(0.0, 1.0)
                for (k in 0 until 3) { var sm = 0.0; for (j in nb[i]) sm += p[j * 3 + k]; out[i * 3 + k] = p[i * 3 + k] + w * (sm / nb[i].size - p[i * 3 + k]) }
            }
            return ix.soup(out)
        }
        val o = t.copyOf(); var i = 0
        while (i < o.size) {
            val dx = o[i] - c[0]; val dy = o[i + 1] - c[1]; val dz = o[i + 2] - c[2]; val d2 = dx * dx + dy * dy + dz * dz
            if (d2 < r2) { val w = (1 - d2 / r2).let { it * it } * amount; o[i] += n[0] * w; o[i + 1] += n[1] * w; o[i + 2] += n[2] * w }
            i += 3
        }
        return o
    }

    /** Splits every triangle into four without moving anything: more points to sculpt and texture. */
    fun refine(t: DoubleArray): DoubleArray = Indexed.of(t).split()

    /** Reads binary or ASCII STL into a triangle soup (millimetres assumed). */
    /** Wavefront OBJ of every visible object, one `o` per object, material named for its metal or gem so Blender and KeyShot can assign looks. Y up, millimetres. */
    fun toObj(s: Scene, worlds: Map<Long, DoubleArray>): String {
        val sb = StringBuilder("# Telchar Forge Studio · millimetres, Y up\n"); var base = 1
        for (o in s.objs) {
            if (o.hidden || o.mat == "cutter") continue
            val t = worlds[o.id] ?: continue
            val ix = Indexed.of(t)
            sb.append("o ").append(o.name.replace(Regex("\\s+"), "_")).append('_').append(o.id).append('\n')
            val mat = if (o.mat == "gem") "gem_" + GEMS[o.gem.coerceIn(0, GEMS.lastIndex)].name else "metal_" + METALS[(if (o.metal >= 0) o.metal else s.metal).coerceIn(0, METALS.lastIndex)].name
            sb.append("usemtl ").append(mat.replace(Regex("[^A-Za-z0-9_]"), "_")).append('\n')
            for (i in 0 until ix.nv) sb.append("v %.5f %.5f %.5f\n".format(java.util.Locale.ROOT, ix.p[i * 3], ix.p[i * 3 + 1], ix.p[i * 3 + 2]))
            for (f in 0 until ix.f.size / 3) sb.append("f ").append(ix.f[f * 3] + base).append(' ').append(ix.f[f * 3 + 1] + base).append(' ').append(ix.f[f * 3 + 2] + base).append('\n')
            base += ix.nv
        }
        return sb.toString()
    }

    /** Reads the vertices and faces of an OBJ (polygons are fanned into triangles; normals and UVs are ignored). */
    fun parseObj(text: String): DoubleArray {
        val v = ArrayList<Double>(); val out = ArrayList<Double>()
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.startsWith("v ")) { val p = line.substring(2).trim().split(Regex("\\s+")); if (p.size >= 3) p.take(3).forEach { v.add(it.toDoubleOrNull() ?: 0.0) } }
            else if (line.startsWith("f ")) {
                val n = v.size / 3
                val ids = line.substring(2).trim().split(Regex("\\s+")).mapNotNull { it.substringBefore('/').toIntOrNull()?.let { k -> if (k < 0) n + k else k - 1 } }.filter { it in 0 until n }
                for (k in 1 until ids.size - 1) for (q in intArrayOf(ids[0], ids[k], ids[k + 1])) { out.add(v[q * 3]); out.add(v[q * 3 + 1]); out.add(v[q * 3 + 2]) }
            }
        }
        return out.toDoubleArray()
    }

    fun parseStl(bytes: ByteArray): DoubleArray {
        if (bytes.size >= 84) {
            val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN); val n = bb.getInt(80)
            if (n > 0 && 84L + n.toLong() * 50 == bytes.size.toLong()) {
                val out = DoubleArray(n * 9)
                for (i in 0 until n) { val o = 84 + i * 50 + 12; for (k in 0 until 9) out[i * 9 + k] = bb.getFloat(o + k * 4).toDouble() }
                return out
            }
        }
        val text = String(bytes, Charsets.US_ASCII); val nums = ArrayList<Double>()
        Regex("vertex\\s+([-+0-9.eE]+)\\s+([-+0-9.eE]+)\\s+([-+0-9.eE]+)").findAll(text).forEach { m -> for (g in 1..3) nums += m.groupValues[g].toDouble() }
        return DoubleArray(nums.size / 9 * 9) { nums[it] }
    }

    /** Centres a soup over the origin and rests it on the floor. */
    fun recentre(t: DoubleArray): DoubleArray { val b = bounds(t); return moved(t, -(b[0] + b[3]) / 2, -b[1], -(b[2] + b[5]) / 2) }

    /** Moves an object straight down until it rests on whatever is below it (or the floor). */
    fun dropOnto(o: SObj, scene: Scene, worlds: Map<Long, DoubleArray>): SObj {
        val w = worlds[o.id] ?: world(o); val b = bounds(w)
        val probes = listOf(doubleArrayOf((b[0] + b[3]) / 2, (b[2] + b[5]) / 2), doubleArrayOf(b[0] * 0.75 + b[3] * 0.25, (b[2] + b[5]) / 2), doubleArrayOf(b[0] * 0.25 + b[3] * 0.75, (b[2] + b[5]) / 2),
            doubleArrayOf((b[0] + b[3]) / 2, b[2] * 0.75 + b[5] * 0.25), doubleArrayOf((b[0] + b[3]) / 2, b[2] * 0.25 + b[5] * 0.75))
        val others = scene.copy(objs = scene.objs.filter { it.id != o.id && it.mat != "cutter" })
        var top = 0.0
        for (pr in probes) {
            val h = pick(pr[0], b[1] + 0.01, pr[1], 0.0, -1.0, 0.0, others, worlds) ?: continue
            top = max(top, h.p[1])
        }
        return o.copy(y = o.y + (top - b[1]))
    }

    /**
     * Carats of one stone: the trade's estimating formulas (length × width × depth × a factor per cut, as used by
     * dealers and setters), scaled from diamond to the gem's specific gravity. Cabochons use the solid's volume.
     */
    fun carats(cut: String, size: Double, gem: Int): Double {
        val g = GEMS[gem.coerceIn(0, GEMS.lastIndex)]; val d = Geo3D.gemDims(cut, size); val depth = d.crown + d.pav + 2 * d.girdle
        val k = when (cut) {
            "round" -> return d.l * d.l * depth * 0.0061 * g.sg / 3.52
            "oval" -> return ((d.l + d.w) / 2).let { it * it } * depth * 0.0062 * g.sg / 3.52
            "princess", "baguette" -> 0.0083; "cushion" -> 0.0081; "emerald", "asscher", "radiant" -> 0.0080
            "pear", "heart" -> 0.0059; "marquise" -> 0.00565; "trillion" -> 0.0057
            else -> return abs(Geo3D.volume(Geo3D.gem(cut, size))) / 1000 * g.sg / 0.2
        }
        return d.l * d.w * depth * k * g.sg / 3.52
    }

    /** Stone length that gives the carat weight (volume grows with the cube of size). */
    fun sizeForCarats(cut: String, ct: Double, gem: Int): Double = Math.cbrt(ct / carats(cut, 1.0, gem))

    class StoneLine(val gem: Int, val cut: String, val size: Double, val count: Int, val ct: Double)

    /** Stones grouped by gem, cut and size for ordering: what you would send a stone dealer. */
    fun schedule(s: Scene): List<StoneLine> = s.objs.filter { it.mat == "gem" && it.kind == "gem" && !it.hidden }
        .groupBy { Triple(it.gem, it.s.ifEmpty { "round" }, (it.n("size") * abs(it.sx) * 20).roundToInt() / 20.0) }
        .map { (k, list) -> val count = list.sumOf { gemPieces(it) }; StoneLine(k.first, k.second, k.third, count, carats(k.second, k.third, k.first)) }
        .sortedWith(compareBy({ -it.size }, { it.cut }))

    /** Pairs of single stones whose girdles are closer than [minGap] mm (negative means they overlap). Arrays are skipped. */
    fun stoneClashes(s: Scene, minGap: Double = 0.1): List<Triple<SObj, SObj, Double>> {
        val g = s.objs.filter { it.mat == "gem" && it.kind == "gem" && !it.hidden && it.mods.isEmpty() }
        val out = ArrayList<Triple<SObj, SObj, Double>>()
        for (i in g.indices) for (j in i + 1 until g.size) {
            val a = g[i]; val b = g[j]
            val ra = a.n("size") * abs(a.sx) / 2; val rb = b.n("size") * abs(b.sx) / 2
            val dx = a.x - b.x; val dy = a.y - b.y; val dz = a.z - b.z
            val d = sqrt(dx * dx + dy * dy + dz * dz) - ra - rb
            if (d < minGap) out.add(Triple(a, b, d))
        }
        return out.sortedBy { it.third }
    }

    // ---------------- persistence ----------------
    private fun enc(t: DoubleArray): String {
        val bb = ByteBuffer.allocate(t.size * 4).order(ByteOrder.LITTLE_ENDIAN); t.forEach { bb.putFloat(it.toFloat()) }
        return java.util.Base64.getEncoder().encodeToString(bb.array())
    }
    private fun dec(s: String): DoubleArray {
        val bb = ByteBuffer.wrap(java.util.Base64.getDecoder().decode(s)).order(ByteOrder.LITTLE_ENDIAN)
        return DoubleArray(bb.remaining() / 4) { bb.getFloat().toDouble() }
    }

    fun toJson(s: Scene): JSONObject {
        val arr = JSONArray()
        for (o in s.objs) {
            val j = JSONObject().put("id", o.id).put("name", o.name).put("kind", o.kind).put("s", o.s).put("mat", o.mat).put("gem", o.gem)
                .put("x", o.x).put("y", o.y).put("z", o.z).put("rx", o.rx).put("ry", o.ry).put("rz", o.rz).put("sx", o.sx).put("sy", o.sy).put("sz", o.sz)
                .put("hidden", o.hidden).put("locked", o.locked).put("layer", o.layer).put("alloy", o.metal)
            val p = JSONObject(); o.p.forEach { (k, x) -> p.put(k, x) }; j.put("p", p)
            j.put("pts", JSONArray().apply { o.pts.forEach { put(it.first); put(it.second) } })
            j.put("rail", JSONArray().apply { o.rail.forEach { put(it.first); put(it.second) } })
            j.put("mods", JSONArray().apply { o.mods.forEach { put(JSONObject().put("type", it.type).put("a", it.a).put("b", it.b).put("c", it.c).put("axis", it.axis).put("on", it.on)) } })
            o.baked?.let { j.put("baked", enc(it.t)) }
            if (o.path.isNotEmpty()) j.put("path", JSONArray().apply { o.path.forEach { put(it.first); put(it.second) } })
            arr.put(j)
        }
        return JSONObject().put("objs", arr).put("metal", s.metal).put("nextId", s.nextId).put("v", 1)
    }

    fun fromJson(j: JSONObject): Scene {
        val arr = j.optJSONArray("objs") ?: JSONArray()
        val objs = List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val p = o.optJSONObject("p"); val pm = HashMap<String, Double>(); p?.keys()?.forEach { k -> pm[k] = p.getDouble(k) }
            fun pairs(name: String): List<Pair<Double, Double>> { val a = o.optJSONArray(name) ?: return emptyList(); return List(a.length() / 2) { k -> a.getDouble(k * 2) to a.getDouble(k * 2 + 1) } }
            val ma = o.optJSONArray("mods") ?: JSONArray()
            SObj(
                o.getLong("id"), o.optString("name"), o.optString("kind"), pm, o.optString("s"), pairs("pts"), pairs("rail"),
                o.optString("mat", "metal"), o.optInt("gem", 0).coerceIn(0, GEMS.lastIndex),
                o.optDouble("x", 0.0), o.optDouble("y", 0.0), o.optDouble("z", 0.0), o.optDouble("rx", 0.0), o.optDouble("ry", 0.0), o.optDouble("rz", 0.0),
                o.optDouble("sx", 1.0), o.optDouble("sy", 1.0), o.optDouble("sz", 1.0),
                List(ma.length()) { k -> val m = ma.getJSONObject(k); Mod(m.getString("type"), m.optDouble("a"), m.optDouble("b"), m.optDouble("c"), m.optInt("axis", 1), m.optBoolean("on", true)) },
                if (o.has("baked")) Baked(dec(o.getString("baked"))) else null,
                o.optBoolean("hidden"), o.optBoolean("locked"), o.optInt("layer", 0), o.optInt("alloy", -1).coerceIn(-1, METALS.lastIndex), pairs("path"),
            )
        }
        return Scene(objs, null, j.optInt("metal", 4).coerceIn(0, METALS.lastIndex), max(j.optLong("nextId", 1), (objs.maxOfOrNull { it.id } ?: 0) + 1))
    }

    // ---------------- starter templates ----------------
    fun template(name: String): Scene {
        var s = Scene()
        when (name) {
            "solitaire" -> {
                s = s.add(SObj(0, "Shank", "shank", s = "comfort"))
                val gem = SObj(0, "Centre stone", "gem", mapOf("size" to 6.5), s = "round", mat = "gem", y = Geo3D.ringId(7.0) / 2 + 1.8 + 3.4)
                s = s.add(gem); val g = s.selected!!
                s = s.addAll(kitOn(s, g, "prongs", 6)); s = s.addAll(gemKit(g, "gallery"))
                s = s.copy(sel = g.id)
            }
            "halo" -> {
                s = s.add(SObj(0, "Shank", "shank", mapOf("wTop" to 2.4, "wBot" to 2.0), s = "D-shape"))
                val top = Geo3D.ringId(7.0) / 2 + 1.8 + 3.0
                s = s.add(SObj(0, "Centre stone", "gem", mapOf("size" to 6.0), s = "round", mat = "gem", y = top)); val g = s.selected!!
                s = s.addAll(kitOn(s, g, "prongs", 4))
                s = s.add(SObj(0, "Halo stones", "gem", mapOf("size" to 1.3), s = "round", mat = "gem", y = top - 0.5, mods = listOf(Mod("polar", 18.0, 3.95, 360.0, 1))))
                s = s.add(SObj(0, "Halo frame", "torus", mapOf("R" to 3.95, "r" to 0.75, "seg" to 72.0), y = top - 1.7, rx = 90.0))
            }
            "band" -> {
                s = s.add(SObj(0, "Flat strip", "strip", mapOf("w" to 59.7, "h" to 1.7, "d" to 4.0, "res" to 0.4), mods = listOf(Mod("smooth", 2.0, 0.3), Mod("hammer", 0.09, 1.3), Mod("bend", 9.51, -0.85))))
            }
            "filigree" -> {
                val c = 10.5
                s = s.add(SObj(0, "Rope frame", "rope", mapOf("R" to 10.0), y = c))
                s = s.add(SObj(0, "Scrolls", "scroll", mapOf("size" to 6.0, "turns" to 2.0, "wire" to 0.3), y = c, rx = 90.0, mods = listOf(Mod("polar", 6.0, 5.2, 360.0, 1))))
                s = s.add(SObj(0, "Granule", "bead", mapOf("r" to 1.0), y = c - 1.0))
                s = s.add(SObj(0, "Jump ring", "jumpring", mapOf("id" to 3.0, "wire" to 0.8), y = c + 12.6, ry = 90.0))
            }
            "trilogy" -> {
                // three-stone ring: the side stones sit on the curve of the band, turned to face out
                s = s.add(SObj(0, "Shank", "shank", mapOf("wTop" to 2.8, "wBot" to 2.0, "tTop" to 1.9, "tBot" to 1.5), s = "comfort"))
                val r = Geo3D.ringId(7.0) / 2 + 1.9
                s = s.add(SObj(0, "Centre stone", "gem", mapOf("size" to 5.5), s = "round", mat = "gem", y = r + 2.9)); val g = s.selected!!
                s = s.addAll(kitOn(s, g, "prongs", 4))
                for (side in listOf(-1, 1)) {
                    val deg = 25.0 * side; val a = deg * PI / 180; val rr = r + 2.2
                    s = s.add(SObj(0, if (side < 0) "Left stone" else "Right stone", "gem", mapOf("size" to 4.0), s = "round", mat = "gem", x = rr * sin(a), y = rr * cos(a), rz = -deg))
                    s = s.addAll(kitOn(s, s.selected!!, "prongs", 4))
                }
                s = s.copy(sel = g.id)
            }
            "eternity" -> {
                // full eternity: one stone and one seat cutter, both copied round the band by a polar array
                val us = 6.5; val t = 2.0; val size = 2.2
                s = s.add(SObj(0, "Band", "shank", mapOf("us" to us, "wTop" to 3.0, "wBot" to 3.0, "tTop" to t, "tBot" to t), s = "flat"))
                val rOut = Geo3D.ringId(us) / 2 + t; val count = floor(2 * PI * rOut / (size + 0.25)).toDouble()
                s = s.add(SObj(0, "Eternity stones", "gem", mapOf("size" to size), s = "round", mat = "gem", mods = listOf(Mod("polar", count, rOut - 0.2, 360.0, 2)))); val g = s.selected!!
                s = s.addAll(gemKit(g.copy(mods = emptyList()), "cutter").map { it.copy(mods = g.mods) })
                s = s.copy(sel = g.id)
            }
            "pendant" -> {
                s = s.add(SObj(0, "Heart", "heart", mapOf("size" to 18.0, "t" to 1.6, "dome" to 1.5), rx = -90.0, y = 9.0))
                s = s.add(SObj(0, "Bail", "jumpring", mapOf("id" to 3.2, "wire" to 0.9), y = 19.0, ry = 90.0))
            }
        }
        return settle(s)
    }

    /** For a ring: how close each stone comes to the finger, in mm (inside surface of the band). Negative means it pokes through. */
    fun fingerClearance(s: Scene, worlds: Map<Long, DoubleArray> = emptyMap()): List<Pair<SObj, Double>> {
        val band = s.objs.firstOrNull { !it.hidden && it.mat == "metal" && ringUs(it) != null } ?: return emptyList()
        val us = ringUs(band) ?: return emptyList()
        // a tagged mesh stores its ring centre in its own coordinates (it was baked at the origin), so add its move
        val tag = if (band.p.containsKey("ringCx")) null else ringTag(band)
        val cx = band.p["ringCx"]?.let { it + band.x } ?: tag!!.getValue("ringCx"); val cy = band.p["ringCy"]?.let { it + band.y } ?: tag!!.getValue("ringCy"); val rIn = Geo3D.ringId(us) / 2
        return s.objs.filter { it.mat == "gem" && !it.hidden }.map { g ->
            val t = worlds[g.id] ?: world(g); var best = Double.MAX_VALUE; var i = 0
            while (i < t.size) { val d = hypot(t[i] - cx, t[i + 1] - cy); if (d < best) best = d; i += 3 }
            g to best - rIn
        }.sortedBy { it.second }
    }

    /** The ring size an object was built at: shanks, profile rings, strips bent round, and meshes baked from any of those. */
    fun ringUs(o: SObj): Double? = when {
        o.kind == "shank" || o.kind == "sweepring" -> o.n("us")
        o.mods.any { it.type == "bend" && it.on } -> o.mods.first { it.type == "bend" && it.on }.let { (it.a + it.b) * 2 - 11.63 } / 0.8128
        else -> o.p["ringUs"]
    }

    /** Params to carry onto a mesh baked from [o], so ring checks still know its size. */
    fun ringTag(o: SObj): Map<String, Double> {
        if (o.p.containsKey("ringUs")) return o.p.filterKeys { it.startsWith("ring") }.toMutableMap().also { m ->
            // the new mesh is baked in world space at the origin: fold this object's move into the stored centre
            m["ringCx"] = (m["ringCx"] ?: 0.0) + o.x; m["ringCy"] = (m["ringCy"] ?: 0.0) + o.y }
        val us = ringUs(o) ?: return emptyMap(); val w = world(o); val bb = boundsOf(w)
        // the hole's centre, not the box's: a band thicker at the top than the bottom has its hole below the box centre
        val cx = (bb[0] + bb[3]) / 2; val guess = (bb[1] + bb[4]) / 2
        var top = Double.MAX_VALUE; var bot = -Double.MAX_VALUE; var i = 0
        while (i < w.size) { if (abs(w[i] - cx) < 0.6) { val y = w[i + 1]; if (y > guess && y < top) top = y; if (y < guess && y > bot) bot = y }; i += 3 }
        val cy = if (top < Double.MAX_VALUE && bot > -Double.MAX_VALUE) (top + bot) / 2 else guess
        return mapOf("ringUs" to us, "ringCx" to cx, "ringCy" to cy)
    }

    /** The ring size of the scene's band, if it has one: from a shank, a profile ring or a strip bent to a ring. */
    fun ringSize(s: Scene): Double? {
        s.objs.firstOrNull { it.kind == "shank" || it.kind == "sweepring" }?.let { return it.n("us") }
        s.objs.firstOrNull { o -> o.mods.any { it.type == "bend" && it.on } }?.let { o ->
            val b = o.mods.first { it.type == "bend" }; val rin = b.a + b.b + (if (o.kind == "strip" || o.kind == "box") 0.0 else 0.0)
            return ((rin * 2 - 11.63) / 0.8128)
        }
        return null
    }

    /**
     * Resizes a ring design: bands get the new size and everything sitting above the band moves up or down with
     * its top, so heads and stones stay seated. The floor contact stays put.
     */
    fun resizeRing(s: Scene, us: Double): Scene {
        val old = ringSize(s) ?: return s
        val dr = (Geo3D.ringId(us) - Geo3D.ringId(old)) / 2
        if (abs(dr) < 1e-9) return s
        val bands = s.objs.filter { o -> o.kind == "shank" || o.kind == "sweepring" || o.mods.any { it.type == "bend" && it.on } }
        val centre = bands.firstOrNull()?.y ?: 0.0
        return s.copy(objs = s.objs.map { o ->
            when {
                o in bands -> {
                    var n = o.copy(y = o.y + dr)
                    if (o.kind == "shank" || o.kind == "sweepring") n = n.with("us", us)
                    if (o.mods.any { it.type == "bend" }) {
                        n = n.copy(mods = n.mods.map { m -> if (m.type == "bend") m.copy(a = m.a + dr) else m })
                        if (o.kind == "strip" || o.kind == "box") n = n.with("w", o.n("w") + TAU * dr)
                    }
                    n
                }
                o.y > centre + 0.5 -> o.copy(y = o.y + 2 * dr)
                else -> o.copy(y = o.y + dr)
            }
        })
    }

    /** Lifts the whole scene so its lowest point rests on the floor. */
    fun settle(s: Scene): Scene {
        val vis = s.objs.filter { !it.hidden && it.mat != "cutter" }; if (vis.isEmpty()) return s
        val minY = vis.minOf { boundsOf(world(it))[1] }
        return s.copy(objs = s.objs.map { it.copy(y = it.y - minY) })
    }

    /** Moves one object so it sits on the floor, centred at its current X and Z. */
    fun drop(o: SObj): SObj { val b = boundsOf(world(o)); return o.copy(y = o.y - b[1]) }

    val TEMPLATES = listOf("solitaire" to "Solitaire", "halo" to "Halo ring", "band" to "Hammered band", "trilogy" to "Three-stone ring", "eternity" to "Eternity band", "filigree" to "Filigree medallion", "pendant" to "Heart pendant")
}

/** An indexed mesh (welded vertices) for subdivision, smoothing and texturing. */
class Indexed(val p: DoubleArray, val f: IntArray) {
    companion object {
        fun of(t: DoubleArray): Indexed {
            val map = HashMap<Long, Int>(); val pos = ArrayList<Double>(); val f = IntArray(t.size / 3)
            val q = 1e4
            for (i in 0 until t.size / 3) {
                val x = t[i * 3]; val y = t[i * 3 + 1]; val z = t[i * 3 + 2]
                val key = ((Math.round(x * q) and 0x1FFFFF) shl 42) or ((Math.round(y * q) and 0x1FFFFF) shl 21) or (Math.round(z * q) and 0x1FFFFF)
                f[i] = map.getOrPut(key) { pos += x; pos += y; pos += z; pos.size / 3 - 1 }
            }
            return Indexed(pos.toDoubleArray(), f)
        }

        /** Flips triangles so that neighbours agree on winding (breadth-first over shared edges). */
        fun consistent(t: DoubleArray): DoubleArray {
            val ix = of(t); val nt = ix.f.size / 3; if (nt == 0) return t
            fun key(a: Int, b: Int) = if (a < b) (a.toLong() shl 32) or b.toLong() else (b.toLong() shl 32) or a.toLong()
            val edges = HashMap<Long, MutableList<Int>>()
            for (i in 0 until nt) for (k in 0 until 3) { val a = ix.f[i * 3 + k]; val b = ix.f[i * 3 + (k + 1) % 3]; if (a != b) edges.getOrPut(key(a, b)) { ArrayList(2) } += i }
            val flip = BooleanArray(nt); val seen = BooleanArray(nt); val q = ArrayDeque<Int>()
            fun dirOf(tri: Int, a: Int, b: Int): Int { // +1 if tri has edge a->b in its (possibly flipped) order, -1 if b->a
                for (k in 0 until 3) { val x = ix.f[tri * 3 + k]; val y = ix.f[tri * 3 + (k + 1) % 3]
                    if (x == a && y == b) return if (flip[tri]) -1 else 1
                    if (x == b && y == a) return if (flip[tri]) 1 else -1 }
                return 0
            }
            for (s0 in 0 until nt) {
                if (seen[s0]) continue
                seen[s0] = true; q.addLast(s0)
                while (q.isNotEmpty()) {
                    val i = q.removeFirst()
                    for (k in 0 until 3) {
                        val a = ix.f[i * 3 + k]; val b = ix.f[i * 3 + (k + 1) % 3]; if (a == b) continue
                        val list = edges[key(a, b)] ?: continue
                        if (list.size != 2) continue // only manifold edges carry orientation
                        val j = if (list[0] == i) list[1] else list[0]
                        if (seen[j]) continue
                        seen[j] = true
                        if (dirOf(j, a, b) == dirOf(i, a, b)) flip[j] = true
                        q.addLast(j)
                    }
                }
            }
            val o = t.copyOf()
            for (i in 0 until nt) if (flip[i]) { val b = i * 9; for (k in 0 until 3) { val x = o[b + 3 + k]; o[b + 3 + k] = o[b + 6 + k]; o[b + 6 + k] = x } }
            return o
        }
    }

    val nv get() = p.size / 3

    /** A normal per triangle corner, averaged over faces within the crease angle so hard edges stay crisp. */
    fun cornerNormals(creaseDeg: Double = 38.0): DoubleArray {
        val nt = f.size / 3; val fn = DoubleArray(nt * 3); val un = DoubleArray(nt * 3)
        for (i in 0 until nt) {
            val a = f[i * 3] * 3; val b = f[i * 3 + 1] * 3; val c = f[i * 3 + 2] * 3
            val ux = p[b] - p[a]; val uy = p[b + 1] - p[a + 1]; val uz = p[b + 2] - p[a + 2]
            val vx = p[c] - p[a]; val vy = p[c + 1] - p[a + 1]; val vz = p[c + 2] - p[a + 2]
            val nx = uy * vz - uz * vy; val ny = uz * vx - ux * vz; val nz = ux * vy - uy * vx
            fn[i * 3] = nx; fn[i * 3 + 1] = ny; fn[i * 3 + 2] = nz
            val l = sqrt(nx * nx + ny * ny + nz * nz).takeIf { it > 0 } ?: 1.0
            un[i * 3] = nx / l; un[i * 3 + 1] = ny / l; un[i * 3 + 2] = nz / l
        }
        val start = IntArray(nv + 1); for (x in f) start[x + 1]++
        for (i in 0 until nv) start[i + 1] += start[i]
        val fill = start.copyOf(); val faces = IntArray(f.size); for (i in f.indices) faces[fill[f[i]]++] = i / 3
        val cosT = cos(creaseDeg * PI / 180); val out = DoubleArray(f.size * 3)
        for (k in f.indices) {
            val i = k / 3; val vtx = f[k]; var sx = 0.0; var sy = 0.0; var sz = 0.0
            for (q in start[vtx] until start[vtx + 1]) {
                val j = faces[q]
                if (un[i * 3] * un[j * 3] + un[i * 3 + 1] * un[j * 3 + 1] + un[i * 3 + 2] * un[j * 3 + 2] >= cosT) { sx += fn[j * 3]; sy += fn[j * 3 + 1]; sz += fn[j * 3 + 2] }
            }
            val l = sqrt(sx * sx + sy * sy + sz * sz).takeIf { it > 0 } ?: 1.0
            out[k * 3] = sx / l; out[k * 3 + 1] = sy / l; out[k * 3 + 2] = sz / l
        }
        return out
    }

    fun soup(pp: DoubleArray = p): DoubleArray = DoubleArray(f.size * 3) { k -> pp[f[k / 3] * 3 + k % 3] }

    private fun neighbours(): Array<IntArray> {
        val sets = Array(nv) { HashSet<Int>() }
        for (i in f.indices step 3) for (k in 0 until 3) { val a = f[i + k]; val b = f[i + (k + 1) % 3]; if (a != b) { sets[a] += b; sets[b] += a } }
        return Array(nv) { sets[it].toIntArray() }
    }

    fun normals(pp: DoubleArray = p): DoubleArray {
        val n = DoubleArray(pp.size)
        for (i in f.indices step 3) {
            val a = f[i] * 3; val b = f[i + 1] * 3; val c = f[i + 2] * 3
            val ux = pp[b] - pp[a]; val uy = pp[b + 1] - pp[a + 1]; val uz = pp[b + 2] - pp[a + 2]
            val vx = pp[c] - pp[a]; val vy = pp[c + 1] - pp[a + 1]; val vz = pp[c + 2] - pp[a + 2]
            val nx = uy * vz - uz * vy; val ny = uz * vx - ux * vz; val nz = ux * vy - uy * vx
            for (o in intArrayOf(a, b, c)) { n[o] += nx; n[o + 1] += ny; n[o + 2] += nz }
        }
        for (i in 0 until n.size / 3) { val l = sqrt(n[i * 3] * n[i * 3] + n[i * 3 + 1] * n[i * 3 + 1] + n[i * 3 + 2] * n[i * 3 + 2]).takeIf { it > 0 } ?: 1.0; n[i * 3] /= l; n[i * 3 + 1] /= l; n[i * 3 + 2] /= l }
        return n
    }

    /** Loop subdivision: each triangle becomes four and the surface relaxes toward a smooth limit. */
    fun loop(): DoubleArray {
        val edgeMid = HashMap<Long, Int>(); val opp = HashMap<Long, MutableList<Int>>()
        fun key(a: Int, b: Int) = if (a < b) (a.toLong() shl 32) or b.toLong() else (b.toLong() shl 32) or a.toLong()
        for (i in f.indices step 3) for (k in 0 until 3) { val a = f[i + k]; val b = f[i + (k + 1) % 3]; val c = f[i + (k + 2) % 3]; opp.getOrPut(key(a, b)) { ArrayList(2) } += c }
        val nb = neighbours()
        val np = ArrayList<Double>(p.size * 4)
        // moved original vertices
        for (i in 0 until nv) {
            val ns = nb[i]; val n = ns.size
            if (n < 3) { np += p[i * 3]; np += p[i * 3 + 1]; np += p[i * 3 + 2]; continue }
            val beta = if (n == 3) 3.0 / 16 else 3.0 / (8 * n)
            for (d in 0 until 3) { var s = 0.0; for (j in ns) s += p[j * 3 + d]; np += p[i * 3 + d] * (1 - n * beta) + s * beta }
        }
        fun mid(a: Int, b: Int): Int = edgeMid.getOrPut(key(a, b)) {
            val o = opp[key(a, b)] ?: emptyList()
            for (d in 0 until 3) {
                np += if (o.size == 2) 0.375 * (p[a * 3 + d] + p[b * 3 + d]) + 0.125 * (p[o[0] * 3 + d] + p[o[1] * 3 + d]) else 0.5 * (p[a * 3 + d] + p[b * 3 + d])
            }
            np.size / 3 - 1
        }
        val nf = IntArray(f.size * 4); var o = 0
        for (i in f.indices step 3) {
            val a = f[i]; val b = f[i + 1]; val c = f[i + 2]; val ab = mid(a, b); val bc = mid(b, c); val ca = mid(c, a)
            for (x in intArrayOf(a, ab, ca, ab, b, bc, ca, bc, c, ab, bc, ca)) nf[o++] = x
        }
        return Indexed(np.toDoubleArray(), nf).soup()
    }

    fun split(): DoubleArray {
        val mids = HashMap<Long, Int>(); val np = ArrayList<Double>(p.size * 4); p.forEach { np += it }
        fun key(a: Int, b: Int) = if (a < b) (a.toLong() shl 32) or b.toLong() else (b.toLong() shl 32) or a.toLong()
        fun mid(a: Int, b: Int) = mids.getOrPut(key(a, b)) { for (d in 0 until 3) np += 0.5 * (p[a * 3 + d] + p[b * 3 + d]); np.size / 3 - 1 }
        val nf = IntArray(f.size * 4); var o = 0
        for (i in f.indices step 3) {
            val a = f[i]; val b = f[i + 1]; val c = f[i + 2]; val ab = mid(a, b); val bc = mid(b, c); val ca = mid(c, a)
            for (x in intArrayOf(a, ab, ca, ab, b, bc, ca, bc, c, ab, bc, ca)) nf[o++] = x
        }
        return Indexed(np.toDoubleArray(), nf).soup()
    }

    fun smooth(passes: Int, k: Double): DoubleArray {
        val nb = neighbours(); var cur = p.copyOf()
        repeat(passes) { pass ->
            val lam = if (pass % 2 == 0) k else -k * 1.04 // Taubin: shrink then inflate so volume holds
            val nx = cur.copyOf()
            for (i in 0 until nv) { val ns = nb[i]; if (ns.isEmpty()) continue
                for (d in 0 until 3) { var s = 0.0; for (j in ns) s += cur[j * 3 + d]; nx[i * 3 + d] = cur[i * 3 + d] + lam * (s / ns.size - cur[i * 3 + d]) } }
            cur = nx
        }
        return soup(cur)
    }

    /** Planishing-hammer texture: shallow overlapping dimples from a cellular pattern. */
    fun hammer(depth: Double, cell: Double): DoubleArray {
        val n = normals(); val out = p.copyOf()
        for (i in 0 until nv) {
            val x = p[i * 3] / cell; val y = p[i * 3 + 1] / cell; val z = p[i * 3 + 2] / cell
            val d = cellDist(x, y, z) // 0 at a dimple centre, ~1 at the ridges
            val dent = depth * (1 - (d * d).coerceAtMost(1.0))
            for (k in 0 until 3) out[i * 3 + k] -= n[i * 3 + k] * dent
        }
        return soup(out)
    }

    /** Engine-turned style patterns pushed into the surface: 0 flutes, 1 knurl, 2 Florentine, 3 bark. */
    fun pattern(depth: Double, pitch: Double, kind: Int): DoubleArray {
        val n = normals(); val out = p.copyOf(); val k = 2 * PI / pitch
        for (i in 0 until nv) {
            val x = p[i * 3]; val y = p[i * 3 + 1]; val z = p[i * 3 + 2]
            val u = x + z * 0.15 // a whisker of shear so flutes on a bent band stay crisp
            val v = when (kind.coerceIn(0, 3)) {
                0 -> 0.5 + 0.5 * cos(u * k)
                1 -> { val a = abs(sin((u + y) * k / 2)); val b = abs(sin((u - y) * k / 2)); min(a, b) }
                2 -> 0.5 * (0.5 + 0.5 * cos(u * k * 2.2)) + 0.5 * (0.5 + 0.5 * cos((y + z) * k * 0.7)) * 0.6
                else -> { val d = cellDist(x / pitch, y / pitch * 4, z / pitch); 0.3 * (0.5 + 0.5 * sin(y * k * 3 + d * 3)) + 0.7 * min(1.0, d) }
            }
            val dent = depth * (1 - v.coerceIn(0.0, 1.0))
            for (c in 0 until 3) out[i * 3 + c] -= n[i * 3 + c] * dent
        }
        return soup(out)
    }

    private fun hash(x: Int, y: Int, z: Int, s: Int): Double {
        var h = x * 374761393 + y * 668265263 + z * 1274126177 + s * 1442695041
        h = (h xor (h ushr 13)) * 1274126177; h = h xor (h ushr 16)
        return (h and 0xFFFFFF) / 16777216.0
    }

    private fun cellDist(x: Double, y: Double, z: Double): Double {
        val ix = floor(x).toInt(); val iy = floor(y).toInt(); val iz = floor(z).toInt(); var best = 9.0
        for (a in -1..1) for (b in -1..1) for (c in -1..1) {
            val cx = ix + a + hash(ix + a, iy + b, iz + c, 1); val cy = iy + b + hash(ix + a, iy + b, iz + c, 2); val cz = iz + c + hash(ix + a, iy + b, iz + c, 3)
            val d = (cx - x) * (cx - x) + (cy - y) * (cy - y) + (cz - z) * (cz - z); if (d < best) best = d
        }
        return sqrt(best) / 0.9
    }

    fun inflate(amount: Double): DoubleArray {
        val n = normals(); val out = p.copyOf(); for (i in out.indices) out[i] += n[i] * amount
        return soup(out)
    }

    /** Hollows a closed mesh: an inner skin offset inward by the wall, facing in. Good for lighter castings. */
    fun shell(wall: Double): DoubleArray {
        val n = normals(); val inner = p.copyOf(); for (i in inner.indices) inner[i] -= n[i] * wall
        val outer = soup(); val inn = soup(inner)
        var i = 0; while (i < inn.size) { for (k in 0 until 3) { val x = inn[i + 3 + k]; inn[i + 3 + k] = inn[i + 6 + k]; inn[i + 6 + k] = x }; i += 9 }
        return outer + inn
    }
}
