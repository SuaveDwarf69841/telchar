package com.telchar.codex.ui.forge

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/* Forge 3D renderer: painter's-algorithm software renderer with studio metal shading. Mirrors web/render3d.js. */

data class Cam(val yaw: Double = -0.6, val pitch: Double = 0.35, val dist: Double = 60.0, val tx: Double = 0.0, val ty: Double = 2.0, val tz: Double = 0.0, val user: Boolean = false)

object Render3D {
    val PRESETS = linkedMapOf("iso" to (-0.6 to 0.35), "front" to (0.0 to 0.0), "side" to (-PI / 2 to 0.0), "top" to (0.0 to PI / 2 - 0.001))
    private val L1 = norm(0.4, 0.8, 0.45)
    private val L2 = norm(-0.6, 0.2, -0.5)
    private fun norm(x: Double, y: Double, z: Double): DoubleArray { val l = sqrt(x * x + y * y + z * z); return doubleArrayOf(x / l, y / l, z / l) }

    /** Centre the camera on the scene's bounding box and back off far enough to see all of it (until the user zooms). */
    fun fit(cam: Cam, scene: List<Mesh>): Cam {
        if (cam.user || scene.isEmpty()) return cam
        val lo = DoubleArray(3) { Double.MAX_VALUE }; val hi = DoubleArray(3) { -Double.MAX_VALUE }
        for (m in scene) { var i = 0; while (i < m.t.size) { for (k in 0 until 3) { val v = m.t[i + k]; if (v < lo[k]) lo[k] = v; if (v > hi[k]) hi[k] = v }; i += 3 } }
        val diag = sqrt((hi[0] - lo[0]).pow(2) + (hi[1] - lo[1]).pow(2) + (hi[2] - lo[2]).pow(2))
        return cam.copy(tx = (lo[0] + hi[0]) / 2, ty = (lo[1] + hi[1]) / 2, tz = (lo[2] + hi[2]) / 2, dist = max(30.0, diag * 1.9))
    }

    /** Renders the scene into the bitmap. Returns the triangle count drawn. */
    fun render(bmp: Bitmap, scene: List<Mesh>, cam: Cam, wire: Boolean, floorY: Double, light: Boolean = false): Int {
        val w = bmp.width.toFloat(); val h = bmp.height.toFloat()
        val c = android.graphics.Canvas(bmp)
        val bg = Paint().apply {
            shader = android.graphics.RadialGradient(w / 2, h * 0.42f, max(w, h) * 0.75f,
                if (light) intArrayOf(0xFFFFFFFF.toInt(), 0xFFDCE1E6.toInt()) else intArrayOf(0xFF16222C.toInt(), 0xFF05080B.toInt()), null, android.graphics.Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, 0f, w, h, bg)

        val cy = cos(cam.yaw); val sy = sin(cam.yaw); val cp = cos(cam.pitch); val sp = sin(cam.pitch)
        val back = doubleArrayOf(sy * cp, sp, cy * cp); val right = doubleArrayOf(cy, 0.0, -sy); val up = doubleArrayOf(-sy * sp, cp, -cy * sp)
        val ex = cam.tx + back[0] * cam.dist; val ey = cam.ty + back[1] * cam.dist; val ez = cam.tz + back[2] * cam.dist
        val f = min(w, h) * 1.6
        val out = FloatArray(3)
        fun proj(x: Double, y: Double, z: Double): FloatArray {
            val dx = x - ex; val dy = y - ey; val dz = z - ez
            val cz = -(dx * back[0] + dy * back[1] + dz * back[2])
            val px = dx * right[0] + dy * right[1] + dz * right[2]; val py = dx * up[0] + dy * up[1] + dz * up[2]
            val s = f / max(cz, 1.0)
            out[0] = (w / 2 + px * s).toFloat(); out[1] = (h / 2 - py * s).toFloat(); out[2] = cz.toFloat()
            return out
        }

        // floor grid
        val gp = Paint().apply { isAntiAlias = true; strokeWidth = max(1f, w / 600f) }
        var i = -30
        if (light) i = 31
        while (i <= 30) {
            gp.color = if (i % 15 == 0) 0x595FE3D6 else 0x245FE3D6
            for (k in 0..1) {
                val a = if (k == 0) proj(i.toDouble(), floorY, -30.0).copyOf() else proj(-30.0, floorY, i.toDouble()).copyOf()
                val b = if (k == 0) proj(i.toDouble(), floorY, 30.0).copyOf() else proj(30.0, floorY, i.toDouble()).copyOf()
                if (a[2] > 1 && b[2] > 1) c.drawLine(a[0], a[1], b[0], b[1], gp)
            }
            i += 3
        }

        // shade and project every triangle
        val total = scene.sumOf { it.t.size / 9 }
        val pos = FloatArray(total * 6); val col = IntArray(total * 3); val depth = FloatArray(total); val isGem = BooleanArray(total)
        var n = 0
        for (m in scene) {
            val t = m.t; val gem = m.kind == "gem" || m.kind == "marker"; val marker = m.kind == "marker"
            val br = (m.color shr 16) and 255; val bgc = (m.color shr 8) and 255; val bb = m.color and 255
            var j = 0
            while (j < t.size) {
                val ax = t[j]; val ay = t[j + 1]; val az = t[j + 2]; val bx = t[j + 3]; val by = t[j + 4]; val bz = t[j + 5]; val cx = t[j + 6]; val cyy = t[j + 7]; val cz = t[j + 8]
                var nx = (by - ay) * (cz - az) - (bz - az) * (cyy - ay); var ny = (bz - az) * (cx - ax) - (bx - ax) * (cz - az); var nz = (bx - ax) * (cyy - ay) - (by - ay) * (cx - ax)
                val nl = sqrt(nx * nx + ny * ny + nz * nz)
                if (nl == 0.0) { j += 9; continue }
                nx /= nl; ny /= nl; nz /= nl
                val vx0 = ex - (ax + bx + cx) / 3; val vy0 = ey - (ay + by + cyy) / 3; val vz0 = ez - (az + bz + cz) / 3
                val vl = sqrt(vx0 * vx0 + vy0 * vy0 + vz0 * vz0); val vx = vx0 / vl; val vy = vy0 / vl; val vz = vz0 / vl
                val facing = nx * vx + ny * vy + nz * vz
                if (!gem && facing < 0) { j += 9; continue }
                val pa = proj(ax, ay, az).copyOf(); val pb = proj(bx, by, bz).copyOf(); val pc = proj(cx, cyy, cz).copyOf()
                if (pa[2] < 1 || pb[2] < 1 || pc[2] < 1) { j += 9; continue }
                val fn = if (facing < 0) -1 else 1
                val nX = nx * fn; val nY = ny * fn; val nZ = nz * fn
                val r: Double; val g: Double; val b: Double; val alpha: Int
                if (gem) {
                    val d1 = max(0.0, nX * L1[0] + nY * L1[1] + nZ * L1[2])
                    val glint = max(0.0, reflectDot(nX, nY, nZ, vx, vy, vz, L1)).pow(24)
                    val sparkle = if (((j.toLong() * 2654435761L) and 0xFFFFFFFFL) % 7 == 0L) 0.35 else 0.0
                    // contrast pattern: facets that reflect the soft-box read bright, those that face the room read dark
                    val dn = nX * vx + nY * vy + nZ * vz; val rx = 2 * dn * nX - vx; val ry = 2 * dn * nY - vy; val rz = 2 * dn * nZ - vz
                    val box = if (ry > 0.35) 0.45 else if (ry > 0.0) 0.1 + ry else -0.12
                    val k = 0.3 + 0.45 * d1 + sparkle + box
                    // fire: pale stones throw a little spectral colour at grazing angles, like dispersion
                    val pale = min(br, min(bgc, bb)) > 170
                    val fire = if (pale && !marker) (1 - abs(dn)).pow(2) * 0.55 else 0.0
                    val hue = (atan2(rz, rx) / PI + 1) * 3 // 0..6 round the colour wheel
                    val fr = fire * 255 * hueRamp(hue); val fg = fire * 255 * hueRamp(hue + 4); val fb = fire * 255 * hueRamp(hue + 2)
                    r = br * k + 255 * glint + fr; g = bgc * k + 255 * glint + fg; b = bb * k + 255 * glint + fb; alpha = if (marker) 128 else 196
                } else {
                    val c0 = metalShade(nX, nY, nZ, vx, vy, vz, br, bgc, bb)
                    r = ((c0 shr 16) and 255).toDouble(); g = ((c0 shr 8) and 255).toDouble(); b = (c0 and 255).toDouble(); alpha = 255
                }
                val argb = (alpha shl 24) or (min(255, r.toInt()) shl 16) or (min(255, g.toInt()) shl 8) or min(255, b.toInt())
                val o = n * 6
                pos[o] = pa[0]; pos[o + 1] = pa[1]; pos[o + 2] = pb[0]; pos[o + 3] = pb[1]; pos[o + 4] = pc[0]; pos[o + 5] = pc[1]
                val vn = m.vn
                if (!gem && vn != null && vn.size == t.size) {
                    // smooth shading: light each corner with its own normal
                    for (q in 0 until 3) col[n * 3 + q] = metalShade(vn[j + q * 3], vn[j + q * 3 + 1], vn[j + q * 3 + 2], vx, vy, vz, br, bgc, bb)
                } else { col[n * 3] = argb; col[n * 3 + 1] = argb; col[n * 3 + 2] = argb }
                depth[n] = (pa[2] + pb[2] + pc[2]) / 3; isGem[n] = gem
                n++
                j += 9
            }
        }

        // painter's sort: far to near
        val order = (0 until n).sortedByDescending { depth[it] }
        val sp2 = FloatArray(n * 6); val sc = IntArray(n * 6) // older Android checks colors against vertexCount
        order.forEachIndexed { k, idx ->
            System.arraycopy(pos, idx * 6, sp2, k * 6, 6); System.arraycopy(col, idx * 3, sc, k * 3, 3)
        }
        val paint = Paint().apply { isAntiAlias = true }
        if (n > 0) c.drawVertices(android.graphics.Canvas.VertexMode.TRIANGLES, n * 6, sp2, 0, null, 0, sc, 0, null, 0, 0, paint)

        // facet edges: gems always (faint), everything in wire mode
        val edge = Paint().apply { isAntiAlias = true; strokeWidth = max(0.6f, w / 1400f); style = Paint.Style.STROKE }
        val lines = FloatArray(12)
        order.forEachIndexed { k, idx ->
            if (!wire && !isGem[idx]) return@forEachIndexed
            edge.color = if (isGem[idx]) (if (wire) 0x59FFFFFF else 0x2EFFFFFF) else 0x735FE3D6
            val o = k * 6
            lines[0] = sp2[o]; lines[1] = sp2[o + 1]; lines[2] = sp2[o + 2]; lines[3] = sp2[o + 3]
            lines[4] = sp2[o + 2]; lines[5] = sp2[o + 3]; lines[6] = sp2[o + 4]; lines[7] = sp2[o + 5]
            lines[8] = sp2[o + 4]; lines[9] = sp2[o + 5]; lines[10] = sp2[o]; lines[11] = sp2[o + 1]
            c.drawLines(lines, edge)
        }
        return n
    }

    /** Studio metal: two lights, a soft-box environment and two specular lobes. */
    private fun metalShade(nX: Double, nY: Double, nZ: Double, vx: Double, vy: Double, vz: Double, br: Int, bgc: Int, bb: Int): Int {
        val d1 = max(0.0, nX * L1[0] + nY * L1[1] + nZ * L1[2]); val d2 = max(0.0, nX * L2[0] + nY * L2[1] + nZ * L2[2])
        val dn = nX * vx + nY * vy + nZ * vz; val ry = 2 * dn * nY - vy
        val env = if (ry > 0.15) 0.95 else if (ry > -0.1) 0.35 + (ry + 0.1) * 2.4 else 0.22 + 0.1 * (1 + ry)
        val s1 = max(0.0, reflectDot(nX, nY, nZ, vx, vy, vz, L1)).pow(40)
        val s2 = max(0.0, reflectDot(nX, nY, nZ, vx, vy, vz, L2)).pow(18) * 0.5
        val k = 0.16 + 0.32 * d1 + 0.12 * d2 + 0.55 * env
        val r = br * k + 255 * (s1 + s2); val g = bgc * k + 255 * (s1 + s2); val b = bb * k + 255 * (s1 + s2)
        return (255 shl 24) or (min(255, r.toInt()) shl 16) or (min(255, g.toInt()) shl 8) or min(255, b.toInt())
    }

    /** 0..1 red channel of a hue wheel at h (0..6); shift h by 2 or 4 for blue and green. */
    private fun hueRamp(h0: Double): Double { val h = ((h0 % 6) + 6) % 6; return (abs(h - 3) - 1).coerceIn(0.0, 1.0) }

    private fun reflectDot(nx: Double, ny: Double, nz: Double, vx: Double, vy: Double, vz: Double, l: DoubleArray): Double {
        val d = nx * l[0] + ny * l[1] + nz * l[2]
        return (2 * d * nx - l[0]) * vx + (2 * d * ny - l[1]) * vy + (2 * d * nz - l[2]) * vz
    }
}

private class BitmapHolder { var bmp: Bitmap? = null; var shown: Cam? = null }

/** Interactive 3D viewport: one finger orbits, two fingers pinch to zoom. */
@Composable
fun Viewport3D(scene: List<Mesh>, cam: MutableState<Cam>, wire: Boolean, floorY: Double, modifier: Modifier = Modifier) {
    val holder = remember { BitmapHolder() }
    val density = LocalDensity.current.density
    Canvas(
        modifier.pointerInput(Unit) {
            detectTransformGestures { _, pan, zoom, _ ->
                val c = holder.shown ?: cam.value
                cam.value = c.copy(
                    user = c.user || zoom != 1f,
                    yaw = c.yaw - pan.x / density * 0.012,
                    pitch = (c.pitch + pan.y / density * 0.012).coerceIn(-1.5, 1.55),
                    dist = (c.dist / zoom).coerceIn(18.0, 320.0),
                )
            }
        },
    ) {
        // render at up to 2x density pixels for speed on large screens
        val scale = min(1f, 900f / max(1f, size.minDimension))
        val bw = max(1, (size.width * scale).toInt()); val bh = max(1, (size.height * scale).toInt())
        val b = holder.bmp?.takeIf { it.width == bw && it.height == bh } ?: Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888).also { holder.bmp = it }
        val shown = Render3D.fit(cam.value, scene); holder.shown = shown
        Render3D.render(b, scene, shown, wire, floorY)
        drawImage(
            b.asImageBitmap(),
            dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt()),
            filterQuality = androidx.compose.ui.graphics.FilterQuality.Low,
        )
    }
}
