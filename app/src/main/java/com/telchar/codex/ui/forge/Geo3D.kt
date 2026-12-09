package com.telchar.codex.ui.forge

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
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

class Mesh(val kind: String, val part: String, val t: DoubleArray, val color: Int = 0)

data class GemDims(val l: Double, val w: Double, val crown: Double, val pav: Double, val girdle: Double)

data class RingSpec(
    val us: Double, val profile: String, val wTop: Double, val wBot: Double, val tTop: Double, val tBot: Double,
    val cut: String, val stoneMm: Double, val head: String, val setH: Double, val prongD: Double,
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
    val HEADS = listOf("prong4" to "4 prong", "prong6" to "6 prong", "basket" to "Basket", "bezel" to "Bezel", "none" to "None")

    // ---------- 2D outlines ----------
    fun outline(shape: String, len: Double, wid: Double, n: Int = 32): List<P2> {
        val pts = mutableListOf<P2>(); val a = wid / 2; val b = len / 2
        when (shape) {
            "round", "circle", "oval", "cabochon" -> for (i in 0 until n) { val t = i.toDouble() / n * TAU; pts += p(a * cos(t), b * sin(t)) }
            "princess", "square" -> { pts += p(a, -b); pts += p(a, b); pts += p(-a, b); pts += p(-a, -b) }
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
    )

    fun gemDims(cut: String, len: Double): GemDims {
        val c = CUTS[cut] ?: CUTS.getValue("round"); val w = len * c[0]
        return GemDims(len, w, w * c[1], w * c[2], w * 0.015)
    }

    fun gem(cut: String, len: Double): DoubleArray {
        val c = CUTS[cut] ?: CUTS.getValue("round"); val d = gemDims(cut, len); val t = TriBuf()
        val base = ccw(outline(if (cut == "cabochon") "oval" else cut, len, d.w, if (cut == "round") 24 else 32))
        fun ring(s: Double, y: Double) = base.map { v(it[0] * s, y, it[1] * s) }
        val top = ring(1.0, d.girdle); val bot = ring(1.0, -d.girdle)
        t.band(bot, top)
        when (cut) {
            "cabochon" -> {
                var prev = top
                for (i in 1..5) { val a = i / 6.0 * PI / 2; val r = ring(cos(a), d.girdle + sin(a) * d.crown); t.band(prev, r); prev = r }
                t.fan(prev, v(0.0, d.girdle + d.crown, 0.0), true); t.fan(bot, v(0.0, -d.girdle - d.pav, 0.0))
            }
            "emerald", "princess" -> {
                val steps = if (cut == "emerald") listOf(0.9 to 0.45, 0.78 to 0.8, c[3] to 1.0) else listOf(c[3] to 1.0)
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

    fun shank(s: RingSpec, segs: Int = 96): DoubleArray {
        val rin = ringId(s.us) / 2; val prof = ccw(PROFILES3[s.profile] ?: PROFILES3.getValue("D-shape"))
        val rings = List(segs) { i ->
            val ang = PI / 2 + i.toDouble() / segs * TAU; val k = (1 - cos(ang - PI / 2)) / 2
            val w = s.wTop + (s.wBot - s.wTop) * k; val th = s.tTop + (s.tBot - s.tTop) * k; val c = cos(ang); val sn = sin(ang)
            prof.map { q -> val r = rin + q[0] * th; v(c * r, sn * r, q[1] * w) }
        }
        val t = TriBuf(); for (i in 0 until segs) t.band(rings[i], rings[(i + 1) % segs])
        return t.done()
    }

    fun autoProng(d: GemDims) = min(1.4, max(0.7, d.w * 0.13))

    // ---------- heads ----------
    fun head(kind: String, cut: String, len: Double, baseY: Double, prongD: Double): List<DoubleArray> {
        val d = gemDims(cut, len); val out = mutableListOf<DoubleArray>()
        val base = ccw(outline(if (cut == "cabochon") "oval" else cut, len, d.w, 32))
        if (kind == "bezel") {
            val inner = offset(base, 0.05); val outer = offset(base, 0.55)
            out += extrude(outer, baseY, d.girdle + max(0.35, d.crown * (if (cut == "cabochon") 0.4 else 0.3)), inner)
            out += extrude(inner, baseY, min(-d.pav - 0.1, baseY + 0.5))
        } else if (kind.startsWith("prong") || kind == "basket") {
            val n = if (kind == "prong4") 4 else 6
            val pd = if (prongD > 0) prongD else autoProng(d)
            for (c in cornerPoints(base, n, cut)) {
                val (x, z, nx, nz) = c.toList()
                val tip = v(x + nx * pd * 0.25, d.girdle + d.crown * 0.45, z + nz * pd * 0.25)
                val mid = v(x * 0.9 + nx * pd * 0.55, -d.pav * 0.35, z * 0.9 + nz * pd * 0.55)
                val foot = v(x * 0.45, baseY, z * 0.45)
                out += rod(foot, mid, pd / 2, 8, false); out += rod(mid, tip, pd / 2, 8, true)
            }
            if (kind == "basket") for ((h, s) in listOf(-d.pav * 0.3 to 0.95, -d.pav * 0.75 to 0.6)) {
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

    fun lift(s: RingSpec, d: GemDims) = if (s.head == "bezel") d.pav + 0.3 else max(d.pav + 0.4, s.setH)

    // ---------- full ring assembly ----------
    fun buildRing(s: RingSpec, metalColor: Int, gemColor: Int): List<Mesh> {
        val out = mutableListOf(Mesh("metal", "Shank", shank(s), metalColor))
        if (s.cut != "none" && s.head != "none") {
            val d = gemDims(s.cut, s.stoneMm); val lift = lift(s, d)
            val frame = radialFrame(PI / 2, ringId(s.us) / 2 + s.tTop + lift)
            head(s.head, s.cut, s.stoneMm, -lift - 0.4, s.prongD).forEach { out += Mesh("metal", "Head", transform(it, frame), metalColor) }
            out += Mesh("gem", "Centre stone", transform(gem(s.cut, s.stoneMm), frame), gemColor)
        }
        return out
    }

    // ---------- binary STL ----------
    fun stlBinary(meshes: List<Mesh>, name: String = "telchar"): ByteArray {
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
                for (k in 0 until 9) buf.putFloat(t[i + k].toFloat())
                buf.putShort(0)
                i += 9
            }
        }
        return buf.array()
    }
}
