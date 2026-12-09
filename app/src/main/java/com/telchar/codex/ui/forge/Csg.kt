package com.telchar.codex.ui.forge

import kotlin.math.abs
import kotlin.math.sqrt

/* Forge Studio booleans: BSP-tree constructive solid geometry on triangle soups (after Evan Wallace's csg.js).
   Inputs are closed, outward-facing meshes (9 numbers per triangle). Output is triangulated the same way. */

object Csg {
    private const val EPS = 1e-5

    private class Vx(val x: Double, val y: Double, val z: Double) {
        fun lerp(o: Vx, t: Double) = Vx(x + (o.x - x) * t, y + (o.y - y) * t, z + (o.z - z) * t)
    }

    private class Plane(var nx: Double, var ny: Double, var nz: Double, var w: Double) {
        fun flip() { nx = -nx; ny = -ny; nz = -nz; w = -w }
        fun copy() = Plane(nx, ny, nz, w)
        fun dist(v: Vx) = nx * v.x + ny * v.y + nz * v.z - w

        companion object {
            fun of(a: Vx, b: Vx, c: Vx): Plane? {
                val ux = b.x - a.x; val uy = b.y - a.y; val uz = b.z - a.z
                val vx = c.x - a.x; val vy = c.y - a.y; val vz = c.z - a.z
                var nx = uy * vz - uz * vy; var ny = uz * vx - ux * vz; var nz = ux * vy - uy * vx
                val l = sqrt(nx * nx + ny * ny + nz * nz)
                if (l < 1e-12) return null
                nx /= l; ny /= l; nz /= l
                return Plane(nx, ny, nz, nx * a.x + ny * a.y + nz * a.z)
            }
        }
    }

    private class Poly(val v: List<Vx>, val plane: Plane) {
        fun flipped() = Poly(v.reversed(), plane.copy().also { it.flip() })
    }

    private const val COPLANAR = 0; private const val FRONT = 1; private const val BACK = 2; private const val SPANNING = 3

    private fun split(pl: Plane, p: Poly, cf: MutableList<Poly>, cb: MutableList<Poly>, f: MutableList<Poly>, b: MutableList<Poly>) {
        var type = 0
        val types = IntArray(p.v.size)
        for (i in p.v.indices) {
            val t = pl.dist(p.v[i])
            val ty = if (t < -EPS) BACK else if (t > EPS) FRONT else COPLANAR
            type = type or ty; types[i] = ty
        }
        when (type) {
            COPLANAR -> if (pl.nx * p.plane.nx + pl.ny * p.plane.ny + pl.nz * p.plane.nz > 0) cf += p else cb += p
            FRONT -> f += p
            BACK -> b += p
            else -> {
                val fv = ArrayList<Vx>(); val bv = ArrayList<Vx>()
                val n = p.v.size
                for (i in 0 until n) {
                    val j = (i + 1) % n; val ti = types[i]; val tj = types[j]; val vi = p.v[i]; val vj = p.v[j]
                    if (ti != BACK) fv += vi
                    if (ti != FRONT) bv += vi
                    if ((ti or tj) == SPANNING) {
                        val di = pl.dist(vi); val dj = pl.dist(vj)
                        val t = di / (di - dj)
                        val m = vi.lerp(vj, t); fv += m; bv += m
                    }
                }
                if (fv.size >= 3) f += Poly(fv, p.plane)
                if (bv.size >= 3) b += Poly(bv, p.plane)
            }
        }
    }

    private class Node {
        var plane: Plane? = null
        var front: Node? = null
        var back: Node? = null
        val polys = ArrayList<Poly>()

        fun invert() {
            for (i in polys.indices) polys[i] = polys[i].flipped()
            plane?.flip(); front?.invert(); back?.invert()
            val t = front; front = back; back = t
        }

        fun clip(list: List<Poly>): List<Poly> {
            val pl = plane ?: return ArrayList(list)
            val f = ArrayList<Poly>(); val b = ArrayList<Poly>()
            for (p in list) split(pl, p, f, b, f, b)
            val ff = front?.clip(f) ?: f
            val bb = back?.clip(b) ?: emptyList()
            return ff + bb
        }

        fun clipTo(o: Node) {
            val c = o.clip(polys); polys.clear(); polys.addAll(c)
            front?.clipTo(o); back?.clipTo(o)
        }

        fun all(out: MutableList<Poly> = ArrayList()): MutableList<Poly> {
            out.addAll(polys); front?.all(out); back?.all(out); return out
        }

        fun build(list: List<Poly>) {
            if (list.isEmpty()) return
            val pl = plane ?: list[0].plane.copy().also { plane = it }
            val f = ArrayList<Poly>(); val b = ArrayList<Poly>()
            for (p in list) split(pl, p, polys, polys, f, b)
            if (f.isNotEmpty()) (front ?: Node().also { front = it }).build(f)
            if (b.isNotEmpty()) (back ?: Node().also { back = it }).build(b)
        }
    }

    private fun polys(t: DoubleArray): List<Poly> {
        val out = ArrayList<Poly>(t.size / 9); var i = 0
        while (i < t.size) {
            val a = Vx(t[i], t[i + 1], t[i + 2]); val b = Vx(t[i + 3], t[i + 4], t[i + 5]); val c = Vx(t[i + 6], t[i + 7], t[i + 8])
            Plane.of(a, b, c)?.let { out += Poly(listOf(a, b, c), it) }
            i += 9
        }
        return out
    }

    private fun tris(list: List<Poly>): DoubleArray {
        var n = 0; for (p in list) n += p.v.size - 2
        val out = DoubleArray(n * 9); var o = 0
        for (p in list) {
            val a = p.v[0]
            for (k in 1 until p.v.size - 1) {
                val b = p.v[k]; val c = p.v[k + 1]
                out[o++] = a.x; out[o++] = a.y; out[o++] = a.z; out[o++] = b.x; out[o++] = b.y; out[o++] = b.z; out[o++] = c.x; out[o++] = c.y; out[o++] = c.z
            }
        }
        return out
    }

    private fun bbox(t: DoubleArray): DoubleArray {
        val r = doubleArrayOf(Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE)
        var i = 0
        while (i < t.size) { for (k in 0 until 3) { val v = t[i + k]; if (v < r[k]) r[k] = v; if (v > r[k + 3]) r[k + 3] = v }; i += 3 }
        return r
    }

    private fun overlaps(a: DoubleArray, b: DoubleArray) = (0 until 3).all { a[it] <= b[it + 3] + EPS && b[it] <= a[it + 3] + EPS }

    fun union(a: DoubleArray, b: DoubleArray): DoubleArray {
        if (!overlaps(bbox(a), bbox(b))) return a + b
        val na = Node().apply { build(polys(a)) }; val nb = Node().apply { build(polys(b)) }
        na.clipTo(nb); nb.clipTo(na); nb.invert(); nb.clipTo(na); nb.invert()
        na.build(nb.all())
        return tris(na.all())
    }

    fun subtract(a: DoubleArray, b: DoubleArray): DoubleArray {
        if (!overlaps(bbox(a), bbox(b))) return a.copyOf()
        val na = Node().apply { build(polys(a)) }; val nb = Node().apply { build(polys(b)) }
        na.invert(); na.clipTo(nb); nb.clipTo(na); nb.invert(); nb.clipTo(na); nb.invert()
        na.build(nb.all()); na.invert()
        return tris(na.all())
    }

    fun intersect(a: DoubleArray, b: DoubleArray): DoubleArray {
        if (!overlaps(bbox(a), bbox(b))) return DoubleArray(0)
        val na = Node().apply { build(polys(a)) }; val nb = Node().apply { build(polys(b)) }
        na.invert(); nb.clipTo(na); nb.invert(); na.clipTo(nb); nb.clipTo(na)
        na.build(nb.all()); na.invert()
        return tris(na.all())
    }

    /** Runs heavy work on a thread with a deep stack: BSP recursion on big meshes overflows the default one. */
    fun <T> deep(block: () -> T): T {
        var out: Result<T>? = null
        val th = Thread(null, { out = runCatching(block) }, "forge-csg", 256L * 1024 * 1024)
        th.start(); th.join()
        return out!!.getOrThrow()
    }

    @Suppress("unused")
    private fun near(a: Double, b: Double) = abs(a - b) < EPS
}
