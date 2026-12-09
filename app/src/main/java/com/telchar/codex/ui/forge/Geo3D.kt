package com.telchar.codex.ui.forge

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/* Forge 3D geometry. Mirrors web/geo3d.js.
   Units are millimetres. The finger axis is Z, the ring lies in the XY plane and its top points to +Y.
   A mesh holds 9 numbers per triangle. Every mesh is a closed surface so volumes are exact and STL export is watertight. */

/** vn, when given, holds a normal per triangle corner (9 numbers per triangle) for smooth shading. */
class Mesh(val kind: String, val part: String, val t: DoubleArray, val color: Int = 0, val count: Int = 0, val melee: Boolean = false, val vn: DoubleArray? = null)

data class LayoutInfo(
    val seat: Double = 0.0,
    val haloCount: Int = 0,
    val paveCount: Int = 0,
    val paveRows: Int = 0,
    val paveFit: Int = 0,
    val eternCount: Int = 0,
    val sideCut: String = "",
    val sideL: Double = 0.0,
    val faceArea: Double = 0.0,
    val target: DoubleArray? = null,
    val size: Double = 0.0,
    val floorY: Double? = null,
    val pair: Boolean = false,
    val places: List<Place> = emptyList(),
    val gallery: Double? = null,
    val cathArches: Int = 0,
    val bridgeRails: Int = 0,
    val engrWhere: String = "",
    val engrH: Double = 0.0,
    val engrFit: Boolean = true,
    val engrLen: Double = 0.0,
)

/** One set stone, for clearance checks: centre, tangent axis u, half-axes a (along u) and b (along the finger), prong pad. */
class Place(val c: V3, val u: V3, val a: Double, val b: Double, val pad: Double, var part: String, val culet: V3? = null, val floor: Double? = null, val inner: V3? = null)
class Problem(val kind: String, val parts: List<String>, val value: Double, val at: V3)
class Clearance(val problems: List<Problem>, val minGap: Double, val minFloor: Double, val minCulet: Double, val gallery: Double?)

class RingBuild(val meshes: List<Mesh>, val info: LayoutInfo)

class Run(val gems: DoubleArray, val metal: DoubleArray, val count: Int, val rows: Int, val fit: Int, val seat: Double, val places: List<Place> = emptyList())

data class GemDims(val l: Double, val w: Double, val crown: Double, val pav: Double, val girdle: Double)

data class RingSpec(
    val us: Double, val profile: String, val wTop: Double, val wBot: Double, val tTop: Double, val tBot: Double,
    val cut: String, val stoneMm: Double, val head: String, val setH: Double, val prongD: Double,
    val style: String = "solitaire", val pave: Boolean = false, val paveDeg: Double = 50.0, val meleeMm: Double = 1.3,
    val sideRatio: Double = 0.6, val etern: String = "half", val eternMm: Double = 2.5,
    val piece: String = "ring", val sigShape: String = "oval", val sigL: Double = 12.0, val sigW: Double = 10.0, val sigT: Double = 2.5,
    val sigStone: Boolean = false, val bId: Double = 62.0, val bW: Double = 6.0, val bT: Double = 2.2, val cuffGap: Double = 0.0,
    val pShape3: String = "oval", val pL: Double = 22.0, val pWd: Double = 16.0, val pT: Double = 1.5,
    val eType: String = "stud", val hoopD: Double = 14.0, val hoopT: Double = 1.6, val bezelWall: Double = 0.5,
    val cathedral: Boolean = false, val bridge: Boolean = false,
    val engr: String = "", val engrH: Double = 0.0, val engrMirror: Boolean = false,
)

typealias P2 = DoubleArray
typealias V3 = DoubleArray

private fun v(x: Double, y: Double, z: Double): V3 = doubleArrayOf(x, y, z)
private fun p(x: Double, y: Double): P2 = doubleArrayOf(x, y)

private class TriBuf {
    var a = DoubleArray(1800); var n = 0
    fun put(q: V3) { if (n + 3 > a.size) a = a.copyOf(a.size * 2); a[n++] = q[0]; a[n++] = q[1]; a[n++] = q[2] }
    fun tri(x: V3, y: V3, z: V3) { put(x); put(y); put(z) }
    fun quad(x: V3, y: V3, z: V3, w: V3) { tri(x, y, z); tri(x, z, w) }
    fun band(A: List<V3>, B: List<V3>) { val m = A.size; for (i in 0 until m) { val j = (i + 1) % m; quad(A[i], A[j], B[j], B[i]) } }
    fun fan(ring: List<V3>, apex: V3, flip: Boolean = false) {
        val m = ring.size
        for (i in 0 until m) { val j = (i + 1) % m; if (flip) tri(apex, ring[j], ring[i]) else tri(apex, ring[i], ring[j]) }
    }
    fun done(): DoubleArray = Geo3D.orient(a.copyOf(n))
}

object Geo3D {
    private const val TAU = PI * 2

    val CUTS3 = listOf("round", "oval", "princess", "emerald", "cushion", "pear", "marquise", "heart", "cabochon", "none")
    val HEADS = listOf("prong4" to "4 prong", "prong6" to "6 prong", "basket4" to "Basket 4", "basket" to "Basket 6", "bezel" to "Bezel", "none" to "None")
    val STYLES = listOf("solitaire" to "Solitaire", "halo" to "Halo", "three" to "Three-stone", "eternity" to "Eternity")

    // ---------- 2D outlines ----------
    fun outline(shape: String, len: Double, wid: Double, n: Int = 32): List<P2> {
        val pts = mutableListOf<P2>(); val a = wid / 2; val b = len / 2
        when (shape) {
            "round", "circle", "oval", "cabochon" -> for (i in 0 until n) { val t = i.toDouble() / n * TAU; pts += p(a * cos(t), b * sin(t)) }
            "princess", "square", "baguette" -> { pts += p(a, -b); pts += p(a, b); pts += p(-a, b); pts += p(-a, -b) }
            "asscher", "radiant" -> { val c = (if (shape == "asscher") 0.22 else 0.14) * wid
                listOf(p(a, -b + c), p(a, b - c), p(a - c, b), p(-a + c, b), p(-a, b - c), p(-a, -b + c), p(-a + c, -b), p(a - c, -b)).forEach { pts += it } }
            "trillion" -> { val m = max(3, n / 3)
                val vs = List(3) { k -> val ang = PI / 2 + k * TAU / 3; p(a * 1.15 * cos(ang), b * 1.15 * sin(ang) - b * 0.15) }
                for (k in 0 until 3) { val p0 = vs[k]; val p1 = vs[(k + 1) % 3]; val mx = (p0[0] + p1[0]) / 2; val my = (p0[1] + p1[1]) / 2; val ml = hypot(mx, my).takeIf { it > 0 } ?: 1.0
                    for (i in 0 until m) { val t = i.toDouble() / m; val bul = sin(PI * t) * 0.12 * a
                        pts += p(p0[0] + (p1[0] - p0[0]) * t + mx / ml * bul, p0[1] + (p1[1] - p0[1]) * t + my / ml * bul) } } }
            "emerald" -> { val c = 0.18 * wid
                listOf(p(a, -b + c), p(a, b - c), p(a - c, b), p(-a + c, b), p(-a, b - c), p(-a, -b + c), p(-a + c, -b), p(a - c, -b)).forEach { pts += it } }
            "cushion" -> { val r = 0.28 * wid
                for ((k, cxy) in listOf(p(a - r, b - r), p(-a + r, b - r), p(-a + r, -b + r), p(a - r, -b + r)).withIndex())
                    for (i in 0 until 4) { val t = (k + i / 4.0) * PI / 2; pts += p(cxy[0] + r * cos(t), cxy[1] + r * sin(t)) } }
            "pear" -> {
                val r = a; val cy = b - r; val m = max(6, n / 2)
                for (i in 0..m) { val t = i.toDouble() / m * PI; pts += p(r * cos(t), cy + r * sin(t)) }
                fun yAt(t: Double) = cy * (1 - t) * (1 - t) + (cy - (b + cy) * 0.55) * 2 * t * (1 - t) - b * t * t
                for (i in 1 until m) { val t = i.toDouble() / m; pts += p(-r * (1 - t) * (1 - t) - r * 0.95 * 2 * t * (1 - t), yAt(t)) }
                pts += p(0.0, -b)
                for (i in m - 1 downTo 1) { val t = i.toDouble() / m; pts += p(r * (1 - t) * (1 - t) + r * 0.95 * 2 * t * (1 - t), yAt(t)) }
                pts.reverse(); val last = pts.removeAt(pts.lastIndex); pts.add(0, last)
            }
            "marquise" -> { val m = n / 2
                for (i in 0 until m) { val t = -1 + 2.0 * i / m; pts += p(a * (1 - t * t), t * b) }
                for (i in 0 until m) { val t = 1 - 2.0 * i / m; pts += p(-a * (1 - t * t), t * b) } }
            "heart" -> { for (i in 0 until n) { val t = i.toDouble() / n * TAU
                    val x = 16 * sin(t).pow(3); val y = -(13 * cos(t) - 5 * cos(2 * t) - 2 * cos(3 * t) - cos(4 * t))
                    pts += p(x / 32 * wid, (y + 2) / 30 * len) }
                pts.reverse() }
            "hexagon" -> for (i in 0 until 6) { val t = (i * 60 - 90) * PI / 180; pts += p(a * cos(t), b * sin(t)) }
        }
        return pts
    }

    fun offset(pts: List<P2>, d: Double): List<P2> {
        val n = pts.size
        return List(n) { i ->
            val pp = pts[(i - 1 + n) % n]; val c = pts[i]; val q = pts[(i + 1) % n]
            val e1x = c[0] - pp[0]; val e1y = c[1] - pp[1]; val e2x = q[0] - c[0]; val e2y = q[1] - c[1]
            val l1 = hypot(e1x, e1y).takeIf { it > 0 } ?: 1.0; val l2 = hypot(e2x, e2y).takeIf { it > 0 } ?: 1.0
            val n1x = e1y / l1; val n1y = -e1x / l1; val n2x = e2y / l2; val n2y = -e2x / l2
            var nx = n1x + n2x; var ny = n1y + n2y; val nl = hypot(nx, ny).takeIf { it > 0 } ?: 1.0; nx /= nl; ny /= nl
            val k = min(2.5, 1 / max(0.4, nx * n1x + ny * n1y))
            p(c[0] + nx * d * k, c[1] + ny * d * k)
        }
    }

    private fun signedArea(p: List<P2>) = p.indices.sumOf { i -> val b = p[(i + 1) % p.size]; p[i][0] * b[1] - b[0] * p[i][1] } / 2
    fun ccw(p: List<P2>) = if (signedArea(p) < 0) p.reversed() else p
    fun perimeter(p: List<P2>) = p.indices.sumOf { i -> val b = p[(i + 1) % p.size]; hypot(b[0] - p[i][0], b[1] - p[i][1]) }

    // ---------- mesh helpers ----------
    fun volume(t: DoubleArray): Double {
        var s = 0.0; var i = 0
        while (i < t.size) {
            s += (t[i] * (t[i + 4] * t[i + 8] - t[i + 5] * t[i + 7]) - t[i + 1] * (t[i + 3] * t[i + 8] - t[i + 5] * t[i + 6]) + t[i + 2] * (t[i + 3] * t[i + 7] - t[i + 4] * t[i + 6])) / 6
            i += 9
        }
        return s
    }

    fun orient(t: DoubleArray): DoubleArray {
        if (volume(t) < 0) { var i = 0; while (i < t.size) { for (k in 0 until 3) { val x = t[i + 3 + k]; t[i + 3 + k] = t[i + 6 + k]; t[i + 6 + k] = x }; i += 9 } }
        return t
    }

    // 3x4 transform [u, v, w, origin]: local x→u, y→v, z→w
    fun transform(t: DoubleArray, m: DoubleArray): DoubleArray {
        val o = DoubleArray(t.size); var i = 0
        while (i < t.size) {
            val x = t[i]; val y = t[i + 1]; val z = t[i + 2]
            o[i] = m[9] + x * m[0] + y * m[3] + z * m[6]; o[i + 1] = m[10] + x * m[1] + y * m[4] + z * m[7]; o[i + 2] = m[11] + x * m[2] + y * m[5] + z * m[8]
            i += 3
        }
        return o
    }

    fun radialFrame(ang: Double, r: Double, z: Double = 0.0): DoubleArray { val c = cos(ang); val s = sin(ang); return doubleArrayOf(s, -c, 0.0, c, s, 0.0, 0.0, 0.0, 1.0, c * r, s * r, z) }

    private fun cross(a: V3, b: V3) = v(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])
    private fun unit(a: V3): V3 { val l = sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]).takeIf { it > 0 } ?: 1.0; return v(a[0] / l, a[1] / l, a[2] / l) }

    fun rod(a: V3, b: V3, r: Double, n: Int = 8, capTop: Boolean = true): DoubleArray {
        val t = TriBuf(); val w = unit(v(b[0] - a[0], b[1] - a[1], b[2] - a[2]))
        val u = unit(cross(w, if (abs(w[1]) < 0.9) v(0.0, 1.0, 0.0) else v(1.0, 0.0, 0.0)))
        val vv = cross(w, u)
        fun ring(c: V3, rr: Double) = List(n) { i -> val th = i.toDouble() / n * TAU; val cc = cos(th) * rr; val ss = sin(th) * rr
            v(c[0] + u[0] * cc + vv[0] * ss, c[1] + u[1] * cc + vv[1] * ss, c[2] + u[2] * cc + vv[2] * ss) }
        val A = ring(a, r); val B = ring(b, r)
        t.band(A, B); t.fan(A, a, true)
        if (capTop) {
            val m = v(b[0] + w[0] * r * 0.6, b[1] + w[1] * r * 0.6, b[2] + w[2] * r * 0.6)
            val C = ring(v(b[0] + w[0] * r * 0.35, b[1] + w[1] * r * 0.35, b[2] + w[2] * r * 0.35), r * 0.75)
            t.band(B, C); t.fan(C, m)
        } else t.fan(B, b)
        return t.done()
    }

    // prism from a 2D outline (in XZ) between heights y0 and y1, optionally hollow
    fun extrude(outer: List<P2>, y0: Double, y1: Double, inner: List<P2>? = null): DoubleArray {
        val t = TriBuf()
        val o0 = outer.map { v(it[0], y0, it[1]) }; val o1 = outer.map { v(it[0], y1, it[1]) }
        t.band(o0, o1)
        if (inner != null) {
            val i0 = inner.map { v(it[0], y0, it[1]) }; val i1 = inner.map { v(it[0], y1, it[1]) }
            t.band(i1, i0); t.band(o1, i1); t.band(i0, o0)
        } else {
            val cx = outer.sumOf { it[0] } / outer.size; val cz = outer.sumOf { it[1] } / outer.size
            t.fan(o1, v(cx, y1, cz), true); t.fan(o0, v(cx, y0, cz))
        }
        return t.done()
    }

    // ---------- gems: girdle centred at origin, table facing +Y, outline in XZ ----------
    private val CUTS = mapOf(
        "round" to doubleArrayOf(1.0, 0.162, 0.431, 0.56), "oval" to doubleArrayOf(0.72, 0.15, 0.43, 0.55),
        "princess" to doubleArrayOf(1.0, 0.11, 0.62, 0.7), "emerald" to doubleArrayOf(0.72, 0.12, 0.43, 0.62),
        "cushion" to doubleArrayOf(0.9, 0.16, 0.45, 0.55), "pear" to doubleArrayOf(0.62, 0.15, 0.43, 0.55),
        "marquise" to doubleArrayOf(0.5, 0.15, 0.43, 0.5), "heart" to doubleArrayOf(0.95, 0.14, 0.45, 0.52),
        "cabochon" to doubleArrayOf(0.75, 0.45, 0.06, 0.0),
        "baguette" to doubleArrayOf(0.33, 0.12, 0.5, 0.7), "asscher" to doubleArrayOf(1.0, 0.13, 0.45, 0.6),
        "radiant" to doubleArrayOf(0.8, 0.13, 0.5, 0.62), "trillion" to doubleArrayOf(1.0, 0.12, 0.4, 0.6),
    )

    fun gemDims(cut: String, len: Double): GemDims {
        val c = CUTS[cut] ?: CUTS.getValue("round"); val w = len * c[0]
        return GemDims(len, w, w * c[1], w * c[2], w * 0.015)
    }

    fun gem(cut: String, len: Double, detail: Int = 0): DoubleArray {
        val c = CUTS[cut] ?: CUTS.getValue("round"); val d = gemDims(cut, len); val t = TriBuf()
        val base = ccw(outline(if (cut == "cabochon") "oval" else cut, len, d.w, if (detail > 0) detail else if (cut == "round") 24 else 32))
        fun ring(s: Double, y: Double) = base.map { v(it[0] * s, y, it[1] * s) }
        val top = ring(1.0, d.girdle); val bot = ring(1.0, -d.girdle)
        t.band(bot, top)
        when (cut) {
            "cabochon" -> {
                var prev = top
                for (i in 1..5) { val a = i / 6.0 * PI / 2; val r = ring(cos(a), d.girdle + sin(a) * d.crown); t.band(prev, r); prev = r }
                t.fan(prev, v(0.0, d.girdle + d.crown, 0.0), true); t.fan(bot, v(0.0, -d.girdle - d.pav, 0.0))
            }
            "emerald", "princess", "baguette", "asscher" -> {
                val steps = if (cut == "emerald" || cut == "asscher") listOf(0.9 to 0.45, 0.78 to 0.8, c[3] to 1.0) else listOf(c[3] to 1.0)
                var prev = top
                for ((s, h) in steps) { val r = ring(s, d.girdle + d.crown * h); t.band(prev, r); prev = r }
                t.fan(prev, v(0.0, d.girdle + d.crown, 0.0), true)
                prev = bot
                for ((s, h) in listOf(0.66 to 0.33, 0.33 to 0.66)) { val r = ring(s, -d.girdle - d.pav * h); t.band(r, prev); prev = r }
                t.fan(prev, v(0.0, -d.girdle - d.pav, 0.0))
            }
            else -> {
                val star = base.mapIndexed { i, q -> val s = if (i % 2 == 1) 0.82 else 0.76; v(q[0] * s, d.girdle + d.crown * 0.55, q[1] * s) }
                val table = ring(c[3], d.girdle + d.crown)
                t.band(star, top); t.band(table, star)
                t.fan(table, v(0.0, d.girdle + d.crown, 0.0), true)
                val pm = base.mapIndexed { i, q -> val s = if (i % 2 == 1) 0.5 else 0.42; v(q[0] * s, -d.girdle - d.pav * 0.55, q[1] * s) }
                t.band(bot, pm); t.fan(pm, v(0.0, -d.girdle - d.pav, 0.0))
            }
        }
        return t.done()
    }

    // ---------- ring shank ----------
    // profile points are (u, v): u = 0 at the finger, 1 at the outside; v across the band from -0.5 to 0.5
    val PROFILES3: Map<String, List<P2>> = linkedMapOf(
        "flat" to List(16) { i ->
            val k = i / 4; val f = (i % 4) / 3.0; val r = 0.14
            val cs = listOf(p(1 - r, 0.5 - r * 0.5), p(r, 0.5 - r * 0.5), p(r, -0.5 + r * 0.5), p(1 - r, -0.5 + r * 0.5))[k]
            val a = (k + f) * PI / 2; p(cs[0] + r * cos(a), cs[1] + r * 0.5 * sin(a))
        },
        "D-shape" to List(13) { i -> val a = i / 12.0 * PI; p(0.06 + 0.94 * sin(a), 0.5 * cos(a)) } + listOf(p(0.0, -0.47), p(0.0, 0.47)),
        "comfort" to List(13) { i -> val a = i / 12.0 * PI; p(0.25 + 0.75 * sin(a), 0.5 * cos(a)) } +
            List(7) { i -> val vv = -0.45 + i / 6.0 * 0.9; p(0.18 * (1 - (vv / 0.45).pow(2)), vv) },
        "knife" to listOf(p(0.1, 0.5), p(0.55, 0.25), p(1.0, 0.0), p(0.55, -0.25), p(0.1, -0.5), p(0.0, -0.4), p(0.0, 0.4)),
        "court heavy" to List(13) { i -> val a = i / 12.0 * PI; p(0.3 + 0.7 * sin(a), 0.5 * cos(a)) } +
            List(7) { i -> val vv = -0.45 + i / 6.0 * 0.9; p(0.3 * (1 - (vv / 0.45).pow(2)), vv) },
    )

    fun ringId(us: Double) = 11.63 + 0.8128 * us

    /** idMm overrides the ring size (bangles); gapDeg opens the band at the bottom (cuffs). */
    fun shank(s: RingSpec, segs: Int = 96, idMm: Double = 0.0, gapDeg: Double = 0.0): DoubleArray {
        val rin = (if (idMm > 0) idMm else ringId(s.us)) / 2; val prof = ccw(PROFILES3[s.profile] ?: PROFILES3.getValue("D-shape"))
        val gap = gapDeg * PI / 180; val open = gap > 0; val a0 = if (open) -PI / 2 + gap / 2 else PI / 2; val span = TAU - gap
        val m = if (open) segs + 1 else segs
        val rings = List(m) { i ->
            val ang = a0 + i.toDouble() / segs * span; val k = (1 - cos(ang - PI / 2)) / 2
            val w = s.wTop + (s.wBot - s.wTop) * k; val th = s.tTop + (s.tBot - s.tTop) * k; val c = cos(ang); val sn = sin(ang)
            prof.map { q -> val r = rin + q[0] * th; v(c * r, sn * r, q[1] * w) }
        }
        val t = TriBuf(); for (i in 0 until m - 1) t.band(rings[i], rings[i + 1])
        if (open) {
            fun cen(r: List<V3>) = v(r.sumOf { it[0] } / r.size, r.sumOf { it[1] } / r.size, r.sumOf { it[2] } / r.size)
            t.fan(rings[0], cen(rings[0]), true); t.fan(rings[m - 1], cen(rings[m - 1]))
        } else t.band(rings[m - 1], rings[0])
        return t.done()
    }

    fun autoProng(d: GemDims) = min(1.4, max(0.7, d.w * 0.13))

    // ---------- heads ----------
    /** Where a part standing on the band ends, in a head's local frame: (x, z, prong Ø) -> point seated into the band. */
    class Seat(val depth: Double, val at: (Double, Double, Double) -> DoubleArray)

    fun seatFn(s: RingSpec, ang: Double, rf: Double, sink: Double = 0.35): Seat {
        val rin = ringId(s.us) / 2; val (w, th) = shankAt(s, ang)
        return Seat(th * 0.7) { x, z, pd ->
            val lim = max(0.0, w / 2 - max(0.25, pd * 0.5)); val zc = z.coerceIn(-lim, lim)
            val rs = rin + surf(s.profile, zc / w) * th - min(sink, th * 0.4)
            val xc = x.coerceIn(-rs * 0.9, rs * 0.9)
            doubleArrayOf(xc, sqrt(max(0.0, rs * rs - xc * xc)) - rf, zc)
        }
    }

    fun head(kind: String, cut: String, len: Double, baseY: Double, prongD: Double, seat: Seat? = null, wall: Double = 0.5): List<DoubleArray> {
        val d = gemDims(cut, len); val out = mutableListOf<DoubleArray>()
        val base = ccw(outline(if (cut == "cabochon") "oval" else cut, len, d.w, 32))
        if (kind == "bezel") {
            val inner = offset(base, 0.05); val outer = offset(base, 0.05 + wall)
            // seat the cup: drop its base until the edges across the band reach the metal (never through the finger hole)
            var by = baseY
            if (seat != null) { val c = seat.at(0.0, 0.0, 0.0)[1]; val e = seat.at(outer.maxOf { abs(it[0]) }, 0.0, 0.0)[1]; by = min(c, max(e, c - seat.depth)) }
            out += extrude(outer, by, d.girdle + max(0.35, d.crown * (if (cut == "cabochon") 0.4 else 0.3)), inner)
            out += extrude(inner, by, min(-d.pav - 0.1, by + 0.5))
        } else if (kind.startsWith("prong") || kind.startsWith("basket")) {
            val n = if (kind == "prong4" || kind == "basket4") 4 else 6
            val pd = if (prongD > 0) prongD else autoProng(d)
            for (c in cornerPoints(base, n, cut)) {
                val (x, z, nx, nz) = c.toList()
                val tip = v(x + nx * pd * 0.25, d.girdle + d.crown * 0.45, z + nz * pd * 0.25)
                val mid = v(x * 0.9 + nx * pd * 0.55, -d.pav * 0.35, z * 0.9 + nz * pd * 0.55)
                val foot = seat?.at?.invoke(x * 0.45, z * 0.45, pd) ?: v(x * 0.45, baseY, z * 0.45)
                out += rod(foot, mid, pd / 2, 8, false); out += rod(mid, tip, pd / 2, 8, true)
            }
            if (kind.startsWith("basket")) for ((h, s) in listOf(-d.pav * 0.3 to 0.95, -d.pav * 0.75 to 0.6)) {
                val sc = base.map { p(it[0] * s, it[1] * s) }
                out += extrude(offset(sc, pd * 0.45), h - pd * 0.3, h + pd * 0.3, offset(sc, -pd * 0.15))
            }
        }
        return out
    }

    private fun cornerPoints(base: List<P2>, n: Int, cut: String): List<DoubleArray> {
        val m = base.size
        if (cut == "princess") return base.map { q -> val l = hypot(q[0], q[1]).takeIf { it > 0 } ?: 1.0; doubleArrayOf(q[0], q[1], q[0] / l, q[1] / l) }
        if (cut == "emerald") return (0 until m).mapNotNull { i ->
            val a = base[i]; val b = base[(i + 1) % m]; val dx = b[0] - a[0]; val dz = b[1] - a[1]
            if (abs(dx) > 1e-6 && abs(dz) > 1e-6) { val l = hypot(dx, dz); doubleArrayOf((a[0] + b[0]) / 2, (a[1] + b[1]) / 2, dz / l, -dx / l) } else null
        }
        val per = perimeter(base); val lens = List(m) { i -> val b = base[(i + 1) % m]; hypot(b[0] - base[i][0], b[1] - base[i][1]) }
        val off = if (cut == "pear" || cut == "marquise" || cut == "heart") 0.0 else if (n == 4) 0.125 else 1.0 / 12
        return List(n) { k ->
            var dd = ((k.toDouble() / n + off) % 1.0) * per; var i = 0
            while (i < m - 1 && dd > lens[i]) { dd -= lens[i]; i++ }
            val a = base[i]; val b = base[(i + 1) % m]; val l = lens[i]; val f = if (l > 0) dd / l else 0.0
            val ex = b[0] - a[0]; val ez = b[1] - a[1]; val el = hypot(ex, ez).takeIf { it > 0 } ?: 1.0
            doubleArrayOf(a[0] + ex * f, a[1] + ez * f, ez / el, -ex / el)
        }
    }


    // ---------- accent stones ----------
    fun resample(pts: List<P2>, n: Int): List<P2> {
        val m = pts.size; val lens = List(m) { i -> val b = pts[(i + 1) % m]; hypot(b[0] - pts[i][0], b[1] - pts[i][1]) }
        val per = lens.sum(); var si = 0; var acc = 0.0
        return List(n) { k ->
            val d = k * per / n
            while (si < m - 1 && acc + lens[si] < d) { acc += lens[si]; si++ }
            val a = pts[si]; val b = pts[(si + 1) % m]; val f = if (lens[si] > 0) (d - acc) / lens[si] else 0.0
            p(a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f)
        }
    }

    private fun cat(parts: List<DoubleArray>): DoubleArray {
        val out = DoubleArray(parts.sumOf { it.size }); var o = 0
        for (a in parts) { System.arraycopy(a, 0, out, o, a.size); o += a.size }
        return out
    }

    private fun translate(t: DoubleArray, x: Double, y: Double, z: Double) = transform(t, doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0, x, y, z))

    /** Swept tube along a polyline with a radius per point; frames are parallel-transported so it never twists. */
    fun tube(pts: List<V3>, radii: List<Double>, n: Int = 10): DoubleArray {
        val t = TriBuf(); val m = pts.size
        val tan = List(m) { i -> val a = pts[min(m - 1, i + 1)]; val b = pts[max(0, i - 1)]; unit(v(a[0] - b[0], a[1] - b[1], a[2] - b[2])) }
        var u = unit(cross(tan[0], if (abs(tan[0][1]) < 0.9) v(0.0, 1.0, 0.0) else v(1.0, 0.0, 0.0)))
        val rings = List(m) { i ->
            val w = tan[i]; val dp = u[0] * w[0] + u[1] * w[1] + u[2] * w[2]
            u = unit(v(u[0] - dp * w[0], u[1] - dp * w[1], u[2] - dp * w[2])); val vv = cross(w, u); val r = radii[i]; val c0 = pts[i]
            List(n) { j -> val th = j.toDouble() / n * TAU; val c = cos(th) * r; val s = sin(th) * r; v(c0[0] + u[0] * c + vv[0] * s, c0[1] + u[1] * c + vv[1] * s, c0[2] + u[2] * c + vv[2] * s) }
        }
        for (i in 0 until m - 1) t.band(rings[i], rings[i + 1])
        t.fan(rings[0], pts[0], true)
        val e = pts[m - 1]; val w = tan[m - 1]; val r = radii[m - 1]
        t.fan(rings[m - 1], v(e[0] + w[0] * r * 0.7, e[1] + w[1] * r * 0.7, e[2] + w[2] * r * 0.7))
        return t.done()
    }

    fun sphere(c: V3, r: Double, n: Int = 4): DoubleArray {
        val t = TriBuf()
        val rings = (1 until n).map { i ->
            val ph = i.toDouble() / n * PI; val y = cos(ph) * r; val rr = sin(ph) * r
            List(n * 2) { k -> val th = k.toDouble() / (n * 2) * TAU; v(c[0] + cos(th) * rr, c[1] + y, c[2] + sin(th) * rr) }
        }
        t.fan(rings[0], v(c[0], c[1] + r, c[2]), true)
        for (i in 0 until rings.size - 1) t.band(rings[i], rings[i + 1])
        t.fan(rings.last(), v(c[0], c[1] - r, c[2]))
        return t.done()
    }

    /** Outer surface height of a profile (0..1) at v across the band (-0.5..0.5). */
    fun surf(profile: String, vv: Double): Double {
        val e = sqrt(max(0.0, 1 - 4 * vv * vv))
        return when (profile) { "flat" -> 1.0; "knife" -> max(0.1, 1 - abs(vv) * 1.8); "comfort" -> 0.25 + 0.75 * e; "court heavy" -> 0.3 + 0.7 * e; else -> 0.06 + 0.94 * e }
    }

    private fun shankAt(s: RingSpec, ang: Double): Pair<Double, Double> { val k = (1 - cos(ang - PI / 2)) / 2; return (s.wTop + (s.wBot - s.wTop) * k) to (s.tTop + (s.tBot - s.tTop) * k) }

    /** A run of round melee along the outside of the shank between angles a0 < a1, with shared beads. */
    fun paveRun(s: RingSpec, a0: Double, a1: Double, m: Double, forceRows: Int = 0, full: Boolean = false, gap: Double = 0.2): Run {
        val rin = ringId(s.us) / 2; val pitch = m + gap; val md = gemDims("round", m)
        var wMin = Double.MAX_VALUE; for (k in 0..8) wMin = min(wMin, shankAt(s, a0 + (a1 - a0) * k / 8).first)
        val fit = max(0, min(3, ((wMin - 0.5) / pitch).toInt()))
        val rows = if (forceRows > 0) forceRows else fit
        val empty = Run(DoubleArray(0), DoubleArray(0), 0, rows, fit, 0.0)
        if (rows == 0) return empty
        val rMid = rin + shankAt(s, (a0 + a1) / 2).second
        val count = ((a1 - a0) * rMid / pitch).toInt() + (if (full) 0 else 1)
        if (count < 1) return empty
        val dA = if (full) (a1 - a0) / count else pitch / rMid
        val start = if (full) a0 else (a0 + a1) / 2 - dA * (count - 1) / 2
        val tmpl = gem("round", m, 12); val gv = volume(tmpl); val br = max(0.2, m * 0.2)
        val gems = mutableListOf<DoubleArray>(); val metal = mutableListOf<DoubleArray>(); val places = mutableListOf<Place>()
        for (i in 0 until count) {
            val ang = start + i * dA; val (w, th) = shankAt(s, ang)
            for (j in 0 until rows) {
                val z = (j - (rows - 1) / 2.0) * pitch; val sh = surf(s.profile, z / w) * th; val r = rin + sh - md.girdle - 0.05
                gems += transform(tmpl, radialFrame(ang, r, z))
                places += Place(v(cos(ang) * r, sin(ang) * r, z), v(sin(ang), -cos(ang), 0.0), m / 2, m / 2, 0.0, "Pavé melee", floor = sh - (2 * md.girdle + 0.05 + md.pav), inner = v(cos(ang) * rin, sin(ang) * rin, z))
            }
        }
        // shared prongs between neighbouring stones, sized to overlap both girdles and sitting at girdle height so they grip
        val last = if (full) count - 1 else count
        for (i in 0..last) {
            val ang = start + (i - 0.5) * dA; val (w, th) = shankAt(s, ang)
            for (j in 0..rows) {
                val zIn = (j - rows / 2.0) * pitch; val edge = j == 0 || j == rows
                val z = if (edge) zIn - (if (zIn < 0) -1.0 else 1.0) * (pitch / 2 - m * 0.33) else zIn
                val half = (rows - 1) / 2.0
                val rowZ = ((Math.round(z / pitch + half) - half).coerceIn(-half, half)) * pitch
                val rg = rin + surf(s.profile, rowZ / w) * th - md.girdle - 0.05; val t = dA * rg / 2
                val bri = max(br, hypot(t, z - rowZ) - m / 2 + 0.12); val r = rg + md.girdle + bri * 0.35
                metal += sphere(v(cos(ang) * r, sin(ang) * r, z), bri, 6)
                val rb = rin + surf(s.profile, (z / w).coerceIn(-0.48, 0.48)) * th - 0.3
                if (r - bri * 0.5 > rb) metal += rod(v(cos(ang) * rb, sin(ang) * rb, z), v(cos(ang) * r, sin(ang) * r, z), bri * 0.75, 6, false)
            }
        }
        return Run(cat(gems), cat(metal), count * rows, rows, fit, count * rows * gv * 0.7, places)
    }

    private class Halo(val gems: DoubleArray, val metal: List<DoubleArray>, val count: Int, val seat: Double, val outerHalf: Double, val pts: List<V3>, val galleryY: Double)

    /** A halo of melee around the centre stone, in the head's local frame (girdle at origin, table up). */
    private fun halo(cut: String, len: Double, m: Double, pd: Double, baseY: Double, seat: Seat? = null): Halo {
        val d = gemDims(cut, len); val md = gemDims("round", m)
        val base = ccw(outline(if (cut == "cabochon") "oval" else cut, len, d.w, 48))
        val path = offset(base, pd * 0.6 + 0.25 + m / 2); val n = max(8, (perimeter(path) / (m + 0.2)).toInt())
        val pts = resample(path, n); val mids = resample(path, 2 * n); val hy = -0.1 - md.girdle
        val tmpl = gem("round", m, 12)
        val metal = mutableListOf(extrude(offset(path, m / 2 + 0.2), hy - md.pav - 0.25, hy - md.girdle, offset(path, -(m / 2 + 0.2))))
        val br = max(0.2, m * 0.2)
        var k = 1
        while (k < 2 * n) {
            val a = mids[(k - 1 + 2 * n) % (2 * n)]; val b = mids[(k + 1) % (2 * n)]; val c = mids[k]
            val tx = b[0] - a[0]; val tz = b[1] - a[1]; val tl = hypot(tx, tz).takeIf { it > 0 } ?: 1.0; val nx = tz / tl; val nz = -tx / tl
            for (sg in listOf(1.0, -1.0)) metal += sphere(v(c[0] + nx * sg * m / 2, hy + md.girdle + br * 0.2, c[1] + nz * sg * m / 2), br, 4)
            k += 2
        }
        val s8 = resample(path, 8)
        for (q in listOf(s8[1], s8[3], s8[5], s8[7])) metal += rod(v(q[0], hy - md.pav - 0.2, q[1]), seat?.at?.invoke(q[0] * 0.4, q[1] * 0.4, 0.9) ?: v(q[0] * 0.4, baseY, q[1] * 0.4), 0.45, 8, false)
        val outer = offset(path, m / 2 + 0.2)
        return Halo(cat(pts.map { translate(tmpl, it[0], hy, it[1]) }), metal, n, n * volume(tmpl) * 0.6, outer.maxOf { abs(it[0]) }, pts.map { v(it[0], hy, it[1]) }, hy - md.pav - 0.25)
    }

    fun lift(s: RingSpec, d: GemDims) = if (s.head == "bezel") d.pav + 0.3 else max(d.pav + 0.4, s.setH)

    // ---------- full ring assembly ----------
    fun buildRing(s: RingSpec, metalColor: Int, gemColor: Int, meleeColor: Int): RingBuild {
        val out = mutableListOf(Mesh("metal", "Shank", shank(s), metalColor))
        var info = LayoutInfo()
        val places = mutableListOf<Place>()
        fun pt(f: DoubleArray, q: V3) = v(f[9] + q[0] * f[0] + q[1] * f[3] + q[2] * f[6], f[10] + q[0] * f[1] + q[1] * f[4] + q[2] * f[7], f[11] + q[0] * f[2] + q[1] * f[5] + q[2] * f[8])
        val rTopOut = ringId(s.us) / 2 + s.tTop
        if (s.style == "eternity") {
            val full = s.etern == "full"
            val run = paveRun(s, if (full) PI / 2 else 0.0, if (full) PI / 2 + TAU else PI, s.eternMm, forceRows = 1, full = full, gap = 0.25)
            if (run.count > 0) {
                out += Mesh("metal", "Beads", run.metal, metalColor)
                out += Mesh("gem", "Eternity stones", run.gems, meleeColor, run.count, melee = true)
            }
            run.places.forEach { it.part = "Eternity stones" }
            return RingBuild(out, info.copy(seat = run.seat, eternCount = run.count, places = run.places))
        }
        var clear = 0.0
        var seat = 0.0
        if (s.cut != "none" && s.head != "none") {
            val d = gemDims(s.cut, s.stoneMm); val lift = lift(s, d); val baseY = -lift - 0.4
            val frame = radialFrame(PI / 2, rTopOut + lift)
            val pd = if (s.prongD > 0) s.prongD else autoProng(d)
            val headSeat = seatFn(s, PI / 2, rTopOut + lift)
            head(s.head, s.cut, s.stoneMm, baseY, s.prongD, headSeat, s.bezelWall).forEach { out += Mesh("metal", "Head", transform(it, frame), metalColor) }
            out += Mesh("gem", "Centre stone", transform(gem(s.cut, s.stoneMm), frame), gemColor, 1)
            places += Place(pt(frame, v(0.0, 0.0, 0.0)), v(1.0, 0.0, 0.0), d.w / 2, d.l / 2, if (s.head == "bezel") s.bezelWall + 0.05 else pd * 0.5, "Centre stone", culet = pt(frame, v(0.0, -d.girdle - d.pav, 0.0)))
            clear = d.w / 2 + if (s.head == "bezel") 0.55 else pd * 0.6
            if ((s.cathedral || s.bridge) && s.style != "three") {
                val c = cathedral(s, d, frame, lift, pd, headSeat)
                c.arches.forEach { out += Mesh("metal", "Cathedral", it, metalColor) }
                c.bridge.forEach { out += Mesh("metal", "Under-bridge", it, metalColor) }
                if (s.cathedral) clear = max(clear, c.startHalf)
                info = info.copy(cathArches = c.arches.size, bridgeRails = c.bridge.size)
            }
            if (s.style == "halo") {
                val h = halo(s.cut, s.stoneMm, s.meleeMm, if (s.head == "bezel") 0.9 else pd, baseY, headSeat)
                out += Mesh("gem", "Halo melee", transform(h.gems, frame), meleeColor, h.count, melee = true)
                h.metal.forEach { out += Mesh("metal", "Halo", transform(it, frame), metalColor) }
                seat += h.seat; clear = h.outerHalf; info = info.copy(haloCount = h.count, gallery = lift + h.galleryY)
                h.pts.forEach { places += Place(pt(frame, it), v(1.0, 0.0, 0.0), s.meleeMm / 2, s.meleeMm / 2, 0.0, "Halo melee") }
            }
            if (s.style == "three") {
                val sCut = if (s.cut in listOf("princess", "emerald", "cushion")) s.cut else "round"
                val sL = s.stoneMm * s.sideRatio
                val sd = gemDims(sCut, sL); val sLift = max(sd.pav + 0.4, min(s.setH, lift) * 0.8); val spd = min(1.2, max(0.6, sd.w * 0.13))
                var sideClear = clear + 0.25 + sd.w / 2 + spd * 0.6
                // auto-place: walk the side stones out until their girdles and prongs clear the centre head in 3D
                val cR = rTopOut + lift; val need = clear + sd.w / 2 + spd * 0.5 + 0.25
                fun angOf(sc: Double) = sc / (rTopOut + sLift * 0.6)
                for (k in 0 until 40) { val a = angOf(sideClear); if (hypot(sin(a) * (rTopOut + sLift), cos(a) * (rTopOut + sLift) - cR) >= need) break; sideClear += 0.1 }
                val sg = gem(sCut, sL); val sideGems = mutableListOf<DoubleArray>()
                for (side in listOf(-1, 1)) {
                    val ang = PI / 2 + side * angOf(sideClear); val f = radialFrame(ang, rTopOut + sLift)
                    sideGems += transform(sg, f)
                    places += Place(pt(f, v(0.0, 0.0, 0.0)), v(sin(ang), -cos(ang), 0.0), sd.w / 2, sd.l / 2, spd * 0.5, "Side stones", culet = pt(f, v(0.0, -sd.girdle - sd.pav, 0.0)))
                    head("prong4", sCut, sL, -sLift - 0.4, 0.0, seatFn(s, ang, rTopOut + sLift)).forEach { out += Mesh("metal", "Side heads", transform(it, f), metalColor) }
                }
                out += Mesh("gem", "Side stones", cat(sideGems), gemColor, 2)
                info = info.copy(sideCut = sCut, sideL = sL)
                clear = sideClear + sd.w / 2 + spd * 0.6
            }
        }
        if (s.pave) {
            val h = (clear + 0.5) / rTopOut; val span = s.paveDeg * PI / 180
            val runs = listOf(paveRun(s, PI / 2 + h, PI / 2 + h + span, s.meleeMm), paveRun(s, PI / 2 - h - span, PI / 2 - h, s.meleeMm))
            val count = runs.sumOf { it.count }
            if (count > 0) {
                out += Mesh("gem", "Pavé melee", cat(runs.map { it.gems }), meleeColor, count, melee = true)
                out += Mesh("metal", "Pavé beads", cat(runs.map { it.metal }), metalColor)
            }
            seat += runs.sumOf { it.seat }; runs.forEach { places += it.places }
            info = info.copy(paveCount = count, paveRows = runs[0].rows, paveFit = runs[0].fit)
        }
        return RingBuild(out, info.copy(seat = seat, places = places))
    }

    // ---------- cathedral shoulders and under-bridge ----------
    // Grown from the head that is actually built: each arch starts sunk into the shank shoulder and ends on a prong
    // (or the bezel cup) at the lower gallery height, so a taller or larger head simply makes longer arches. Mirrors G.cathedral.
    class Cathedral(val arches: List<DoubleArray>, val bridge: List<DoubleArray>, val startHalf: Double)

    private fun cathedral(s: RingSpec, d: GemDims, frame: DoubleArray, lift: Double, pd: Double, seat: Seat?): Cathedral {
        fun pt(f: DoubleArray, q: V3) = v(f[9] + q[0] * f[0] + q[1] * f[3] + q[2] * f[6], f[10] + q[0] * f[1] + q[1] * f[4] + q[2] * f[7], f[11] + q[0] * f[2] + q[1] * f[5] + q[2] * f[8])
        val rin = ringId(s.us) / 2; val rTopOut = rin + s.tTop
        val base = ccw(outline(if (s.cut == "cabochon") "oval" else s.cut, s.stoneMm, d.w, 32))
        val ey = -d.pav * 0.75; val r1 = max(0.4, pd * 0.45)
        fun endFor(sx: Int, sz: Int): V3 {
            if (s.head == "bezel") {
                val outer = offset(base, s.bezelWall + 0.05)
                val q = outer.maxByOrNull { it[0] * sx + 0.6 * it[1] * sz }!!
                val l = hypot(q[0], q[1]).takeIf { it > 0 } ?: 1.0; val k = r1 * 0.6
                return v(q[0] - q[0] / l * k, ey, q[1] - q[1] / l * k)
            }
            val cs = cornerPoints(base, if (s.head == "prong4" || s.head == "basket4") 4 else 6, s.cut).filter { it[0] * sx > 1e-6 && it[1] * sz >= -1e-6 }
            val c = cs.maxByOrNull { it[0] * sx * 0.5 + it[1] * sz } ?: doubleArrayOf(sx * d.w / 2, 0.0, sx.toDouble(), 0.0)
            val x = c[0]; val z = c[1]
            val foot = seat?.at?.invoke(x * 0.45, z * 0.45, pd) ?: v(x * 0.45, -lift - 0.4, z * 0.45)
            val mid = v(x * 0.9 + c[2] * pd * 0.55, -d.pav * 0.35, z * 0.9 + c[3] * pd * 0.55)
            val dy = (mid[1] - foot[1]).takeIf { it != 0.0 } ?: 1.0
            val t = ((ey - foot[1]) / dy).coerceIn(0.0, 1.0)
            return v(foot[0] + (mid[0] - foot[0]) * t, foot[1] + (mid[1] - foot[1]) * t, foot[2] + (mid[2] - foot[2]) * t)
        }
        val w = s.wTop; val r0 = (w * 0.18).coerceIn(0.5, 0.85)
        val headHalf = base.maxOf { abs(it[0]) } + pd
        val aS = (headHalf + 2.2 + lift * 0.5) / rTopOut
        val arches = mutableListOf<DoubleArray>(); val bridge = mutableListOf<DoubleArray>()
        val ends = HashMap<Pair<Int, Int>, V3>()
        for (sx in listOf(-1, 1)) for (sz in listOf(-1, 1)) {
            val eL = endFor(sx, sz); ends[sx to sz] = eL
            if (!s.cathedral) continue
            val e = pt(frame, eL); val ang = PI / 2 - sx * aS; val zS = sz * max(0.0, w / 2 - r0 * 0.9)
            val rs = rin + surf(s.profile, zS / w) * s.tTop - 0.3; val st = v(cos(ang) * rs, sin(ang) * rs, zS)
            val aC = PI / 2 - sx * aS * 0.5; val rc = rTopOut + min(lift * 0.35, 1.5); val c = v(cos(aC) * rc, sin(aC) * rc, (zS + e[2]) / 2)
            val n = 12
            val pts = List(n + 1) { i -> val t = i.toDouble() / n; val a = (1 - t) * (1 - t); val b = 2 * t * (1 - t); val cc = t * t; v(a * st[0] + b * c[0] + cc * e[0], a * st[1] + b * c[1] + cc * e[1], a * st[2] + b * c[2] + cc * e[2]) }
            arches += tube(pts, List(n + 1) { i -> r0 + (r1 - r0) * i / n }, 10)
        }
        if (s.bridge) for (sz in listOf(-1, 1)) {
            val a = pt(frame, ends[-1 to sz]!!); val b = pt(frame, ends[1 to sz]!!); val rb = max(0.35, pd * 0.4)
            bridge += cat(listOf(rod(a, b, rb, 8, false), sphere(a, rb, 4), sphere(b, rb, 4)))
        }
        return Cathedral(arches, bridge, aS * rTopOut + r0)
    }

    // ---------- clearance analysis ----------
    /** Stone to stone gaps, seat floors, culets and halo gallery, measured from the real stone positions. Mirrors G.clearance. */
    fun clearance(s: RingSpec, info: LayoutInfo): Clearance {
        val pl = info.places; val rin = ringId(s.us) / 2; val probs = mutableListOf<Problem>()
        fun toward(p: Place, d: V3): Double {
            val du = d[0] * p.u[0] + d[1] * p.u[1] + d[2] * p.u[2]; val dz = d[2]; val l = hypot(du, dz)
            val len = sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]).takeIf { it > 0 } ?: 1.0
            if (l < 1e-9) return p.pad
            val x = du / l / p.a; val y = dz / l / p.b
            return 1 / sqrt(x * x + y * y) * (l / len) + p.pad
        }
        var minGap = Double.POSITIVE_INFINITY; var worst: Pair<Place, Place>? = null
        for (i in pl.indices) for (j in i + 1 until pl.size) {
            val p = pl[i]; val q = pl[j]
            if (setOf(p.part, q.part) == setOf("Centre stone", "Halo melee")) continue
            val d = v(q.c[0] - p.c[0], q.c[1] - p.c[1], q.c[2] - p.c[2]); val len = sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2])
            if (len > 30) continue
            val g = len - toward(p, d) - toward(q, d)
            if (g < minGap) { minGap = g; worst = p to q }
        }
        worst?.let { (p, q) -> if (minGap < 0.05) probs += Problem("clash", listOf(p.part, q.part), minGap, v((p.c[0] + q.c[0]) / 2, (p.c[1] + q.c[1]) / 2, (p.c[2] + q.c[2]) / 2)) }
        var minFloor = Double.POSITIVE_INFINITY; var floorP: Place? = null
        var minCulet = Double.POSITIVE_INFINITY; var culetP: Place? = null
        for (p in pl) {
            p.floor?.let { if (it < minFloor) { minFloor = it; floorP = p } }
            p.culet?.let { c ->
                val r = hypot(c[0], c[1]); val (w, th) = shankAt(s, atan2(c[1], c[0]))
                val surface = if (abs(c[2]) < w / 2) rin + surf(s.profile, c[2] / w) * th else rin
                if (r - surface < minCulet) { minCulet = r - surface; culetP = p }
            }
        }
        floorP?.let { if (minFloor < 0.4) probs += Problem("floor", listOf(it.part), minFloor, it.inner ?: it.c) }
        culetP?.let { if (minCulet < 0.15) probs += Problem("culet", listOf(it.part), minCulet, it.culet!!) }
        info.gallery?.let { if (it < 0.15) probs += Problem("gallery", listOf("Halo"), it, v(0.0, rin + s.tTop, 0.0)) }
        return Clearance(probs, minGap, minFloor, minCulet, info.gallery)
    }

    // ---------- cycle 8: more pieces ----------
    val SIGNETS = listOf("oval", "round", "cushion", "octagon", "square")
    val PENDANTS = listOf("oval", "circle", "pear", "cushion", "hexagon", "octagon", "heart")
    val PIECES = listOf("ring" to "Ring", "signet" to "Signet", "bangle" to "Bangle", "pendant" to "Pendant", "earring" to "Earring")
    private val ID3 = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0)

    /** Torus arc in the local XY plane (axis Z); closed when the span is a full turn. */
    fun torus(bigR: Double, r: Double, a0: Double = 0.0, a1: Double = TAU, segs: Int = 48, n: Int = 10): DoubleArray {
        val closed = abs(a1 - a0 - TAU) < 1e-6; val m = if (closed) segs else segs + 1; val t = TriBuf()
        val rings = List(m) { i ->
            val a = a0 + (a1 - a0) * i / segs; val c = cos(a); val s = sin(a)
            List(n) { k -> val th = k.toDouble() / n * TAU; val rr = bigR + r * cos(th); v(c * rr, s * rr, r * sin(th)) }
        }
        for (i in 0 until m - 1) t.band(rings[i], rings[i + 1])
        if (closed) t.band(rings[m - 1], rings[0])
        else { t.fan(rings[0], v(cos(a0) * bigR, sin(a0) * bigR, 0.0), true); t.fan(rings[m - 1], v(cos(a1) * bigR, sin(a1) * bigR, 0.0)) }
        return t.done()
    }

    /** Slab with a bevelled top edge: outline in XZ, from y = -th to y = 0. */
    fun slab(outline: List<P2>, th: Double, bevel: Double = 0.35): DoubleArray {
        val t = TriBuf(); val o = ccw(outline); val inset = offset(o, -bevel)
        val cx = o.sumOf { it[0] } / o.size; val cz = o.sumOf { it[1] } / o.size
        val b0 = o.map { v(it[0], -th, it[1]) }; val b1 = o.map { v(it[0], -min(bevel, th * 0.4), it[1]) }; val b2 = inset.map { v(it[0], 0.0, it[1]) }
        t.band(b0, b1); t.band(b1, b2); t.fan(b2, v(cx, 0.0, cz), true); t.fan(b0, v(cx, -th, cz))
        return t.done()
    }

    private fun shape2(s: String, len: Double, wid: Double): List<P2> = when (s) {
        "octagon" -> List(8) { i -> val a = (i + 0.5) / 8 * TAU; p(wid / 2 * cos(a) / cos(PI / 8), len / 2 * sin(a) / cos(PI / 8)) }
        "square" -> outline("cushion", len, wid)
        "circle" -> outline("round", len, wid, 64)
        else -> outline(s, len, wid, 64)
    }

    /** Compose two 3x4 transforms: apply b, then a. */
    fun mul(a: DoubleArray, b: DoubleArray): DoubleArray {
        fun ap(x: Double, y: Double, z: Double) = doubleArrayOf(a[0] * x + a[3] * y + a[6] * z, a[1] * x + a[4] * y + a[7] * z, a[2] * x + a[5] * y + a[8] * z)
        val u = ap(b[0], b[1], b[2]); val vv = ap(b[3], b[4], b[5]); val w = ap(b[6], b[7], b[8]); val o = ap(b[9], b[10], b[11])
        return doubleArrayOf(u[0], u[1], u[2], vv[0], vv[1], vv[2], w[0], w[1], w[2], o[0] + a[9], o[1] + a[10], o[2] + a[11])
    }

    private fun stoneLift(s: RingSpec, d: GemDims) = if (s.head == "bezel") d.pav + 0.3 else max(d.pav + 0.4, s.setH)

    fun buildPiece(s: RingSpec, metalColor: Int, gemColor: Int, meleeColor: Int): RingBuild {
        val b = buildPiece0(s, metalColor, gemColor, meleeColor)
        val e = engraving(s) ?: return b
        val dark = (0xFF shl 24) or ((((metalColor shr 16) and 255) * 35 / 100) shl 16) or ((((metalColor shr 8) and 255) * 35 / 100) shl 8) or ((metalColor and 255) * 35 / 100)
        return RingBuild(b.meshes + Mesh("engrave", "Engraving", e.t, dark), b.info.copy(engrWhere = e.where, engrH = e.h, engrFit = e.fit, engrLen = e.len))
    }

    // ---------- engraving ----------
    // A single-stroke block font on a 4 × 6 grid (cap height 6), the way an engraver or laser traces letters. Mirrors G.FONT.
    private fun pl(vararg xy: Double): List<P2> = (xy.indices step 2).map { p(xy[it], xy[it + 1]) }
    private val O_ = pl(1.0, 0.0, 0.0, 1.0, 0.0, 5.0, 1.0, 6.0, 3.0, 6.0, 4.0, 5.0, 4.0, 1.0, 3.0, 0.0, 1.0, 0.0)
    private val P_ = pl(0.0, 0.0, 0.0, 6.0, 3.0, 6.0, 4.0, 5.0, 4.0, 4.0, 3.0, 3.0, 0.0, 3.0)
    private val FONT: Map<Char, List<List<P2>>> by lazy { mapOf(
        'A' to listOf(pl(0.0, 0.0, 2.0, 6.0, 4.0, 0.0), pl(1.0, 3.0, 3.0, 3.0)),
        'B' to listOf(pl(0.0, 0.0, 0.0, 6.0, 3.0, 6.0, 4.0, 5.0, 4.0, 4.0, 3.0, 3.0, 0.0, 3.0), pl(3.0, 3.0, 4.0, 2.0, 4.0, 1.0, 3.0, 0.0, 0.0, 0.0)),
        'C' to listOf(pl(4.0, 5.0, 3.0, 6.0, 1.0, 6.0, 0.0, 5.0, 0.0, 1.0, 1.0, 0.0, 3.0, 0.0, 4.0, 1.0)),
        'D' to listOf(pl(0.0, 0.0, 0.0, 6.0, 3.0, 6.0, 4.0, 5.0, 4.0, 1.0, 3.0, 0.0, 0.0, 0.0)),
        'E' to listOf(pl(4.0, 6.0, 0.0, 6.0, 0.0, 0.0, 4.0, 0.0), pl(0.0, 3.0, 3.0, 3.0)),
        'F' to listOf(pl(4.0, 6.0, 0.0, 6.0, 0.0, 0.0), pl(0.0, 3.0, 3.0, 3.0)),
        'G' to listOf(pl(4.0, 5.0, 3.0, 6.0, 1.0, 6.0, 0.0, 5.0, 0.0, 1.0, 1.0, 0.0, 3.0, 0.0, 4.0, 1.0, 4.0, 3.0, 2.0, 3.0)),
        'H' to listOf(pl(0.0, 0.0, 0.0, 6.0), pl(4.0, 0.0, 4.0, 6.0), pl(0.0, 3.0, 4.0, 3.0)),
        'I' to listOf(pl(1.0, 6.0, 3.0, 6.0), pl(2.0, 6.0, 2.0, 0.0), pl(1.0, 0.0, 3.0, 0.0)),
        'J' to listOf(pl(4.0, 6.0, 4.0, 1.0, 3.0, 0.0, 1.0, 0.0, 0.0, 1.0)),
        'K' to listOf(pl(0.0, 0.0, 0.0, 6.0), pl(4.0, 6.0, 0.0, 2.0), pl(1.0, 3.0, 4.0, 0.0)),
        'L' to listOf(pl(0.0, 6.0, 0.0, 0.0, 4.0, 0.0)),
        'M' to listOf(pl(0.0, 0.0, 0.0, 6.0, 2.0, 3.0, 4.0, 6.0, 4.0, 0.0)),
        'N' to listOf(pl(0.0, 0.0, 0.0, 6.0, 4.0, 0.0, 4.0, 6.0)),
        'O' to listOf(O_), 'P' to listOf(P_), 'Q' to listOf(O_, pl(2.0, 2.0, 4.0, 0.0)), 'R' to listOf(P_, pl(2.0, 3.0, 4.0, 0.0)),
        'S' to listOf(pl(4.0, 5.0, 3.0, 6.0, 1.0, 6.0, 0.0, 5.0, 0.0, 4.0, 1.0, 3.0, 3.0, 3.0, 4.0, 2.0, 4.0, 1.0, 3.0, 0.0, 1.0, 0.0, 0.0, 1.0)),
        'T' to listOf(pl(0.0, 6.0, 4.0, 6.0), pl(2.0, 6.0, 2.0, 0.0)),
        'U' to listOf(pl(0.0, 6.0, 0.0, 1.0, 1.0, 0.0, 3.0, 0.0, 4.0, 1.0, 4.0, 6.0)),
        'V' to listOf(pl(0.0, 6.0, 2.0, 0.0, 4.0, 6.0)),
        'W' to listOf(pl(0.0, 6.0, 1.0, 0.0, 2.0, 4.0, 3.0, 0.0, 4.0, 6.0)),
        'X' to listOf(pl(0.0, 6.0, 4.0, 0.0), pl(0.0, 0.0, 4.0, 6.0)),
        'Y' to listOf(pl(0.0, 6.0, 2.0, 3.0, 4.0, 6.0), pl(2.0, 3.0, 2.0, 0.0)),
        'Z' to listOf(pl(0.0, 6.0, 4.0, 6.0, 0.0, 0.0, 4.0, 0.0)),
        '0' to listOf(O_, pl(0.0, 1.0, 4.0, 5.0)),
        '1' to listOf(pl(1.0, 5.0, 2.0, 6.0, 2.0, 0.0), pl(1.0, 0.0, 3.0, 0.0)),
        '2' to listOf(pl(0.0, 5.0, 1.0, 6.0, 3.0, 6.0, 4.0, 5.0, 4.0, 4.0, 0.0, 0.0, 4.0, 0.0)),
        '3' to listOf(pl(0.0, 5.0, 1.0, 6.0, 3.0, 6.0, 4.0, 5.0, 4.0, 4.0, 3.0, 3.0, 4.0, 2.0, 4.0, 1.0, 3.0, 0.0, 1.0, 0.0, 0.0, 1.0), pl(1.0, 3.0, 3.0, 3.0)),
        '4' to listOf(pl(3.0, 0.0, 3.0, 6.0, 0.0, 2.0, 4.0, 2.0)),
        '5' to listOf(pl(4.0, 6.0, 0.0, 6.0, 0.0, 3.0, 3.0, 3.0, 4.0, 2.0, 4.0, 1.0, 3.0, 0.0, 0.0, 0.0)),
        '6' to listOf(pl(4.0, 5.0, 3.0, 6.0, 1.0, 6.0, 0.0, 5.0, 0.0, 1.0, 1.0, 0.0, 3.0, 0.0, 4.0, 1.0, 4.0, 2.0, 3.0, 3.0, 0.0, 3.0)),
        '7' to listOf(pl(0.0, 6.0, 4.0, 6.0, 1.0, 0.0)),
        '8' to listOf(pl(1.0, 3.0, 0.0, 4.0, 0.0, 5.0, 1.0, 6.0, 3.0, 6.0, 4.0, 5.0, 4.0, 4.0, 3.0, 3.0, 1.0, 3.0, 0.0, 2.0, 0.0, 1.0, 1.0, 0.0, 3.0, 0.0, 4.0, 1.0, 4.0, 2.0, 3.0, 3.0)),
        '9' to listOf(pl(4.0, 3.0, 1.0, 3.0, 0.0, 4.0, 0.0, 5.0, 1.0, 6.0, 3.0, 6.0, 4.0, 5.0, 4.0, 1.0, 3.0, 0.0, 1.0, 0.0)),
        '.' to listOf(pl(2.0, 0.0, 2.0, 0.5)), ',' to listOf(pl(2.0, 0.6, 1.5, -0.8)), '-' to listOf(pl(1.0, 3.0, 3.0, 3.0)),
        '\'' to listOf(pl(2.0, 6.0, 2.0, 4.5)), '/' to listOf(pl(0.0, 0.0, 4.0, 6.0)),
        '+' to listOf(pl(2.0, 1.5, 2.0, 4.5), pl(0.5, 3.0, 3.5, 3.0)),
        '&' to listOf(pl(4.0, 0.0, 1.0, 4.0, 1.0, 5.0, 2.0, 6.0, 3.0, 5.0, 3.0, 4.0, 0.0, 2.0, 0.0, 1.0, 1.0, 0.0, 2.0, 0.0, 4.0, 2.0)),
        '♥' to listOf(pl(2.0, 0.0, 0.0, 3.0, 0.0, 5.0, 1.0, 6.0, 2.0, 5.0, 3.0, 6.0, 4.0, 5.0, 4.0, 3.0, 2.0, 0.0)),
        '∞' to listOf(pl(2.0, 3.0, 3.0, 4.0, 4.0, 3.5, 4.0, 2.5, 3.0, 2.0, 2.0, 3.0, 1.0, 4.0, 0.0, 3.5, 0.0, 2.5, 1.0, 2.0, 2.0, 3.0)),
    ) }

    /** Lays a string out as strokes in glyph units (cap height 6); unknown characters become spaces. */
    fun strokeText(str: String): Pair<List<List<P2>>, Double> {
        val strokes = mutableListOf<List<P2>>(); var x = 0.0
        for (ch in str.uppercase()) {
            FONT[ch]?.forEach { st -> strokes += st.map { p(it[0] + x, it[1]) } }
            x += if (ch == ' ') 3.5 else 5.5
        }
        return strokes to max(0.0, x - 1.5)
    }

    class Engraving(val t: DoubleArray, val where: String, val h: Double, val fit: Boolean, val len: Double)

    private fun engraveMesh(str: String, h: Double, r: Double, map: (Double, Double) -> V3): Pair<DoubleArray, Double> {
        val (strokes, width) = strokeText(str); val k = h / 6; val parts = mutableListOf<DoubleArray>()
        for (st in strokes) {
            val pts = mutableListOf<P2>()
            for (i in 0 until st.size - 1) {
                val a = st[i]; val b = st[i + 1]; val n = max(1, ceil(hypot(b[0] - a[0], b[1] - a[1]) * k / 0.25).toInt())
                for (j in 0 until n) pts += p(a[0] + (b[0] - a[0]) * j / n, a[1] + (b[1] - a[1]) * j / n)
            }
            pts += st.last()
            val P = pts.map { map((it[0] - width / 2) * k, (it[1] - 3) * k) }.toMutableList()
            if (P.size == 1) P += v(P[0][0], P[0][1], P[0][2] + r)
            parts += tube(P, List(P.size) { r }, 6)
        }
        return cat(parts) to width * k
    }

    /** Where the engraving goes for each piece. Engraving is cut after casting, so it is shown as a guide only. */
    fun engraving(s: RingSpec): Engraving? {
        val text = s.engr.trim(); if (text.isEmpty()) return null
        val rin = ringId(s.us) / 2; val glyphW = strokeText(text).second / 6
        if (s.piece == "ring" || s.piece == "bangle" || (s.piece == "signet" && s.sigStone)) {
            val bangle = s.piece == "bangle"; val r0 = if (bangle) s.bId / 2 else rin; val w = if (bangle) s.bW else s.wBot
            val maxH = max(0.6, w - 0.6); val maxL = PI * r0 * 0.9
            var h = if (s.engrH > 0) min(s.engrH, maxH) else min(1.2, maxH)
            val fit = glyphW * h <= maxL; if (!fit) h = maxL / glyphW
            val r = max(0.05, h * 0.07); val rr = r0 + r - 0.04
            val (t, len) = engraveMesh(text, h, r) { u, vv -> val a = -PI / 2 - u / r0; v(cos(a) * rr, sin(a) * rr, vv) }
            return Engraving(t, if (bangle) "inside the bangle" else "inside the band", h, fit, len)
        }
        if (s.piece == "signet") {
            val faceTop = rin + max(s.tTop, 1.6) + s.sigT * 0.75 + s.sigT * 0.25; val inW = s.sigW - 1.6; val inL = s.sigL - 1.6
            var h = if (s.engrH > 0) s.engrH else min(inL * 0.6, inW / max(0.8, glyphW))
            val fit = glyphW * h <= inW && h <= inL; if (!fit) h = min(inL, inW / glyphW)
            val r = (h * 0.05).coerceIn(0.08, 0.25); val mir = if (s.engrMirror) -1.0 else 1.0
            val (t, len) = engraveMesh(text, h, r) { u, vv -> v(mir * u, faceTop - r + 0.05, -vv) }
            return Engraving(t, if (s.engrMirror) "on the face, mirrored as a seal" else "on the face", h, fit, len)
        }
        if (s.piece == "pendant") {
            val face = shape2(s.pShape3, s.pL, s.pWd); val inW = s.pWd - 3; val maxH = (face.maxOf { it[1] } - face.minOf { it[1] }) * 0.25
            var h = if (s.engrH > 0) min(s.engrH, maxH) else min(2.5, maxH)
            val fit = glyphW * h <= inW; if (!fit) h = inW / glyphW
            val r = (h * 0.06).coerceIn(0.06, 0.2)
            val (t, len) = engraveMesh(text, h, r) { u, vv -> v(u, -s.pT + r - 0.05, vv) }
            return Engraving(t, "on the back of the plate", h, fit, len)
        }
        return null
    }

    private fun buildPiece0(s: RingSpec, metalColor: Int, gemColor: Int, meleeColor: Int): RingBuild {
        if (s.piece == "ring") return buildRing(s, metalColor, gemColor, meleeColor)
        val out = mutableListOf<Mesh>()
        var info = LayoutInfo()
        fun addStone(frame: DoubleArray): GemDims? {
            if (s.cut == "none" || s.head == "none") return null
            val d = gemDims(s.cut, s.stoneMm); val lift = stoneLift(s, d)
            val f = mul(frame, doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0, 0.0, lift, 0.0))
            head(s.head, s.cut, s.stoneMm, -lift - 0.4, s.prongD, null, s.bezelWall).forEach { out += Mesh("metal", "Head", transform(it, f), metalColor) }
            out += Mesh("gem", "Centre stone", transform(gem(s.cut, s.stoneMm), f), gemColor, 1)
            return d
        }
        when (s.piece) {
            "signet" -> {
                val rin = ringId(s.us) / 2
                // the shoulders flare: the shank's top thickness rises to carry the face
                val s2 = s.copy(wTop = s.sigL * 0.9, tTop = max(s.tTop, 1.6) + s.sigT * 0.75)
                out += Mesh("metal", "Shank", shank(s2), metalColor)
                val face = shape2(s.sigShape, s.sigL, s.sigW); val yTop = rin + s2.tTop + s.sigT * 0.25
                val ro = rin + s2.tTop; val sag = ro - sqrt(max(0.0, ro * ro - (s.sigW / 2) * (s.sigW / 2)))
                out += Mesh("metal", "Signet face", transform(slab(face, s.sigT * 0.25 + sag + 0.6, 0.4), radialFrame(PI / 2, yTop)), metalColor)
                val area = abs(face.indices.sumOf { i -> val b = face[(i + 1) % face.size]; face[i][0] * b[1] - b[0] * face[i][1] }) / 2
                if (s.sigStone && s.cut != "none") { val d = gemDims(s.cut, s.stoneMm); addStone(radialFrame(PI / 2, yTop - stoneLift(s, d) - 0.2)) }
                info = info.copy(seat = s.sigL * 0.9 * s.sigW * 0.7 * (0.6 + sag * 0.5) * 0.85, faceArea = area,
                    target = doubleArrayOf(0.0, rin * 0.3, 0.0), size = ringId(s.us) + 2 * s.sigT + 4, floorY = -rin - s.tBot - 0.5)
            }
            "bangle" -> {
                val b = s.copy(wTop = s.bW, wBot = s.bW, tTop = s.bT, tBot = s.bT)
                out += Mesh("metal", if (s.cuffGap > 0) "Cuff" else "Bangle", shank(b, 160, s.bId, s.cuffGap), metalColor)
                info = info.copy(target = doubleArrayOf(0.0, 0.0, 0.0), size = s.bId + 2 * s.bT, floorY = -s.bId / 2 - s.bT - 0.5)
            }
            "pendant" -> {
                val face = shape2(s.pShape3, s.pL, s.pWd)
                out += Mesh("metal", "Plate", slab(face, s.pT, min(0.5, s.pT * 0.35)), metalColor)
                val zTop = face.maxOf { it[1] }; val bigR = 2.1; val r = 0.55
                out += Mesh("metal", "Bail", transform(torus(bigR, r, 0.0, TAU, 32, 8), doubleArrayOf(0.0, 0.0, 1.0, 0.0, 1.0, 0.0, 1.0, 0.0, 0.0, 0.0, -s.pT / 2, zTop + bigR - r * 0.6)), metalColor)
                addStone(ID3)
                info = info.copy(target = doubleArrayOf(0.0, 0.0, 2.0), size = max(s.pL + 2 * bigR, s.pWd) + 4, floorY = -s.pT - 0.3)
            }
            "earring" -> {
                if (s.eType == "hoop") {
                    val bigR = s.hoopD / 2; val r = s.hoopT / 2; val g = 0.35
                    out += Mesh("metal", "Hoop", torus(bigR, r, PI / 2 + g, PI / 2 + TAU - g, 64, 10), metalColor)
                    val a = v(cos(PI / 2 + g) * bigR, sin(PI / 2 + g) * bigR, 0.0); val b = v(cos(PI / 2 - g) * bigR - 0.2, sin(PI / 2 - g) * bigR, 0.0)
                    out += Mesh("metal", "Post", rod(a, b, 0.4, 8, false), metalColor)
                    info = info.copy(target = doubleArrayOf(0.0, 0.0, 0.0), size = s.hoopD + 6, floorY = -bigR - r - 0.5)
                } else {
                    val d = addStone(ID3)
                    val baseY = if (d != null) -0.4 else 0.0; val rr = if (d != null) max(1.2, d.w * 0.3) else 1.5
                    out += Mesh("metal", "Base", extrude(outline("round", rr * 2, rr * 2, 20), baseY - 0.6, baseY), metalColor)
                    out += Mesh("metal", "Post", rod(v(0.0, baseY - 0.5, 0.0), v(0.0, baseY - 10.5, 0.0), 0.4, 8, false), metalColor)
                    val lift = d?.let { stoneLift(s, it) } ?: 0.0
                    info = info.copy(target = doubleArrayOf(0.0, lift / 2 - 4, 0.0), size = 16 + (d?.l ?: 0.0), floorY = baseY - 11)
                }
                info = info.copy(pair = true)
            }
        }
        return RingBuild(out, info)
    }

    // ---------- binary STL ----------
    fun stlBinary(meshes: List<Mesh>, name: String = "telchar", scale: Double = 1.0): ByteArray {
        val count = meshes.sumOf { it.t.size / 9 }
        val buf = ByteBuffer.allocate(84 + count * 50).order(ByteOrder.LITTLE_ENDIAN)
        val header = "Telchar Forge $name (mm)".toByteArray().copyOf(80)
        buf.put(header); buf.putInt(count)
        for (m in meshes) {
            val t = m.t; var i = 0
            while (i < t.size) {
                val ux = t[i + 3] - t[i]; val uy = t[i + 4] - t[i + 1]; val uz = t[i + 5] - t[i + 2]
                val vx = t[i + 6] - t[i]; val vy = t[i + 7] - t[i + 1]; val vz = t[i + 8] - t[i + 2]
                var nx = uy * vz - uz * vy; var ny = uz * vx - ux * vz; var nz = ux * vy - uy * vx
                val l = sqrt(nx * nx + ny * ny + nz * nz).takeIf { it > 0 } ?: 1.0; nx /= l; ny /= l; nz /= l
                buf.putFloat(nx.toFloat()); buf.putFloat(ny.toFloat()); buf.putFloat(nz.toFloat())
                for (k in 0 until 9) buf.putFloat((t[i + k] * scale).toFloat())
                buf.putShort(0)
                i += 9
            }
        }
        return buf.array()
    }
}
