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

        /** Appends the parts of list that lie outside this solid to out. */
        fun clip(list: List<Poly>, out: MutableList<Poly>) {
            val pl = plane ?: run { out.addAll(list); return }
            val f = ArrayList<Poly>(); val b = ArrayList<Poly>()
            for (p in list) split(pl, p, f, b, f, b)
            val fr = front; if (fr != null) fr.clip(f, out) else out.addAll(f)
            back?.clip(b, out)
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

    private fun Node.clipAll(list: List<Poly>): List<Poly> { val out = ArrayList<Poly>(list.size); clip(list, out); return out }
    private fun flip(list: List<Poly>) = list.map { it.flipped() }

    /** A tree over a whole closed mesh, built from a shuffled order so tubes and arrays don't make it lopsided. */
    private fun tree(list: List<Poly>): Node {
        val shuffled = list.shuffled(java.util.Random(7)); val n = Node(); n.build(shuffled); return n
    }

    private fun polyBox(p: Poly): DoubleArray {
        val r = doubleArrayOf(Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE)
        for (v in p.v) { if (v.x < r[0]) r[0] = v.x; if (v.y < r[1]) r[1] = v.y; if (v.z < r[2]) r[2] = v.z; if (v.x > r[3]) r[3] = v.x; if (v.y > r[4]) r[4] = v.y; if (v.z > r[5]) r[5] = v.z }
        return r
    }

    /** Splits polygons into those touching the box (which need clipping) and those clear of it (which cannot change). */
    private fun partition(list: List<Poly>, box: DoubleArray): Pair<List<Poly>, List<Poly>> {
        val inside = ArrayList<Poly>(); val outside = ArrayList<Poly>()
        for (p in list) if (overlaps(polyBox(p), box)) inside += p else outside += p
        return inside to outside
    }

    private fun common(a: DoubleArray, b: DoubleArray) = doubleArrayOf(
        maxOf(a[0], b[0]) - 1e-3, maxOf(a[1], b[1]) - 1e-3, maxOf(a[2], b[2]) - 1e-3, minOf(a[3], b[3]) + 1e-3, minOf(a[4], b[4]) + 1e-3, minOf(a[5], b[5]) + 1e-3,
    )

    fun union(a: DoubleArray, b: DoubleArray): DoubleArray {
        overlappingShells(b)?.let { parts -> var t = a; for (p in batches(parts)) t = unionOne(t, p); return t }
        return unionOne(a, b)
    }

    private fun unionOne(a: DoubleArray, b: DoubleArray): DoubleArray {
        val ba = bbox(a); val bb = bbox(b); if (!overlaps(ba, bb)) return a + b
        val pa = polys(a); val pb = polys(b); val box = common(ba, bb)
        val (aIn, aOut) = partition(pa, box); val (bIn, bOut) = partition(pb, box)
        val ta = tree(pa); val tb = tree(pb)
        val a1 = tb.clipAll(aIn)
        val b1 = flip(ta.clipAll(flip(ta.clipAll(bIn))))
        return tris(aOut + a1 + bOut + b1)
    }

    /** Splits a triangle soup into its connected closed pieces (by shared welded vertices). */
    fun shells(t: DoubleArray): List<DoubleArray> {
        // triangles join a shell through shared edges, not shared points: two wires that merely touch at an
        // end (letter strokes, filigree) stay separate solids
        val ix = Indexed.of(t); val nt = ix.f.size / 3; if (nt == 0) return emptyList()
        val par = IntArray(nt) { it }
        fun find(x: Int): Int { var r = x; while (par[r] != r) { par[r] = par[par[r]]; r = par[r] }; return r }
        val firstTri = HashMap<Long, Int>(nt * 2)
        for (i in 0 until nt) for (k in 0 until 3) {
            val a = ix.f[i * 3 + k]; val b = ix.f[i * 3 + (k + 1) % 3]; if (a == b) continue
            val key = if (a < b) (a.toLong() shl 32) or b.toLong() else (b.toLong() shl 32) or a.toLong()
            val j = firstTri[key]
            if (j == null) firstTri[key] = i else { val ra = find(i); val rb = find(j); if (ra != rb) par[rb] = ra }
        }
        val groups = LinkedHashMap<Int, ArrayList<Int>>()
        for (i in 0 until nt) groups.getOrPut(find(i)) { ArrayList() } += i
        if (groups.size == 1) return listOf(t)
        return groups.values.map { tris -> DoubleArray(tris.size * 9).also { o -> tris.forEachIndexed { k, i -> System.arraycopy(t, i * 9, o, k * 9, 9) } } }
    }

    /** Pieces of [b] whose boxes overlap each other break a single BSP pass, so arrays of cutters go one at a time. */
    private fun overlappingShells(b: DoubleArray): List<DoubleArray>? {
        val sh = shells(b); if (sh.size < 2 || sh.size > 4000) return null
        val boxes = sh.map { bbox(it) }
        for (i in boxes.indices) for (j in i + 1 until boxes.size) if (overlaps(boxes[i], boxes[j])) return sh
        return null
    }

    /** Packs shells into batches whose members don't touch each other, so each batch can go through in one pass. */
    private fun batches(parts: List<DoubleArray>): List<DoubleArray> {
        val out = ArrayList<Pair<ArrayList<DoubleArray>, ArrayList<DoubleArray>>>() // (meshes, their boxes)
        for (p in parts.sortedByDescending { it.size }) {
            val bx = bbox(p)
            val home = out.firstOrNull { (_, boxes) -> boxes.none { overlaps(it, bx) } }
            if (home != null) { home.first += p; home.second += bx } else out += arrayListOf(p) to arrayListOf(bx)
        }
        return out.map { (ms, _) -> if (ms.size == 1) ms[0] else DoubleArray(ms.sumOf { it.size }).also { o -> var k = 0; ms.forEach { m -> System.arraycopy(m, 0, o, k, m.size); k += m.size } } }
    }

    fun subtract(a: DoubleArray, b: DoubleArray): DoubleArray {
        overlappingShells(b)?.let { parts -> var t = a; for (p in batches(parts)) t = subtractOne(t, p); return t }
        return subtractOne(a, b)
    }

    private fun subtractOne(a: DoubleArray, b: DoubleArray): DoubleArray {
        val ba = bbox(a); val bb = bbox(b); if (!overlaps(ba, bb)) return a.copyOf()
        val pa = polys(a); val pb = polys(b); val box = common(ba, bb)
        val (aIn, aOut) = partition(pa, box); val (bIn, _) = partition(pb, box)
        val tai = tree(flip(pa)); val tb = tree(pb)
        val a1 = flip(tb.clipAll(flip(aIn)))
        val b3 = tai.clipAll(flip(tai.clipAll(bIn)))
        return tris(aOut + a1 + b3)
    }

    fun intersect(a: DoubleArray, b: DoubleArray): DoubleArray {
        val ba = bbox(a); val bb = bbox(b); if (!overlaps(ba, bb)) return DoubleArray(0)
        val pa = polys(a); val pb = polys(b); val box = common(ba, bb)
        val (aIn, _) = partition(pa, box); val (bIn, _) = partition(pb, box)
        val tai = tree(flip(pa)); val tbi = tree(flip(pb))
        val b1 = tai.clipAll(bIn)
        val a1 = tbi.clipAll(flip(aIn))
        val b3 = tai.clipAll(flip(b1))
        return tris(flip(a1 + b3))
    }

    /** Runs heavy work on a thread with a deep stack: BSP recursion on big meshes overflows the default one. */
    fun <T> deep(block: () -> T): T {
        var out: Result<T>? = null
        val th = Thread(null, { out = runCatching(block) }, "forge-csg", 64L * 1024 * 1024)
        th.start(); th.join()
        return out!!.getOrThrow()
    }

    @Suppress("unused")
    private fun near(a: Double, b: Double) = abs(a - b) < EPS
}
