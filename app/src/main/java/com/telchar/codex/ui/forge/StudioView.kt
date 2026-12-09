package com.telchar.codex.ui.forge

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.IntSize
import com.telchar.codex.ui.theme.Forge
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/* Forge Studio viewport and sketch pad. */

/** Camera basis shared by rendering, picking and dragging. Mirrors Render3D's projection. */
class CamBasis(cam: Cam, val w: Float, val h: Float) {
    private val cy = cos(cam.yaw); private val sy = sin(cam.yaw); private val cp = cos(cam.pitch); private val sp = sin(cam.pitch)
    val back = doubleArrayOf(sy * cp, sp, cy * cp)
    val right = doubleArrayOf(cy, 0.0, -sy)
    val up = doubleArrayOf(-sy * sp, cp, -cy * sp)
    val eye = doubleArrayOf(cam.tx + back[0] * cam.dist, cam.ty + back[1] * cam.dist, cam.tz + back[2] * cam.dist)
    val f = min(w, h) * 1.6
    val dist = cam.dist

    /** Screen position and depth of a world point, or null behind the eye. */
    fun proj(x: Double, y: Double, z: Double): FloatArray? {
        val dx = x - eye[0]; val dy = y - eye[1]; val dz = z - eye[2]
        val cz = -(dx * back[0] + dy * back[1] + dz * back[2]); if (cz < 1) return null
        val px = dx * right[0] + dy * right[1] + dz * right[2]; val py = dx * up[0] + dy * up[1] + dz * up[2]
        val s = f / cz
        return floatArrayOf((w / 2 + px * s).toFloat(), (h / 2 - py * s).toFloat(), cz.toFloat())
    }

    /** Ray through a screen point: origin is the eye, direction normalised. */
    fun ray(sx: Float, sy2: Float): DoubleArray {
        val px = (sx - w / 2) / f; val py = -(sy2 - h / 2) / f
        var dx = -back[0] + right[0] * px + up[0] * py; var dy = -back[1] + right[1] * px + up[1] * py; var dz = -back[2] + right[2] * px + up[2] * py
        val l = sqrt(dx * dx + dy * dy + dz * dz); dx /= l; dy /= l; dz /= l
        return doubleArrayOf(eye[0], eye[1], eye[2], dx, dy, dz)
    }

    /** World units per screen pixel at the orbit target. */
    val perPx get() = dist / f
}

private class VpHolder { var bmp: Bitmap? = null; var size = IntSize(1, 1) }

/**
 * The studio viewport. One finger: orbit, or edit the selection in move / rotate / scale modes.
 * Two fingers: pinch to zoom and drag to pan. A tap selects, or places a gem in gem mode.
 */
@Composable
fun StudioViewport(
    meshes: List<Mesh>,
    overlay: List<Seg>,
    labels: List<Pair<DoubleArray, String>>,
    cam: Cam,
    wire: Boolean,
    onCam: (Cam) -> Unit,
    onDragStart: (x: Float, y: Float, basis: CamBasis) -> Unit,
    onDrag: (dx: Float, dy: Float, basis: CamBasis) -> Boolean,
    onDragEnd: () -> Unit,
    onTap: (ray: DoubleArray) -> Unit,
    modifier: Modifier = Modifier,
) {
    val holder = remember { VpHolder() }
    val camNow = rememberUpdatedState(cam)
    val dragFn = rememberUpdatedState(onDrag)
    val startFn = rememberUpdatedState(onDragStart)
    val endFn = rememberUpdatedState(onDragEnd)
    val tapFn = rememberUpdatedState(onTap)
    val camFn = rememberUpdatedState(onCam)
    Canvas(
        modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var travel = 0f; var multi = false; var editing = false; var started = false
                while (true) {
                    val ev = awaitPointerEvent()
                    val pressed = ev.changes.filter { it.pressed }
                    if (pressed.isEmpty()) break
                    val c = camNow.value
                    if (pressed.size >= 2) {
                        multi = true
                        val zoom = ev.calculateZoom(); val pan = ev.calculatePan()
                        val b = CamBasis(c, size.width.toFloat(), size.height.toFloat()); val k = b.perPx
                        camFn.value(c.copy(
                            dist = (c.dist / zoom).coerceIn(4.0, 400.0), user = true,
                            tx = c.tx - (b.right[0] * pan.x - b.up[0] * pan.y) * k,
                            ty = c.ty - (b.right[1] * pan.x - b.up[1] * pan.y) * k,
                            tz = c.tz - (b.right[2] * pan.x - b.up[2] * pan.y) * k,
                        ))
                    } else if (!multi) {
                        val d = pressed[0].positionChange()
                        travel += abs(d.x) + abs(d.y)
                        if (travel > 12f) {
                            val b = CamBasis(c, size.width.toFloat(), size.height.toFloat())
                            if (!started) { started = true; startFn.value(down.position.x, down.position.y, b) }
                            val used = dragFn.value(d.x, d.y, b)
                            if (used) editing = true
                            else camFn.value(c.copy(yaw = c.yaw - d.x * 0.008, pitch = (c.pitch + d.y * 0.008).coerceIn(-1.55, 1.55), user = true))
                        }
                    }
                    ev.changes.forEach { it.consume() }
                }
                if (editing) endFn.value()
                if (!multi && travel <= 12f) {
                    val b = CamBasis(camNow.value, size.width.toFloat(), size.height.toFloat())
                    tapFn.value(b.ray(down.position.x, down.position.y))
                }
            }
        },
    ) {
        val scale = min(1f, 900f / max(1f, size.minDimension))
        val bw = max(1, (size.width * scale).toInt()); val bh = max(1, (size.height * scale).toInt())
        val b = holder.bmp?.takeIf { it.width == bw && it.height == bh } ?: Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888).also { holder.bmp = it }
        Render3D.render(b, meshes, cam, wire, 0.0)
        // overlay: selection box, gizmo, guides
        val basis = CamBasis(cam, bw.toFloat(), bh.toFloat())
        val c = android.graphics.Canvas(b)
        val p = Paint().apply { isAntiAlias = true; strokeWidth = max(1.5f, bw / 360f); style = Paint.Style.STROKE }
        for (sg in overlay) {
            val a = basis.proj(sg.a[0], sg.a[1], sg.a[2]) ?: continue; val e = basis.proj(sg.a[3], sg.a[4], sg.a[5]) ?: continue
            p.color = sg.color; c.drawLine(a[0], a[1], e[0], e[1], p)
        }
        val tp = Paint().apply { isAntiAlias = true; color = 0xFFFF9A3D.toInt(); textSize = max(18f, bw / 34f); typeface = android.graphics.Typeface.MONOSPACE }
        for ((at, text) in labels) { val q = basis.proj(at[0], at[1], at[2]) ?: continue; c.drawText(text, q[0] + 6, q[1] - 6, tp) }
        drawImage(b.asImageBitmap(), dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = androidx.compose.ui.graphics.FilterQuality.Low)
    }
}

/**
 * A 2D sketch pad in millimetres for drawing profiles and rails. Tap to add a point, drag a point to move it.
 * axis: draws the revolve axis at x = 0. closed: shows the curve as a loop.
 */
@Composable
fun SketchPad(
    pts: List<Pair<Double, Double>>,
    rangeMm: Double,
    snap: Double,
    closed: Boolean,
    axis: Boolean,
    onChange: (List<Pair<Double, Double>>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cur = rememberUpdatedState(pts)
    val change = rememberUpdatedState(onChange)
    val range = rememberUpdatedState(rangeMm)
    val snapS = rememberUpdatedState(snap)
    Canvas(
        modifier.pointerInput(Unit) {
            fun toMm(o: Offset): Pair<Double, Double> {
                val s = min(size.width, size.height) / (2 * range.value)
                var x = (o.x - size.width / 2) / s; var y = -(o.y - size.height / 2) / s
                val sn = snapS.value; if (sn > 0) { x = (x / sn).roundToInt() * sn; y = (y / sn).roundToInt() * sn }
                return x to y
            }
            fun toPx(q: Pair<Double, Double>): Offset { val s = min(size.width, size.height) / (2 * range.value); return Offset((size.width / 2 + q.first * s).toFloat(), (size.height / 2 - q.second * s).toFloat()) }
            awaitEachGesture {
                val down = awaitFirstDown()
                val list = cur.value
                val hit = list.indices.minByOrNull { (toPx(list[it]) - down.position).getDistance() }?.takeIf { (toPx(list[it]) - down.position).getDistance() < 48f }
                var moved = false
                while (true) {
                    val ev = awaitPointerEvent(); val ch = ev.changes.firstOrNull() ?: break
                    if (!ch.pressed) break
                    if (hit != null && (ch.position - down.position).getDistance() > 6f) {
                        moved = true
                        change.value(cur.value.toMutableList().also { if (hit < it.size) it[hit] = toMm(ch.position) })
                    }
                    ch.consume()
                }
                if (!moved && hit == null) {
                    // insert into the nearest segment when tapping close to the curve, else append
                    val q = toMm(down.position); val l = cur.value
                    var best = -1; var bd = 40f
                    for (i in 0 until l.size - 1) {
                        val a = toPx(l[i]); val b = toPx(l[i + 1]); val d = segDist(down.position, a, b)
                        if (d < bd) { bd = d; best = i }
                    }
                    change.value(if (best >= 0) l.toMutableList().also { it.add(best + 1, q) } else l + q)
                }
            }
        },
    ) {
        val s = size.minDimension / (2 * rangeMm).toFloat()
        val cx = size.width / 2; val cy = size.height / 2
        // grid every mm, stronger every 5
        val step = if (rangeMm > 25) 5.0 else 1.0
        var g = -floor(rangeMm / step) * step
        while (g <= rangeMm) {
            val major = (g / 5.0).roundToInt() * 5.0 == g
            val col = if (g == 0.0) Forge.Mithril.copy(alpha = 0.5f) else if (major) Forge.LineHi else Forge.Line.copy(alpha = 0.6f)
            val x = cx + (g * s).toFloat(); val y = cy - (g * s).toFloat()
            drawLine(col, Offset(x, 0f), Offset(x, size.height), 1f)
            drawLine(col, Offset(0f, y), Offset(size.width, y), 1f)
            g += step
        }
        if (axis) drawLine(Forge.Ember.copy(alpha = 0.7f), Offset(cx, 0f), Offset(cx, size.height), 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)))
        fun px(q: DoubleArray) = Offset(cx + (q[0] * s).toFloat(), cy - (q[1] * s).toFloat())
        val raw = pts.map { doubleArrayOf(it.first, it.second) }
        if (raw.size >= 2) {
            val path = Path(); val sm = Studio.spline(raw, closed && raw.size >= 3, 10)
            sm.forEachIndexed { i, q -> val o = px(q); if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y) }
            if (closed && raw.size >= 3) path.close()
            drawPath(path, Forge.Ember, style = Stroke(3f))
            // control polygon
            for (i in 0 until raw.size - 1) drawLine(Forge.Muted.copy(alpha = 0.5f), px(raw[i]), px(raw[i + 1]), 1f)
        }
        raw.forEachIndexed { i, q -> drawCircle(if (i == 0) Forge.Mithril else Forge.Ember, 9f, px(q)); drawCircle(Forge.Void, 4f, px(q)) }
        // scale bar label is drawn by the caller
        drawRect(Color.Transparent)
    }
}

private fun segDist(p: Offset, a: Offset, b: Offset): Float {
    val abx = b.x - a.x; val aby = b.y - a.y; val l2 = abx * abx + aby * aby
    val t = if (l2 == 0f) 0f else (((p.x - a.x) * abx + (p.y - a.y) * aby) / l2).coerceIn(0f, 1f)
    return hypot(p.x - (a.x + abx * t), p.y - (a.y + aby * t))
}
