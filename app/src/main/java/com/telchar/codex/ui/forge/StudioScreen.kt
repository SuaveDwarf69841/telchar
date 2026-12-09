package com.telchar.codex.ui.forge

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.telchar.codex.ui.components.Bullet
import com.telchar.codex.ui.components.Eyebrow
import com.telchar.codex.ui.components.Header
import com.telchar.codex.ui.components.Plate
import com.telchar.codex.ui.components.ScreenBox
import com.telchar.codex.ui.components.SmallPlate
import com.telchar.codex.ui.theme.Forge
import com.telchar.codex.ui.theme.Mono
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/* Forge Studio screen: free-form jewellery CAD. */

class StudioStore(context: Context) {
    private val file = File(context.filesDir, "studio_scene.json")
    private val lib = File(context.filesDir, "studio_library.json")
    fun load(): Scene = runCatching { Studio.fromJson(JSONObject(file.readText())) }.getOrNull() ?: Studio.template("solitaire")
    fun save(s: Scene) { runCatching { file.writeText(Studio.toJson(s).toString()) } }
    fun library(): List<Pair<String, JSONObject>> = runCatching {
        val o = JSONObject(lib.readText()); val a = o.getJSONArray("items")
        List(a.length()) { i -> val it = a.getJSONObject(i); it.getString("name") to it.getJSONObject("scene") }
    }.getOrDefault(emptyList())
    fun writeLibrary(items: List<Pair<String, JSONObject>>) {
        val a = org.json.JSONArray(); items.forEach { (n, s) -> a.put(JSONObject().put("name", n).put("scene", s)) }
        runCatching { lib.writeText(JSONObject().put("items", a).toString()) }
    }
}

private fun argb(hex: String): Int = (0xFF shl 24) or hex.removePrefix("#").toInt(16)
private fun mix(c: Int, d: Int, k: Float): Int {
    fun ch(x: Int, s: Int) = (x shr s) and 255
    fun m(s: Int) = (ch(c, s) * (1 - k) + ch(d, s) * k).roundToInt().coerceIn(0, 255)
    return (0xFF shl 24) or (m(16) shl 16) or (m(8) shl 8) or m(0)
}
private fun f2(x: Double) = "%.2f".format(x)
private fun f1(x: Double) = "%.1f".format(x)

/** Bench notes shown with each kind: how the CAD part maps to real work at the bench. */
private val NOTES = mapOf(
    "shank" to "A ring shank is the band itself. Keep the base at least 1.3 mm thick in silver and 1.2 mm in gold so it doesn't bend out of round. Taper the width toward the base for comfort.",
    "gem" to "Gems are modelled girdle-centred with the table facing up. A real stone needs a seat about 0.05 mm bigger than its girdle; use a seat cutter for that, then Boolean subtract it from the metal.",
    "prong" to "Prongs are usually 0.15 × stone diameter, with a minimum of 0.7 mm for castings. Leave about 0.5 mm above the girdle to fold over the crown.",
    "bezel" to "A bezel wall of 0.4 to 0.6 mm burnishes well. Its height should cover the girdle and about a third of the crown so the stone is held but not drowned.",
    "gallery" to "A gallery rail ties the prongs together under the stone, adds strength and lets light and cleaning fluid through.",
    "cutter" to "Seat cutters are the CAD version of a setting bur. Place them where stones go, then select the metal and use Cut all cutters. They never count toward weight or export.",
    "twist" to "Twisted wire is made at the bench by twisting two or more annealed round wires in a vice and a hand drill. Pitch controls how tight the twist is.",
    "scroll" to "Filigree scrolls are bent from flattened, twisted fine silver wire with round-nose pliers, then sweat-soldered with powdered solder.",
    "rope" to "A rope border frames filigree and hides the joint between the panel and the back plate.",
    "beadwire" to "Beaded wire is drawn through a beading tool. In CAD the beads must overlap slightly so the casting stays one piece.",
    "text" to "Lettering is built from rounded strokes. Subtract it from a surface to engrave, or union it to make raised lettering. Keep strokes 0.25 mm or more for casting.",
    "bead" to "Granules and beads in filigree and granulation work are about 0.3 to 1.0 mm. Make sure each bead touches the surface it sits on.",
    "jumpring" to "Jump rings are measured by inside diameter and wire gauge. For pendants, use at least 0.8 mm wire.",
    "bail" to "A bail must pass the chain's clasp: allow at least 3 mm inside for fine chains and 4 mm or more for heavier chains.",
    "revolve" to "Revolve spins your sketched profile round the vertical axis: domes, cups, beads, collets and bezel settings all start this way.",
    "extrude" to "Extrude lifts a closed outline into a plate, like sawing a shape from sheet. Add a bevel for a softened top edge.",
    "wire" to "Wire on path bends round wire along your curve, the same way you would shape wire with pliers to a drawing.",
    "sweepring" to "Ring from profile sweeps the cross-section you draw all round the finger: x is across the finger, y is outward. The flat bottom edge sits on the finger.",
    "loft" to "Loft blends one closed outline into another up its height: square base to round top, cushion to oval, with twist and a belly. Great for settings, collets and charms.",
    "railsweep" to "Rail sweep runs a tapering oval section along your rail: tendrils, vines and freeform wire work.",
    "plate" to "Plates are the starting point for pendants, signet faces and back plates. 0.8 mm is the usual minimum for a pierced plate.",
    "heart" to "A domed heart is die-struck or dapped at the bench. Here the dome is part of the solid, so its weight is exact.",
    "leaf" to "Leaves are chased and repoussé at the bench. Veins here are raised wires you can keep or subtract for an engraved look.",
)

private val MOD_NOTES = mapOf(
    "array" to "Copies the object in a straight line: count, spacing along the axis, and a rise on the next axis.",
    "polar" to "Copies round an axis: halos, flower petals, prong sets, gallery holes.",
    "mirror" to "Adds a mirrored copy across the chosen axis at the offset.",
    "twist" to "Twists the object along an axis, like twisting square wire.",
    "taper" to "Scales the far end of the object, for tapering shanks and tendrils.",
    "bend" to "Wraps the X axis round a ring of the given radius: model a flat band, then bend it to size.",
    "subdiv" to "Smooths a blocky shape by splitting every face into four and relaxing it. Use before Hammer for a fine texture.",
    "smooth" to "Relaxes the surface without shrinking it much (Taubin smoothing).",
    "hammer" to "Planishing-hammer texture. Needs a fine mesh: subdivide first.",
    "texture" to "Engine-turned surface: Pattern 0 is flutes, 1 knurl, 2 Florentine cross-hatch, 3 bark. Subdivide first so the pattern has vertices to move.",
    "inflate" to "Pushes every point outward (or inward if negative) along the surface normal.",
    "alongpath" to "Repeats the object along the curve set below, each copy turned to follow it: beads, links or stones on a line.",
    "flow" to "Bends the whole object along the curve, like Rhino's Flow: local X runs along the curve and Z is the sideways offset. Use it for wavy bands and lettering on a curve.",
    "solidify" to "Hollows the solid with an inner wall, to save metal in big castings. Add a vent hole with a Boolean.",
)

/** Opens The Forge in Studio mode with a lesson ready, from anywhere in the app (for example a Codex technique). */
fun openStudioLesson(context: Context, lesson: Int) {
    val forge = context.getSharedPreferences("telchar_forge", Context.MODE_PRIVATE)
    val cur = runCatching { JSONObject(forge.getString("current", "{}") ?: "{}") }.getOrDefault(JSONObject())
    forge.edit().putString("current", cur.put("mode", "studio").toString()).apply()
    context.getSharedPreferences("telchar_studio", Context.MODE_PRIVATE).edit().putInt("pendingLesson", lesson).apply()
}

/** Which Studio lesson practises a Codex technique, if any. */
fun studioLessonFor(techniqueId: String): Int? = when (techniqueId) {
    "prong-setting", "cad-printing", "lost-wax-casting" -> 0
    "pave-setting", "channel-setting", "flush-setting" -> 1
    "ring-shank", "forging-silver", "annealing", "first-ring", "ring-sizes" -> 2
    "filigree-basics", "twisted-wire", "granulation" -> 3
    "hand-engraving", "etching" -> 4
    "chasing", "repousse" -> 5
    "bezel-setting", "tube-setting" -> 6
    else -> null
}

class StudioState(context: Context) {
    val store = StudioStore(context)
    var scene by mutableStateOf(store.load())
    val hist = mutableStateListOf<Scene>()
    val fut = mutableStateListOf<Scene>()
    private var last = 0L
    var mode by mutableStateOf("orbit")
    var axis by mutableStateOf(-1)
    var cam by mutableStateOf(Cam(yaw = -0.6, pitch = 0.35, dist = 75.0, tx = 0.0, ty = 12.0, tz = 0.0, user = true))
    var wire by mutableStateOf(false)
    var walls by mutableStateOf(false)
    var wallMap by mutableStateOf<Map<Long, DoubleArray>>(emptyMap())
    var wallFor by mutableStateOf<Scene?>(null)
    var busy by mutableStateOf<String?>(null)
    var brushCut by mutableStateOf("round")
    var brushSize by mutableStateOf(1.5)
    var brushGem by mutableStateOf(0)
    var brushLift by mutableStateOf(0.1)
    var brushEnd by mutableStateOf(0.0) // graduated rows: end stone size, 0 = even
    var brushCutter by mutableStateOf(true)
    var sketch by mutableStateOf<List<Pair<Double, Double>>>(listOf(0.0 to 0.0, 4.0 to 0.0, 4.5 to 2.0, 3.0 to 4.0, 0.0 to 4.5))
    var sketchKind by mutableStateOf("revolve")
    var sketchB by mutableStateOf<List<Pair<Double, Double>>>(List(12) { i -> val a = i * PI / 6; 2.5 * kotlin.math.cos(a) to 2.5 * kotlin.math.sin(a) })
    var editB by mutableStateOf(false)
    var sketchRange by mutableStateOf(10.0)
    var snap by mutableStateOf(0.25)
    var boolOp by mutableStateOf("subtract")
    var keepCutter by mutableStateOf(false)
    var shrink by mutableStateOf(0.0)
    var measure by mutableStateOf<List<DoubleArray>>(emptyList())
    var smooth by mutableStateOf(true)
    var addMode by mutableStateOf(false)
    var dragAxis by mutableStateOf(-1)
    var snapMove by mutableStateOf(false)
    var whiteShot by mutableStateOf(true)
    var sculptAt by mutableStateOf<DoubleArray?>(null)
    var sculptBrush by mutableStateOf("pull")
    var sculptR by mutableStateOf(2.0)
    var sculptK by mutableStateOf(1.0)
    var sculptMirror by mutableStateOf(true)
    var inscribe by mutableStateOf("FOREVER")
    var clawExtra by mutableStateOf(0.0)
    var lesson by mutableStateOf(context.getSharedPreferences("telchar_studio", Context.MODE_PRIVATE).let { p ->
        val l = p.getInt("pendingLesson", -1); if (l >= 0) p.edit().remove("pendingLesson").apply(); l })
    var step by mutableStateOf(0)
    var sectionOn by mutableStateOf(false)
    var sectionAxis by mutableStateOf(0)
    var sectionAt by mutableStateOf(0.0)
    private val cache = HashMap<Long, Pair<SObj, DoubleArray>>()

    fun change(n: Scene, coalesce: Boolean = false) {
        if (n == scene) return
        val now = System.currentTimeMillis()
        if (!coalesce || now - last > 700) {
            hist.add(scene); if (hist.size > 80) hist.removeAt(0)
            // sculpted and boolean meshes are big: keep the undo history under about 100 MB
            while (hist.size > 2) {
                val seen = java.util.IdentityHashMap<Baked, Boolean>(); var doubles = 0L
                for (h in hist) for (o in h.objs) { val b = o.baked ?: continue; if (seen.put(b, true) == null) doubles += b.t.size }
                if (doubles < 12_000_000L) break
                hist.removeAt(0)
            }
        }
        fut.clear(); last = if (coalesce) now else 0L; scene = n
    }
    fun undo() { if (hist.isNotEmpty()) { fut.add(scene); scene = hist.removeAt(hist.lastIndex); last = 0L } }
    fun redo() { if (fut.isNotEmpty()) { hist.add(scene); scene = fut.removeAt(fut.lastIndex); last = 0L } }
    fun edit(o: SObj, coalesce: Boolean = true) = change(scene.replace(o), coalesce)

    /** World meshes for every object, recomputing only those that changed. */
    @Synchronized
    fun worlds(s: Scene): Map<Long, DoubleArray> {
        val out = HashMap<Long, DoubleArray>()
        for (o in s.objs) {
            val c = cache[o.id]
            val w = if (c != null && c.first == o) c.second else runCatching { Studio.world(o) }.getOrDefault(DoubleArray(0)).also { cache[o.id] = o to it }
            out[o.id] = w
        }
        cache.keys.retainAll(out.keys); ncache.keys.retainAll(out.keys)
        return out
    }

    private val ncache = HashMap<Long, Pair<DoubleArray, DoubleArray>>()

    /** Smooth-shading normals for a world mesh, cached against the mesh array itself. */
    @Synchronized
    fun normals(id: Long, w: DoubleArray): DoubleArray? {
        if (w.size / 9 > 60000) return null
        val c = ncache[id]; if (c != null && c.first === w) return c.second
        return runCatching { Indexed.of(w).cornerNormals() }.getOrNull()?.also { ncache[id] = w to it }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioScreen(onMode: (String) -> Unit) {
    val context = LocalContext.current
    val st = remember { StudioState(context.applicationContext) }
    val scope = rememberCoroutineScope()
    val sc = st.scene
    // meshes rebuild off the main thread; the last result stays on screen meanwhile
    val built = remember { mutableStateOf(st.worlds(sc)) }
    LaunchedEffect(sc.objs) {
        val objs = sc
        val r = withContext(Dispatchers.Default) { st.worlds(objs) }
        built.value = r
    }
    val worlds = built.value
    val stats = remember(sc, worlds) { Studio.stats(sc, worlds) }
    val metal = METALS[sc.metal]
    val sel = sc.selected
    LaunchedEffect(sc) { delay(500); withContext(Dispatchers.IO) { st.store.save(sc) } }

    fun run(label: String, work: () -> Scene?) {
        if (st.busy != null) return
        st.busy = label
        scope.launch {
            val r = withContext(Dispatchers.Default) { runCatching { Csg.deep(work) } }
            st.busy = null
            r.onSuccess { it?.let { n -> st.change(n) } }.onFailure { Toast.makeText(context, "$label failed: ${it.message ?: it.javaClass.simpleName}", Toast.LENGTH_LONG).show() }
        }
    }

    val stlLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("model/stl")) { uri ->
        if (uri != null) {
            val ms = sc.objs.filter { !it.hidden && it.mat == "metal" }.mapNotNull { worlds[it.id] }.map { Mesh("metal", "", it) }
            val ok = runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(Geo3D.stlBinary(ms, "studio", 1 + st.shrink / 100)) } }.isSuccess
            Toast.makeText(context, if (ok) "STL saved" else "Could not save STL", Toast.LENGTH_SHORT).show()
        }
    }
    val stlAll = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("model/stl")) { uri ->
        if (uri != null) {
            val ms = sc.objs.filter { !it.hidden && it.mat != "cutter" }.mapNotNull { worlds[it.id] }.map { Mesh("metal", "", it) }
            val ok = runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(Geo3D.stlBinary(ms, "studio-all", 1.0)) } }.isSuccess
            Toast.makeText(context, if (ok) "STL saved" else "Could not save STL", Toast.LENGTH_SHORT).show()
        }
    }

    val objLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("model/obj")) { uri ->
        if (uri != null) {
            val text = Studio.toObj(sc, worlds)
            val ok = runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) } }.isSuccess
            Toast.makeText(context, if (ok) "OBJ saved: metal and stones as separate objects" else "Could not save OBJ", Toast.LENGTH_SHORT).show()
        }
    }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val t = runCatching {
                context.contentResolver.openInputStream(uri)?.use { val b = it.readBytes(); if (uri.toString().lowercase().endsWith(".obj") || String(b, 0, minOf(b.size, 400)).lines().any { l -> l.startsWith("v ") }) Studio.parseObj(String(b)) else Studio.parseStl(b) }
            }.getOrNull()
            if (t == null || t.isEmpty()) Toast.makeText(context, "That file is not an STL or OBJ Telchar can read", Toast.LENGTH_LONG).show()
            else {
                val name = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.')?.take(24) ?: "Imported"
                st.change(st.scene.add(SObj(0, name, "mesh", baked = Baked(Studio.recentre(t)))))
                Toast.makeText(context, "Imported ${"%,d".format(t.size / 9)} triangles", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val snapLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if (uri != null) {
            val ok = runCatching {
                val bmp = android.graphics.Bitmap.createBitmap(1600, 1600, android.graphics.Bitmap.Config.ARGB_8888)
                val s0 = st.scene; val w = st.worlds(s0)
                val ms = s0.objs.filter { !it.hidden && it.mat != "cutter" }.mapNotNull { o -> w[o.id]?.let { t ->
                    if (o.mat == "gem") Mesh("gem", o.name, t, argb(GEMS[o.gem].color)) else Mesh("metal", o.name, t, argb(METALS[if (o.metal in METALS.indices) o.metal else s0.metal].color), vn = st.normals(o.id, t)) } }
                Render3D.render(bmp, ms, st.cam, false, 0.0, light = st.whiteShot)
                context.contentResolver.openOutputStream(uri)?.use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            }.isSuccess
            Toast.makeText(context, if (ok) "Snapshot saved" else "Could not save snapshot", Toast.LENGTH_SHORT).show()
        }
    }

    // ---- what the viewport shows ----
    val wallsOn = st.walls && st.wallFor == sc
    val meshes = remember(sc, worlds, wallsOn, st.wallMap, st.smooth, st.sectionOn, st.sectionAxis, st.sectionAt) {
        val out = ArrayList<Mesh>(); val metalCol = argb(metal.color)
        for (o in sc.objs) {
            if (o.hidden) continue
            val w0 = worlds[o.id] ?: continue
            val w = if (st.sectionOn) Studio.section(w0, st.sectionAxis, st.sectionAt) else w0
            val selected = o.id == sc.sel
            when (o.mat) {
                "gem" -> out += Mesh("gem", o.name, w, if (selected) mix(argb(GEMS[o.gem].color), 0xFFFF9A3D.toInt(), 0.35f) else argb(GEMS[o.gem].color))
                "cutter" -> out += Mesh("marker", o.name, w, if (selected) 0xFFFF6B4A.toInt() else 0xFFE0315A.toInt())
                else -> {
                    val th = if (wallsOn) st.wallMap[o.id] else null
                    val own = if (o.metal in METALS.indices) argb(METALS[o.metal].color) else metalCol
                    val base = if (selected) mix(own, 0xFFFF9A3D.toInt(), 0.3f) else own
                    if (th == null || th.size != w.size / 9 || st.sectionOn) out += Mesh("metal", o.name, w, base, vn = if (st.sectionOn || !st.smooth) null else st.normals(o.id, w))
                    else {
                        val buckets = listOf(0.5 to 0xFFFF3B3B.toInt(), 0.7 to 0xFFFF8A2B.toInt(), 0.9 to 0xFFFFD23F.toInt(), Double.MAX_VALUE to base)
                        val parts = List(buckets.size) { ArrayList<Double>() }
                        for (i in 0 until w.size / 9) {
                            val v = th[i]; val b = if (v.isNaN()) buckets.lastIndex else buckets.indexOfFirst { v < it.first }
                            for (k in 0 until 9) parts[b] += w[i * 9 + k]
                        }
                        parts.forEachIndexed { i, l -> if (l.isNotEmpty()) out += Mesh("metal", o.name, l.toDoubleArray(), buckets[i].second) }
                    }
                }
            }
        }
        out
    }
    val overlay = remember(sc, worlds, st.axis, st.mode, st.measure) {
        val segs = ArrayList<Seg>()
        st.measure.forEach { p -> val k = 0.6; for (a in 0 until 3) { val q = doubleArrayOf(p[0], p[1], p[2], p[0], p[1], p[2]); q[a] -= k; q[3 + a] += k; segs += Seg(q, 0xFF5FE3D6.toInt()) } }
        if (st.measure.size == 2) { val a = st.measure[0]; val b = st.measure[1]; segs += Seg(doubleArrayOf(a[0], a[1], a[2], b[0], b[1], b[2]), 0xFF5FE3D6.toInt()) }
        if (sel != null && !sel.hidden) {
            val w = worlds[sel.id]
            if (w != null && w.isNotEmpty()) {
                val b = Studio.boundsOf(w); val c = 0xCCFF9A3D.toInt()
                val xs = doubleArrayOf(b[0], b[3]); val ys = doubleArrayOf(b[1], b[4]); val zs = doubleArrayOf(b[2], b[5])
                for (i in 0..1) for (j in 0..1) {
                    segs += Seg(doubleArrayOf(xs[0], ys[i], zs[j], xs[1], ys[i], zs[j]), c)
                    segs += Seg(doubleArrayOf(xs[i], ys[0], zs[j], xs[i], ys[1], zs[j]), c)
                    segs += Seg(doubleArrayOf(xs[i], ys[j], zs[0], xs[i], ys[j], zs[1]), c)
                }
                val L = max(4.0, max(b[3] - b[0], max(b[4] - b[1], b[5] - b[2])) * 0.7)
                val cols = intArrayOf(0xFFFF5A5A.toInt(), 0xFF6BE36B.toInt(), 0xFF5AA0FF.toInt())
                for (k in 0 until 3) {
                    if (st.axis >= 0 && st.axis != k) continue
                    val a = doubleArrayOf(sel.x, sel.y, sel.z, sel.x, sel.y, sel.z); a[3 + k] += L
                    if (st.axis == k) a[k] -= L
                    segs += Seg(a, cols[k])
                }
            }
        }
        segs
    }
    val labels = remember(sc, worlds, st.measure) {
        val w = sel?.let { worlds[it.id] }
        val out = ArrayList<Pair<DoubleArray, String>>()
        if (sel != null && w != null && w.isNotEmpty()) { val b = Studio.boundsOf(w); out += doubleArrayOf(b[3], b[4], b[5]) to "${f1(b[3] - b[0])}×${f1(b[4] - b[1])}×${f1(b[5] - b[2])}" }
        if (st.measure.size == 2) { val a = st.measure[0]; val b = st.measure[1]
            val d = kotlin.math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]))
            out += doubleArrayOf((a[0] + b[0]) / 2, (a[1] + b[1]) / 2, (a[2] + b[2]) / 2) to "${f2(d)} mm" }
        out
    }

    ScreenBox {
        LazyColumn(contentPadding = PaddingValues(bottom = 40.dp)) {
            item { Header("Forge Studio", "Jewellery CAD", accent = Forge.Ember) }
            item { Box16 { Choices(listOf("ring3d", "studio", "ring", "pendant"), "studio", labels = listOf("◉ Builder", "✦ Studio", "◯ Ring plan", "◇ Pendant plan")) { onMode(it) } } }

            // ---------- viewport ----------
            item {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("orbit" to "⟲ Orbit", "move" to "✥ Move", "rotate" to "↻ Rotate", "scale" to "⤢ Scale", "gem" to "◆ Place gems", "sculpt" to "✋ Sculpt", "measure" to "⟷ Measure").forEach { (k, l) ->
                            Chip(l, st.mode == k) { st.mode = k }
                        }
                    }
                    if (st.mode in listOf("move", "rotate", "scale")) Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(-1 to "Free", 0 to "X", 1 to "Y", 2 to "Z").forEach { (k, l) -> Chip(l, st.axis == k, color = if (k < 0) Forge.Ember else AXIS_COLORS[k]) { st.axis = k } }
                        if (st.mode == "move") Chip("Snap ¼ mm", st.snapMove) { st.snapMove = !st.snapMove }
                    }
                }
            }
            item {
                Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().aspectRatio(0.95f).border(1.dp, Forge.Line)) {
                    StudioViewport(
                        meshes, overlay, labels, st.cam, st.wire,
                        onCam = { st.cam = it },
                        onDragStart = { x, y, b ->
                            st.sculptAt = null
                            if (st.mode == "sculpt") {
                                val o = st.scene.selected
                                if (o != null && !o.locked) {
                                    val r = b.ray(x, y); val one = st.scene.copy(objs = listOf(o))
                                    val hit = Studio.pick(r[0], r[1], r[2], r[3], r[4], r[5], one, worlds)
                                    if (hit != null) {
                                        st.sculptAt = doubleArrayOf(hit.p[0], hit.p[1], hit.p[2], hit.n[0], hit.n[1], hit.n[2])
                                        if (o.kind != "mesh" || o.x != 0.0 || o.y != 0.0 || o.z != 0.0 || o.rx != 0.0 || o.ry != 0.0 || o.rz != 0.0 || o.sx != 1.0 || o.sy != 1.0 || o.sz != 1.0) {
                                            val w = worlds[o.id] ?: Studio.world(o)
                                            st.edit(SObj(o.id, o.name, "mesh", Studio.ringTag(o), baked = Baked(w), mat = o.mat, gem = o.gem, layer = o.layer, metal = o.metal), false)
                                        }
                                    }
                                }
                            }
                            // grabbing a gizmo arrow locks that axis for this drag, like Blender and Rhino
                            st.dragAxis = -1
                            val o = st.scene.selected
                            if (o != null && st.mode in listOf("move", "rotate", "scale") && st.axis < 0) {
                                val w = worlds[o.id]
                                if (w != null && w.isNotEmpty()) {
                                    val bb = Studio.boundsOf(w); val L = max(4.0, max(bb[3] - bb[0], max(bb[4] - bb[1], bb[5] - bb[2])) * 0.7)
                                    val sx = x; val sy = y
                                    val o0 = b.proj(o.x, o.y, o.z)
                                    if (o0 != null) {
                                        var best = 40f
                                        for (k in 0 until 3) {
                                            val e = doubleArrayOf(o.x, o.y, o.z); e[k] += L
                                            val p1 = b.proj(e[0], e[1], e[2]) ?: continue
                                            val d = segPx(sx, sy, o0[0], o0[1], p1[0], p1[1])
                                            if (d < best) { best = d; st.dragAxis = k }
                                        }
                                    }
                                }
                            }
                        },
                        onDrag = { dx, dy, b ->
                            val o = st.scene.selected
                            val at = st.sculptAt
                            if (st.mode == "sculpt" && at != null && o != null && o.kind == "mesh" && o.baked != null) {
                                val amt = if (st.sculptBrush == "smooth") 0.35 * st.sculptK else -dy * b.perPx * 0.6 * st.sculptK * (if (st.sculptBrush == "push") -1 else 1)
                                var n = Studio.sculpt(o.baked.t, at, doubleArrayOf(at[3], at[4], at[5]), st.sculptR, amt, st.sculptBrush)
                                if (st.sculptMirror) {
                                    // the same stroke on the far side of the piece's centre line, so both halves stay matched
                                    val bb = Studio.boundsOf(o.baked.t); val cx = (bb[0] + bb[3]) / 2
                                    if (abs(at[0] - cx) > st.sculptR * 0.5) n = Studio.sculpt(n, doubleArrayOf(2 * cx - at[0], at[1], at[2]), doubleArrayOf(-at[3], at[4], at[5]), st.sculptR, amt, st.sculptBrush)
                                }
                                st.edit(o.copy(baked = Baked(n)))
                                return@StudioViewport true
                            }
                            if (o == null || o.locked || st.mode == "orbit" || st.mode == "gem") false
                            else {
                                val n = dragEdit(o, st.mode, if (st.axis >= 0) st.axis else st.dragAxis, dx, dy, b); val s0 = st.scene
                                if (st.mode == "move" && s0.extra.isNotEmpty()) {
                                    val ddx = n.x - o.x; val ddy = n.y - o.y; val ddz = n.z - o.z
                                    st.change(s0.copy(objs = s0.objs.map { if (it.id == o.id) n else if (it.id in s0.extra && !it.locked) it.copy(x = it.x + ddx, y = it.y + ddy, z = it.z + ddz) else it }), true)
                                } else st.edit(n)
                                true
                            }
                        },
                        onDragEnd = {
                            st.dragAxis = -1
                            val o = st.scene.selected
                            if (st.snapMove && o != null && st.mode == "move") {
                                fun r(v: Double) = (v / 0.25).roundToInt() * 0.25
                                st.edit(o.copy(x = r(o.x), y = r(o.y), z = r(o.z)))
                            }
                        },
                        onTap = { r ->
                            val s = st.scene; val w = st.worlds(s)
                            if (st.mode == "measure") {
                                val hit = Studio.pick(r[0], r[1], r[2], r[3], r[4], r[5], s, w)
                                if (hit != null) st.measure = if (st.measure.size >= 2) listOf(hit.p) else st.measure + listOf(hit.p)
                            } else if (st.mode == "gem") {
                                val hit = Studio.pick(r[0], r[1], r[2], r[3], r[4], r[5], s, w, metalOnly = true)
                                if (hit == null) Toast.makeText(context, "Tap on a metal surface to set a stone", Toast.LENGTH_SHORT).show()
                                else st.change(placeGem(s, hit, st))
                            } else {
                                val hit = Studio.pick(r[0], r[1], r[2], r[3], r[4], r[5], s, w)
                                st.change(if (hit != null && s.sel != null && st.addMode && hit.id != s.sel) s.copy(extra = if (hit.id in s.extra) s.extra - hit.id else s.extra + hit.id) else s.select(hit?.id))
                            }
                        },
                        modifier = Modifier.fillMaxWidth().aspectRatio(0.95f),
                    )
                    Column(Modifier.padding(8.dp)) {
                        Text("${"%,d".format(stats.tris)} TRIS · ${sc.objs.size} OBJECTS", style = MaterialTheme.typography.labelSmall, fontFamily = Mono, color = Forge.Muted)
                        Text(modeHint(st.mode, sel), style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                        st.busy?.let { Text("⚙ $it…", style = MaterialTheme.typography.labelMedium, color = Forge.Ember) }
                    }
                    Row(Modifier.align(Alignment.TopEnd).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Chip("↶", false, enabled = st.hist.isNotEmpty()) { st.undo() }
                        Chip("↷", false, enabled = st.fut.isNotEmpty()) { st.redo() }
                    }
                    FlowRow(Modifier.align(Alignment.BottomStart).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Render3D.PRESETS.forEach { (k, v) -> Chip(k, false, small = true) { st.cam = st.cam.copy(yaw = v.first, pitch = v.second) } }
                        Chip("frame", false, small = true) { st.cam = frame(st.cam, sc, worlds, sel) }
                        Chip("wire", st.wire, small = true) { st.wire = !st.wire }
                        Chip("smooth", st.smooth, small = true) { st.smooth = !st.smooth }
                        Chip("walls", st.walls, small = true) {
                            if (st.walls) st.walls = false
                            else {
                                st.walls = true
                                if (st.wallFor != st.scene && st.busy == null) {
                                    val s = st.scene; val w = st.worlds(s); st.busy = "Measuring walls"
                                    scope.launch {
                                        val m = withContext(Dispatchers.Default) { s.objs.filter { !it.hidden && it.mat == "metal" }.associate { it.id to Studio.thickness(w[it.id] ?: DoubleArray(0)) } }
                                        st.wallMap = m; st.wallFor = s; st.busy = null
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (st.walls) item {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf("< 0.5" to Color(0xFFFF3B3B), "< 0.7" to Color(0xFFFF8A2B), "< 0.9 mm" to Color(0xFFFFD23F)).forEach { (t, c) ->
                        Box(Modifier.width(12.dp).height(12.dp).background(c)); Text(t, color = Forge.Muted, style = MaterialTheme.typography.labelSmall)
                    }
                    if (!wallsOn) Text("Tap walls again after edits", color = Forge.Muted, style = MaterialTheme.typography.labelSmall)
                }
            }

            item {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Chip(if (st.sectionOn) "✂ Section on" else "✂ Section view", st.sectionOn, small = true) {
                            st.sectionOn = !st.sectionOn
                            if (st.sectionOn) { val b = stats.bounds; st.sectionAt = (b[st.sectionAxis] + b[st.sectionAxis + 3]) / 2 }
                        }
                        if (st.sectionOn) listOf("X", "Y", "Z").forEachIndexed { k, l -> Chip(l, st.sectionAxis == k, small = true, color = AXIS_COLORS[k]) { st.sectionAxis = k; val b = stats.bounds; st.sectionAt = (b[k] + b[k + 3]) / 2 } }
                        if (st.measure.isNotEmpty()) Chip("Clear measure", false, small = true) { st.measure = emptyList() }
                    }
                    if (st.sectionOn) { val b = stats.bounds; SliderRow("Cut plane", st.sectionAt, b[st.sectionAxis] - 0.5, b[st.sectionAxis + 3] + 0.5, 0.05) { st.sectionAt = it } }
                }
            }

            if (st.mode == "sculpt") item {
                Controls {
                    Choices(listOf("pull", "push", "smooth"), st.sculptBrush, labels = listOf("▲ Pull", "▼ Push", "≈ Smooth")) { st.sculptBrush = it }
                    Choices(listOf("on", "off"), if (st.sculptMirror) "on" else "off", labels = listOf("⇋ Mirror X on", "Mirror off")) { st.sculptMirror = it == "on" }
                    SliderRow("Brush radius", st.sculptR, 0.3, 10.0, 0.1) { st.sculptR = it }
                    SliderRow("Strength", st.sculptK, 0.1, 3.0, 0.05, "×") { st.sculptK = it }
                    val tris = sel?.let { (worlds[it.id]?.size ?: 0) / 9 } ?: 0
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Chip("Add detail ×4", false, enabled = sel != null && tris in 1..60000) {
                            val o = st.scene.selected ?: return@Chip; val w = worlds[o.id] ?: return@Chip
                            st.edit(SObj(o.id, o.name, "mesh", Studio.ringTag(o), baked = Baked(Studio.refine(w)), mat = o.mat, gem = o.gem, layer = o.layer, metal = o.metal), false)
                        }
                        Text("${"%,d".format(tris)} triangles", color = Forge.Muted, style = MaterialTheme.typography.labelSmall, fontFamily = Mono)
                    }
                    Text("Sculpting turns the part into a mesh. Brushes need points to move: add detail until the triangles are smaller than the brush. Like modelling in wax with a warm tool, then cleaning up with a file.", color = Forge.Faint, style = MaterialTheme.typography.bodySmall)
                }
            }

            // ---------- readouts ----------
            item {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Readout(if (stats.byMetal.size > 1) "Metal · ${stats.byMetal.size}-tone" else "Metal · ${METALS[stats.byMetal.keys.firstOrNull() ?: sc.metal].name}", "${f2(stats.grams)} g", big = true, modifier = Modifier.weight(1f))
                        Readout("Stones", if (stats.gemCount > 0) "${stats.gemCount} · ${f2(stats.gemCt)} ct" else "none", big = true, modifier = Modifier.weight(1f))
                    }
                    val b = stats.bounds
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Readout("Size W×H×D", "${f1(b[3] - b[0])}×${f1(b[4] - b[1])}×${f1(b[5] - b[2])} mm", modifier = Modifier.weight(1f))
                        Readout("Volume · wax", "${f1(stats.metalMm3)} mm³ · ${f2(stats.metalMm3 / 1000 * 1.0)} g", modifier = Modifier.weight(1f))
                    }
                    val sched = remember(sc.objs) { Studio.schedule(sc) }
                    if (sched.isNotEmpty()) Plate(accent = Forge.Mithril, padding = 12.dp) {
                        Eyebrow("Stone schedule", color = Forge.Mithril)
                        Spacer(Modifier.height(4.dp))
                        sched.forEach { l -> Text("${l.count} × ${GEMS[l.gem].name} ${l.cut} ${f2(l.size)} mm · ${f2(l.ct)} ct each · ${f2(l.ct * l.count)} ct", color = Forge.Text, style = MaterialTheme.typography.bodySmall, fontFamily = Mono) }
                        val tight = remember(sc.objs, worlds) { Studio.fingerClearance(sc, worlds).filter { it.second < 0.5 } }
                        tight.take(4).forEach { (g, d) ->
                            Text("${g.name}: ${if (d < 0) "pokes ${f2(-d)} mm through the inside of the band" else "only ${f2(d)} mm above the finger"}. Keep culets at least 0.5 mm clear: raise the stone or the head.",
                                color = Forge.Ember, style = MaterialTheme.typography.bodySmall, modifier = Modifier.clickable { st.change(sc.select(g.id), false) }.padding(vertical = 2.dp))
                        }
                        val clashes = remember(sc.objs) { Studio.stoneClashes(sc) }
                        if (clashes.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text("${clashes.size} stone pair${if (clashes.size == 1) "" else "s"} closer than 0.1 mm: girdles that touch chip when set. Tap one to select it.", color = Forge.Ember, style = MaterialTheme.typography.bodySmall)
                            clashes.take(6).forEach { (a, b, d) ->
                                Text("${a.name} ↔ ${b.name} · ${if (d < 0) "overlap ${f2(-d)}" else "gap ${f2(d)}"} mm", color = Forge.Text, style = MaterialTheme.typography.bodySmall, fontFamily = Mono,
                                    modifier = Modifier.clickable { st.change(sc.select(a.id), false) }.padding(vertical = 2.dp))
                            }
                        }
                    }
                    val cuts = remember(sc.objs) { Studio.cutList(sc) }
                    if (cuts.isNotEmpty()) Plate(accent = Forge.Gold, padding = 12.dp) {
                        Eyebrow("Bench cut list · to make it by hand", color = Forge.Gold)
                        Spacer(Modifier.height(4.dp))
                        cuts.forEach { c -> Text("${if (c.qty > 1) "${c.qty} × " else ""}${f1(c.length)} mm · ${c.stock} · ${c.part}", color = Forge.Text, style = MaterialTheme.typography.bodySmall, fontFamily = Mono) }
                        Text("Lengths run along the middle of the metal. Cut 2–3 mm long and file to fit.", color = Forge.Faint, style = MaterialTheme.typography.bodySmall)
                    }
                    if (stats.byMetal.size > 1) Text(stats.byMetal.entries.joinToString(" · ") { (k, v) -> "${METALS[k].name} ${f2(v / 1000 * METALS[k].density)} g" }, color = Forge.Muted, style = MaterialTheme.typography.bodySmall, fontFamily = Mono)
                    Text("Weights add every metal object. Where parts overlap, Union them for an exact figure.", color = Forge.Faint, style = MaterialTheme.typography.bodySmall)
                    Choices(METALS.map { it.name }, metal.name) { n -> st.change(sc.copy(metal = METALS.indexOfFirst { it.name == n })) }
                    Studio.ringSize(sc)?.let { us ->
                        SliderRow("Ring size (whole design)", (us * 4).roundToInt() / 4.0, 2.0, 16.0, 0.25, "US") { n -> st.change(Studio.resizeRing(st.scene, n), true) }
                        Text("Inside Ø ${f2(Geo3D.ringId(us))} mm · UK ${UK.getOrElse(((Geo3D.ringId(us) * PI - 37.8) / 0.625).roundToInt()) { "?" }} · EU ${(Geo3D.ringId(us) * PI).roundToInt()}. The head and stones ride up or down with the top of the band.", color = Forge.Muted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            // ---------- lessons ----------
            item { Sec("Learn CAD") }
            item {
                Controls {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        StudioLessons.ALL.forEachIndexed { i, l -> Chip(l.title, st.lesson == i, color = Forge.Mithril) { if (st.lesson == i) st.lesson = -1 else { st.lesson = i; st.step = 0 } } }
                    }
                    StudioLessons.ALL.getOrNull(st.lesson)?.let { l ->
                        val stp = l.steps[st.step.coerceIn(0, l.steps.lastIndex)]
                        Plate(accent = Forge.Mithril) {
                            Eyebrow("${l.codex} · step ${st.step + 1} of ${l.steps.size}", color = Forge.Mithril)
                            Spacer(Modifier.height(4.dp))
                            if (st.step == 0) Text(l.intro, color = Forge.Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 6.dp))
                            Text(stp.text, color = Forge.Text, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Chip("‹ Back", false, enabled = st.step > 0, small = true) { st.step-- }
                                val act = stp.act
                                if (act != null) Chip("▶ ${stp.doLabel ?: "Do it"}", false, color = Forge.Ember) {
                                    val s0 = st.scene
                                    run(stp.doLabel ?: "Working") { act(s0) }
                                    if (st.step < l.steps.lastIndex) st.step++
                                }
                                Chip(if (st.step < l.steps.lastIndex) "Next ›" else "Finish ✓", false, small = true) { if (st.step < l.steps.lastIndex) st.step++ else st.lesson = -1 }
                            }
                        }
                    }
                }
            }

            // ---------- configure ----------
            item { Sec("Configure a piece") }
            item { ConfigPanel(st) }

            // ---------- add ----------
            item { Sec("Add") }
            item {
                Controls {
                    Label("Primitives")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Studio.PRIMITIVES.forEach { (k, l) -> Chip("+ $l", false) { st.change(addNew(sc, k)) } }
                    }
                    Label("Jewellery parts")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Studio.PARTS.forEach { (k, l) -> Chip("+ $l", false) { st.change(addNew(sc, k)) } }
                    }
                    Label("Start from")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Studio.TEMPLATES.forEach { (k, l) -> Chip(l, false, color = Forge.Mithril) { st.change(Studio.template(k)); st.cam = frame(st.cam, Studio.template(k), null, null) } }
                        Chip("Empty scene", false, color = Forge.Muted) { st.change(Scene(metal = sc.metal)) }
                    }
                }
            }

            // ---------- sketch ----------
            item { Sec("Sketch · curves") }
            item {
                val curveSel = sel?.takeIf { it.kind in CURVE_SET }
                val kind = curveSel?.kind ?: st.sketchKind
                val onB = kind == "loft" && st.editB
                val pts = if (onB) (curveSel?.rail ?: st.sketchB) else (curveSel?.pts ?: st.sketch)
                fun put(n: List<Pair<Double, Double>>, co: Boolean = true) {
                    if (curveSel != null) st.edit(if (onB) curveSel.copy(rail = n) else curveSel.copy(pts = n), co)
                    else if (onB) st.sketchB = n else st.sketch = n
                }
                Controls {
                    Text(
                        if (curveSel != null) "Editing the curve of “${curveSel.name}”. Changes show live." else "Tap to add points, drag to move them, tap near the line to insert. Then make a solid from it.",
                        color = Forge.Muted, style = MaterialTheme.typography.bodySmall,
                    )
                    if (curveSel == null) Choices(Studio.CURVE_KINDS.map { it.first }, st.sketchKind, labels = Studio.CURVE_KINDS.map { it.second }) { st.sketchKind = it }
                    if (kind == "loft") Choices(listOf("a", "b"), if (st.editB) "b" else "a", labels = listOf("Profile A · base", "Profile B · top")) { st.editB = it == "b" }
                    Box(Modifier.fillMaxWidth().aspectRatio(1f).border(1.dp, Forge.Line).background(Forge.Deep)) {
                        SketchPad(
                            pts, st.sketchRange, st.snap, closed = kind in listOf("extrude", "sweepring", "loft") || (kind == "wire" && (curveSel?.n("closed") ?: 0.0) > 0.5),
                            axis = kind == "revolve",
                            onChange = { n -> put(n) },
                            modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                        )
                        Text("±${fmt(st.sketchRange)} mm · snap ${if (st.snap > 0) fmt(st.snap) + " mm" else "off"}", style = MaterialTheme.typography.labelSmall, fontFamily = Mono, color = Forge.Muted, modifier = Modifier.padding(8.dp))
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(5.0, 10.0, 20.0, 40.0).forEach { r -> Chip("±${fmt(r)}", st.sketchRange == r, small = true) { st.sketchRange = r } }
                        listOf(0.0, 0.1, 0.25, 0.5, 1.0).forEach { s -> Chip(if (s == 0.0) "free" else "${fmt(s)}", st.snap == s, small = true) { st.snap = s } }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        fun set(n: List<Pair<Double, Double>>) = put(n, false)
                        Chip("Undo point", false) { if (pts.isNotEmpty()) set(pts.dropLast(1)) }
                        Chip("Clear", false) { set(emptyList()) }
                        Chip("Mirror ⇆", false) { set(pts + pts.reversed().map { -it.first to it.second }.filter { abs(it.first) > 1e-6 }) }
                        Chip("Flip ⇅", false) { set(pts.map { it.first to -it.second }) }
                        Chip("Smooth", false) { set(Studio.spline(pts.map { doubleArrayOf(it.first, it.second) }, false, 2).map { it[0] to it[1] }) }
                        Chip("Presets", false, color = Forge.Mithril) { set((if (onB) SKETCH_PRESETS["loftB"] else SKETCH_PRESETS[kind]) ?: pts) }
                        if (curveSel == null) {
                            Chip("✦ Make ${Studio.label(st.sketchKind)}", false, color = Forge.Ember) {
                                st.change(addNew(sc, st.sketchKind, pts = st.sketch).let { s2 -> if (st.sketchKind == "loft") s2.replace(s2.selected!!.copy(rail = st.sketchB)) else s2 })
                            }
                            Chip("◆ Pavé along curve", false, color = Forge.Mithril) {
                                val gems = Studio.gemsAlongRail(st.sketch, st.brushCut, st.brushSize, 0.15, st.brushGem, if (st.brushEnd > 0) st.brushEnd else st.brushSize)
                                if (gems.isEmpty()) Toast.makeText(context, "Draw a rail with two or more points first", Toast.LENGTH_SHORT).show()
                                else {
                                    var s = sc.addAll(gems.map { it.copy(layer = 1) })
                                    if (st.brushCutter) s = s.addAll(gems.map { g -> SObj(0, "Cutter " + g.name.removePrefix("Pavé "), "cutter", mapOf("size" to g.n("size"), "hole" to 0.5, "depth" to 4.0), s = g.s, mat = "cutter", x = g.x, y = g.y, z = g.z, rx = g.rx, ry = g.ry, rz = g.rz, layer = 1) })
                                    st.change(s)
                                }
                            }
                        } else Chip("Copy to new sketch", false) { st.sketch = curveSel.pts; if (curveSel.kind == "loft") st.sketchB = curveSel.rail; st.sketchKind = curveSel.kind }
                    }
                }
            }

            // ---------- gem brush ----------
            if (sc.objs.isNotEmpty() || st.mode == "gem") {
                item { Sec("Stone brush") }
                item {
                    Controls {
                        Text("Used by Place gems (tap a metal surface), Pavé along curve and Pavé field. Stones sit square to the surface with the girdle just above it.", color = Forge.Muted, style = MaterialTheme.typography.bodySmall)
                        Label("Cut")
                        Choices(Studio.CUTS, st.brushCut) { st.brushCut = it }
                        SliderRow("Stone size", st.brushSize, 0.7, 12.0, 0.05) { st.brushSize = it }
                        SliderRow("Girdle above surface", st.brushLift, -1.5, 2.0, 0.05) { st.brushLift = it }
                        SliderRow("Graduate to (ends of a curve row, 0 = even)", st.brushEnd, 0.0, 12.0, 0.05) { st.brushEnd = if (it < 0.5) 0.0 else it }
                        Label("Gem")
                        Choices(GEMS.map { it.name }, GEMS[st.brushGem].name) { n -> st.brushGem = GEMS.indexOfFirst { it.name == n } }
                        Choices(listOf("yes", "no"), if (st.brushCutter) "yes" else "no", labels = listOf("Add seat cutters", "Stones only")) { st.brushCutter = it == "yes" }
                    }
                }
            }

            // ---------- selected object ----------
            if (sel != null && sc.extra.isNotEmpty()) {
                item { Sec("Group · ${sc.extra.size + 1} selected") }
                item {
                    Controls {
                        Text("Moving in the viewport carries the whole group. These act on every selected object.", color = Forge.Muted, style = MaterialTheme.typography.bodySmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val grp = sc.group
                            Chip("Duplicate group", false) { var s1 = sc; val ids = ArrayList<Long>(); grp.forEach { s1 = s1.add(it.copy(name = it.name + " copy", x = it.x + 3)); ids += s1.sel!! }; st.change(s1.copy(sel = ids.first(), extra = ids.drop(1).toSet())) }
                            Chip("Mirror group X", false) { var s1 = sc; grp.forEach { s1 = s1.add(it.copy(name = it.name + " mirror", x = -it.x, sx = -it.sx, ry = -it.ry, rz = -it.rz)) }; st.change(s1) }
                            Chip("Hide group", false) { st.change(sc.copy(objs = sc.objs.map { if (it.id == sel.id || it.id in sc.extra) it.copy(hidden = true) else it }).select(null)) }
                            Chip("Drop group to floor", false) { val minY = grp.minOf { Studio.boundsOf(worlds[it.id] ?: DoubleArray(0))[1] }; st.change(sc.copy(objs = sc.objs.map { if (it.id == sel.id || it.id in sc.extra) it.copy(y = it.y - minY) else it })) }
                            Chip("∪ Union group", false, color = Forge.Ember) {
                                val parts = grp.filter { it.mat == "metal" }.mapNotNull { o -> worlds[o.id]?.let { o to it } }; if (parts.size < 2) return@Chip
                                val s0 = st.scene
                                run("Fusing ${parts.size} parts") {
                                    val rest = parts.drop(1).map { it.second }
                                    val t = Csg.union(parts[0].second, DoubleArray(rest.sumOf { it.size }).also { o -> var k = 0; rest.forEach { m -> System.arraycopy(m, 0, o, k, m.size); k += m.size } })
                                    var s1 = s0.replace(SObj(parts[0].first.id, parts[0].first.name, "mesh", Studio.ringTag(parts[0].first), baked = Baked(t), mat = "metal", layer = parts[0].first.layer))
                                    parts.drop(1).forEach { s1 = s1.remove(it.first.id) }
                                    s1.select(parts[0].first.id)
                                }
                            }
                            Chip("Delete group", false, color = Forge.Rose) { var s1 = sc; grp.forEach { s1 = s1.remove(it.id) }; st.change(s1.select(null)) }
                            Chip("Clear group", false, color = Forge.Muted) { st.change(sc.copy(extra = emptySet())) }
                        }
                    }
                }
            }
            if (sel != null) {
                item { Sec("Object · ${Studio.label(sel.kind)}") }
                item { ObjectPanel(sel, st) }
                item { Sec("Transform") }
                item { TransformPanel(sel, st) }
                item { Sec("Modifiers") }
                item { ModifierPanel(sel, st) }
                item { Sec("Operations") }
                item {
                    Controls {
                        val others = sc.objs.filter { it.id != sel.id }
                        Label("Boolean with")
                        Choices(listOf("union", "subtract", "intersect"), st.boolOp, labels = listOf("∪ Union", "− Subtract", "∩ Intersect")) { st.boolOp = it }
                        if (others.isEmpty()) Text("Add a second object to combine.", color = Forge.Muted, style = MaterialTheme.typography.bodySmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            others.forEach { o ->
                                Chip(o.name, false, color = if (o.mat == "cutter") Forge.Rose else Forge.Mithril) {
                                    val s0 = st.scene; val wa = worlds[sel.id] ?: return@Chip; val wb = worlds[o.id] ?: return@Chip; val op = st.boolOp; val keep = st.keepCutter
                                    run("Boolean ${op}") {
                                        val t = when (op) { "union" -> Csg.union(wa, wb); "intersect" -> Csg.intersect(wa, wb); else -> Csg.subtract(wa, wb) }
                                        val baked = SObj(sel.id, sel.name, "mesh", Studio.ringTag(sel).ifEmpty { Studio.ringTag(o) }, baked = Baked(t), mat = sel.mat, gem = sel.gem, layer = sel.layer, metal = sel.metal)
                                        val s1 = s0.replace(baked)
                                        if (keep) s1.replace(o.copy(hidden = true)) else s1.remove(o.id).copy(sel = sel.id)
                                    }
                                }
                            }
                        }
                        Choices(listOf("del", "keep"), if (st.keepCutter) "keep" else "del", labels = listOf("Delete the other", "Keep it hidden")) { st.keepCutter = it == "keep" }
                        val cutters = sc.objs.filter { it.mat == "cutter" && !it.hidden }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (sel.mat == "metal" && cutters.isNotEmpty()) Chip("✂ Cut all ${cutters.size} seat cutters", false, color = Forge.Rose) {
                                val s0 = st.scene; var t = worlds[sel.id] ?: return@Chip; val cs = cutters.mapNotNull { c -> worlds[c.id]?.let { c.id to it } }
                                run("Cutting seats") {
                                    // all cutters in one soup: Csg batches the ones that don't touch into single passes
                                    t = Csg.subtract(t, DoubleArray(cs.sumOf { it.second.size }).also { o -> var k = 0; cs.forEach { (_, m) -> System.arraycopy(m, 0, o, k, m.size); k += m.size } })
                                    var s1 = s0.replace(SObj(sel.id, sel.name, "mesh", Studio.ringTag(sel), baked = Baked(t), mat = "metal", layer = sel.layer, metal = sel.metal))
                                    cs.forEach { (id, _) -> s1 = s1.replace(s1.objs.first { it.id == id }.copy(hidden = true)) }
                                    s1
                                }
                            }
                            if (sel.mat == "metal") Chip("◆ Pavé field from this view", false, color = Forge.Mithril) {
                                val t = worlds[sel.id] ?: return@Chip; val b = CamBasis(st.cam, 1f, 1f); val dir = doubleArrayOf(-b.back[0], -b.back[1], -b.back[2])
                                val s0 = st.scene; val cut = st.brushCut; val size = st.brushSize; val gem = st.brushGem; val lift = st.brushLift; val cutters = st.brushCutter
                                run("Laying pavé") {
                                    val gems = Studio.paveField(t, dir, cut, size, 0.15, gem, lift)
                                    var s1 = s0.addAll(gems)
                                    if (cutters) s1 = s1.addAll(gems.map { g -> SObj(0, "Cutter " + g.name.removePrefix("Pavé "), "cutter", mapOf("size" to size, "hole" to 0.5, "depth" to 4.0), s = cut, mat = "cutter", x = g.x, y = g.y, z = g.z, rx = g.rx, ry = g.ry, rz = g.rz, layer = 1) })
                                    s1.copy(sel = sel.id)
                                }
                            }
                            val small = sc.objs.filter { it.mat == "gem" && it.kind == "gem" && !it.hidden && it.mods.isEmpty() && it.n("size") <= 3.5 }
                            if (sel.mat == "metal" && small.size >= 2) Chip("• Raise beads between ${small.size} stones", false, color = Forge.Mithril) {
                                val beads = Studio.paveBeads(small, st.brushLift)
                                if (beads.isEmpty()) Toast.makeText(context, "No stones are close enough to share a bead (gap under 0.6 mm)", Toast.LENGTH_SHORT).show()
                                else { st.change(sc.addAll(beads).copy(sel = sel.id)); Toast.makeText(context, "${beads.size} beads raised. Union them with the metal before casting.", Toast.LENGTH_SHORT).show() }
                            }
                            Chip("Join (no boolean)", false) {
                                val pick = others.filter { it.mat == sel.mat && !it.hidden }
                                if (pick.isEmpty()) return@Chip
                                val t = (listOf(sel) + pick).mapNotNull { worlds[it.id] }.reduce { a, b -> a + b }
                                var s1 = sc.replace(SObj(sel.id, sel.name, "mesh", Studio.ringTag(sel), baked = Baked(t), mat = sel.mat, gem = sel.gem, layer = sel.layer, metal = sel.metal))
                                pick.forEach { s1 = s1.remove(it.id) }
                                st.change(s1.copy(sel = sel.id))
                            }
                            if (sel.mat == "metal") Chip("+ Sprue under this", false) {
                                val b = worlds[sel.id]?.let { Studio.boundsOf(it) } ?: return@Chip
                                val sp = SObj(0, "Sprue", "sprue", mapOf("d" to 2.5, "h" to 6.0, "flare" to 1.6), x = (b[0] + b[3]) / 2, y = b[1] - 6.0 + 0.4, z = (b[2] + b[5]) / 2)
                                st.change(sc.add(sp))
                            }
                            Chip("⇩ Drop onto part below", false) { st.edit(Studio.dropOnto(sel, sc, worlds), false) }
                            Chip("Bake to mesh", false) { worlds[sel.id]?.let { st.change(sc.replace(SObj(sel.id, sel.name, "mesh", Studio.ringTag(sel), baked = Baked(it), mat = sel.mat, gem = sel.gem, layer = sel.layer, metal = sel.metal))) } }
                        }
                        if (others.isNotEmpty()) {
                            Label("Centre over")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                others.forEach { o ->
                                    Chip(o.name, false, small = true, color = Forge.Muted) {
                                        val a = worlds[sel.id]?.let { Studio.boundsOf(it) } ?: return@Chip; val b = worlds[o.id]?.let { Studio.boundsOf(it) } ?: return@Chip
                                        st.edit(sel.copy(x = sel.x + (b[0] + b[3]) / 2 - (a[0] + a[3]) / 2, z = sel.z + (b[2] + b[5]) / 2 - (a[2] + a[5]) / 2), false)
                                    }
                                }
                            }
                        }
                        Text("Boolean results become editable meshes. Union fuses parts into one casting; subtract cuts seats, holes and engraving; intersect keeps only the overlap.", color = Forge.Faint, style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (sel.mat == "gem" && sel.kind == "gem") {
                    item { Sec("Setting this stone") }
                    item {
                        Controls {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(3, 4, 6, 8).forEach { k -> Chip("+ $k prongs", false) { st.change(withKit(sc, sel, Studio.kitOn(sc, sel, "prongs", k, extra = st.clawExtra))) } }
                                Chip("+ Bezel", false) { st.change(withKit(sc, sel, Studio.gemKit(sel, "bezel"))) }
                                Chip("+ Halo", false, color = Forge.Mithril) { st.change(withKit(sc, sel, Studio.gemKit(sel, "halo"))) }
                                Chip("+ Basket", false) { st.change(withKit(sc, sel, Studio.kitOn(sc, sel, "basket", 4, extra = st.clawExtra))) }
                                Chip("+ Gallery", false) { st.change(withKit(sc, sel, Studio.gemKit(sel, "gallery"))) }
                                Chip("+ Seat cutter", false, color = Forge.Rose) { st.change(withKit(sc, sel, Studio.gemKit(sel, "cutter"))) }
                            }
                            SliderRow("Extra claw length to trim at the bench", st.clawExtra, 0.0, 3.0, 0.1) { st.clawExtra = it }
                            Text(if (st.clawExtra > 0) "New claws come out ${fmt(st.clawExtra)} mm longer than finished, so you can cut them down and shape the tips yourself." else "Claws come out at finished length, just over the edge of the stone.", color = Forge.Muted, style = MaterialTheme.typography.bodySmall)
                            val d = Geo3D.gemDims(sel.s.ifEmpty { "round" }, sel.n("size"))
                            Text("Girdle ${f2(d.l)} × ${f2(d.w)} mm · crown ${f2(d.crown)} · pavilion ${f2(d.pav)} mm. Prongs default to ${f2(Geo3D.autoProng(d))} mm.", color = Forge.Muted, style = MaterialTheme.typography.bodySmall, fontFamily = Mono)
                        }
                    }
                }
            }

            // ---------- outliner ----------
            item { Sec("Objects") }
            items(sc.objs, key = { it.id }) { o ->
                val on = o.id == sc.sel || o.id in sc.extra
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 3.dp).fillMaxWidth()
                        .border(1.dp, if (on) Forge.Ember else Forge.Line, SmallPlate)
                        .background(if (on) Forge.Ember.copy(alpha = 0.08f) else Forge.Panel, SmallPlate)
                        .clickable { st.change(sc.select(if (on) null else o.id)) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(when (o.mat) { "gem" -> "◆"; "cutter" -> "✂"; else -> "▣" }, color = when (o.mat) { "gem" -> Forge.Mithril; "cutter" -> Forge.Rose; else -> Forge.Gold }, modifier = Modifier.width(22.dp))
                    Column(Modifier.weight(1f)) {
                        Text(o.name, color = if (o.hidden) Forge.Faint else Forge.Text, style = MaterialTheme.typography.bodyMedium)
                        val wt = worlds[o.id]?.let { kotlin.math.abs(Geo3D.volume(it)) } ?: 0.0
                        Text((when (o.mat) { "metal" -> "${f2(wt / 1000 * METALS[if (o.metal in METALS.indices) o.metal else sc.metal].density)} g · "; "gem" -> "${f2(if (o.kind == "gem") Studio.carats(o.s.ifEmpty { "round" }, o.n("size") * abs(o.sx), o.gem) * Studio.gemPieces(o) else wt / 1000 * GEMS[o.gem].sg / 0.2)} ct · "; else -> "" }) + Studio.label(o.kind) + (if (o.mods.isNotEmpty()) " · " + o.mods.joinToString(" › ") { m -> Studio.MODS.firstOrNull { it.first == m.type }?.second ?: m.type } else ""), color = Forge.Muted, style = MaterialTheme.typography.labelSmall)
                    }
                    if (sc.sel != null && o.id != sc.sel) Text(if (o.id in sc.extra) "⊖" else "⊕", color = Forge.Ember, modifier = Modifier.clickable { st.change(sc.copy(extra = if (o.id in sc.extra) sc.extra - o.id else sc.extra + o.id)) }.padding(8.dp))
                    Text(if (o.hidden) "◌" else "◉", color = Forge.Muted, modifier = Modifier.clickable { st.change(sc.replace(o.copy(hidden = !o.hidden))) }.padding(8.dp))
                    Text(if (o.locked) "🔒" else "🔓", color = Forge.Muted, modifier = Modifier.clickable { st.change(sc.replace(o.copy(locked = !o.locked))) }.padding(8.dp))
                }
            }
            item {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip("Show all", false, small = true) { st.change(sc.copy(objs = sc.objs.map { it.copy(hidden = false) })) }
                    Chip("Hide cutters", false, small = true) { st.change(sc.copy(objs = sc.objs.map { if (it.mat == "cutter") it.copy(hidden = true) else it })) }
                    Chip("Settle on floor", false, small = true) { st.change(Studio.settle(sc)) }
                }
            }
            item {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip("Select all stones", false, small = true) { val ids = sc.objs.filter { it.mat == "gem" }.map { it.id }; if (ids.isNotEmpty()) st.change(sc.copy(sel = ids.first(), extra = ids.drop(1).toSet())) }
                    sel?.let { cur -> Chip("All ${Studio.label(cur.kind)}s", false, small = true) { st.change(sc.copy(extra = sc.objs.filter { it.kind == cur.kind && it.id != cur.id }.map { it.id }.toSet())) } }
                    Chip(if (st.addMode) "Tap adds ✓" else "Tap adds", st.addMode, small = true) { st.addMode = !st.addMode }
                }
            }

            // ---------- export & library ----------
            item { Sec("Export · library") }
            item {
                Controls {
                    SliderRow("Casting shrinkage", st.shrink, 0.0, 4.0, 0.1, "%") { st.shrink = it }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ActionChip("Export metal STL", Forge.Ember) { stlLauncher.launch("telchar-studio.stl") }
                        ActionChip("Export all STL", Forge.Mithril) { stlAll.launch("telchar-studio-all.stl") }
                        ActionChip("Export OBJ for rendering", Forge.Mithril) { objLauncher.launch("telchar-studio.obj") }
                        ActionChip("Import STL / OBJ", Forge.Silver) { importer.launch(arrayOf("*/*")) }
                        ActionChip("Snapshot PNG", Forge.Gold) { snapLauncher.launch("telchar-studio.png") }
                        ActionChip("Share spec sheet", Forge.Mithril) {
                            val text = Studio.specSheet(sc)
                            val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(android.content.Intent.EXTRA_SUBJECT, "Telchar design spec"); putExtra(android.content.Intent.EXTRA_TEXT, text) }
                            runCatching { context.startActivity(android.content.Intent.createChooser(send, "Share spec sheet")) }
                                .onFailure { Toast.makeText(context, "No app to share with", Toast.LENGTH_SHORT).show() }
                        }
                        Chip(if (st.whiteShot) "Product shot: white" else "Product shot: dark", st.whiteShot, small = true, color = Forge.Gold) { st.whiteShot = !st.whiteShot }
                    }
                    Text("Metal STL leaves out stones and cutters and is scaled up by the shrinkage for casting. Print resin at 25–50 µm layers for jewellery. OBJ keeps every part separate with its metal or stone as the material name, ready for Blender, KeyShot or a render app.", color = Forge.Faint, style = MaterialTheme.typography.bodySmall)
                    QuotePanel(stats.grams, stats.gemCount)
                    LibraryPanel(st)
                }
            }
            item { Sec("Bench notes") }
            item {
                Plate(Modifier.padding(horizontal = 16.dp), accent = Forge.Ember) {
                    Eyebrow("Studio workflow", color = Forge.Ember)
                    Spacer(Modifier.height(6.dp))
                    listOf(
                        "Block the piece out with primitives and parts, or start from a template.",
                        "Draw profiles and rails in the sketch pad: revolve for cups and domes, extrude for plates, sweep for custom shanks and tendrils.",
                        "Stack modifiers: arrays for repeats, bend to wrap a flat design round the finger, subdivide and hammer for organic finishes.",
                        "Set stones by tapping the surface in Place gems mode; add prongs, bezels and galleries from the stone's panel.",
                        "Cut seats with the cutters, union everything into one solid, then check walls before exporting.",
                    ).forEach { Bullet(it, Forge.Ember) }
                }
            }
            item {
                var open by remember { mutableStateOf(false) }
                Plate(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).clickable { open = !open }, accent = Forge.Mithril) {
                    Eyebrow(if (open) "Coming from desktop CAD? ▴" else "Coming from desktop CAD? ▾", color = Forge.Mithril)
                    if (open) {
                        Spacer(Modifier.height(6.dp))
                        Text("Where the usual desktop jewellery-CAD commands live here:", color = Forge.Muted, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(4.dp))
                        COMMAND_MAP.forEach { (theirs, ours) ->
                            Row(Modifier.padding(vertical = 2.dp)) {
                                Text(theirs, color = Forge.Text, style = MaterialTheme.typography.bodySmall, fontFamily = Mono, modifier = Modifier.weight(0.42f))
                                Text(ours, color = Forge.Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.58f))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Common desktop CAD commands and where the same job is done in the Studio. */
private val COMMAND_MAP = listOf(
    "BooleanUnion / Difference" to "Operations: Union, Subtract, Intersect, or Cut all seat cutters",
    "Revolve, ExtrudeCrv" to "Sketch pad, then Make Revolve or Extrude",
    "Sweep1 / Sweep2" to "Sketch pad: Ring from profile, Rail sweep",
    "Loft" to "Sketch pad: draw A, then B, then Loft A→B",
    "ArrayLinear / ArrayPolar" to "Modifiers: Linear array, Polar array",
    "ArrayCrv" to "Modifiers: Array on curve, then Use the sketch as curve",
    "FlowAlongSrf / Flow" to "Modifiers: Flow along curve",
    "Bend, Twist, Taper" to "Modifiers of the same names; Bend to ring wraps a flat strip on size",
    "Shell / OffsetSrf solid" to "Modifiers: Shell",
    "Ring / Shank builder" to "Add: Ring shank, with profile, US size and top and bottom widths",
    "Head / Prong builder" to "Select a stone: + Prongs, + Bezel, + Gallery, + Halo, + Basket",
    "Pavé / Gems on surface" to "Operations: Pavé field from this view, or Place gems mode",
    "Prongs / beads on gems" to "Operations: Raise beads between stones",
    "Gems on curve" to "Gem with Array on curve, or the stone brush",
    "Cutter / Seat" to "Select a stone: + Seat cutter, then Cut all",
    "Volume / Weight" to "Readouts: weight in every alloy, two-tone split, stone schedule",
    "Ring resize" to "Readouts: Ring size slider moves the head with the band",
    "Section / ClippingPlane" to "Section view under the viewport",
    "Thickness analysis" to "Walls toggle: red under 0.5 mm",
    "Sculpt / SubD" to "Sculpt mode, Subdivide and Smooth modifiers",
    "Engrave / Text on surface" to "Lettering part with Flow along curve; ring inscriptions from the band's Object panel",
    "Export STL / OBJ" to "Export: metal STL with shrinkage, all STL, OBJ for rendering",
)

private val AXIS_COLORS = listOf(Color(0xFFFF5A5A), Color(0xFF6BE36B), Color(0xFF5AA0FF))
private val CURVE_SET = setOf("revolve", "extrude", "wire", "sweepring", "railsweep", "loft")

private val SKETCH_PRESETS = mapOf(
    "revolve" to listOf(0.0 to 0.0, 3.5 to 0.0, 4.0 to 0.6, 3.6 to 2.4, 2.6 to 3.4, 0.0 to 3.8),
    "extrude" to listOf(0.0 to 6.0, 3.0 to 3.0, 6.0 to 0.0, 3.0 to -3.0, 0.0 to -6.0, -3.0 to -3.0, -6.0 to 0.0, -3.0 to 3.0),
    "wire" to listOf(-8.0 to 0.0, -4.0 to 4.0, 0.0 to 0.0, 4.0 to -4.0, 8.0 to 0.0),
    "sweepring" to listOf(-2.0 to 0.0, 2.0 to 0.0, 2.2 to 0.8, 1.2 to 1.9, 0.0 to 2.2, -1.2 to 1.9, -2.2 to 0.8),
    "loft" to listOf(-3.0 to -3.0, 3.0 to -3.0, 3.0 to 3.0, -3.0 to 3.0),
    "loftB" to List(12) { i -> val a = i * PI / 6; 2.5 * kotlin.math.cos(a) to 2.5 * kotlin.math.sin(a) },
    "railsweep" to listOf(-8.0 to -2.0, -4.0 to 3.0, 1.0 to 1.0, 4.0 to 5.0, 7.0 to 2.0),
)

private fun modeHint(mode: String, sel: SObj?): String = when (mode) {
    "orbit" -> "DRAG ORBIT · PINCH ZOOM · 2-FINGER PAN · TAP SELECT"
    "gem" -> "TAP A METAL SURFACE TO SET A STONE"
    "measure" -> "TAP TWO POINTS TO MEASURE"
    "sculpt" -> if (sel == null) "SELECT A PART, THEN DRAG ON IT TO SCULPT" else "DRAG UP OR DOWN ON ${sel.name.uppercase()} TO SCULPT"
    else -> if (sel == null) "TAP AN OBJECT TO SELECT IT" else if (sel.locked) "${sel.name.uppercase()} IS LOCKED" else "DRAG TO ${mode.uppercase()} ${sel.name.uppercase()}"
}

/** Applies a one-finger drag to the selection. */
private fun dragEdit(o: SObj, mode: String, axis: Int, dx: Float, dy: Float, b: CamBasis): SObj = when (mode) {
    "move" -> {
        val k = b.perPx
        var mx = (b.right[0] * dx - b.up[0] * dy) * k; var my = (b.right[1] * dx - b.up[1] * dy) * k; var mz = (b.right[2] * dx - b.up[2] * dy) * k
        if (axis >= 0) {
            // move along the axis by how far the drag runs along its screen direction
            val ax = doubleArrayOf(0.0, 0.0, 0.0); ax[axis] = 1.0
            val sx = ax[0] * b.right[0] + ax[1] * b.right[1] + ax[2] * b.right[2]; val sy = -(ax[0] * b.up[0] + ax[1] * b.up[1] + ax[2] * b.up[2])
            val l = kotlin.math.sqrt(sx * sx + sy * sy).takeIf { it > 0.05 } ?: 1.0
            val amt = (dx * sx + dy * sy) / l * k / l
            mx = ax[0] * amt; my = ax[1] * amt; mz = ax[2] * amt
        }
        o.copy(x = o.x + mx, y = o.y + my, z = o.z + mz)
    }
    "rotate" -> {
        val a = dx * 0.5
        when (axis) { 0 -> o.copy(rx = wrap(o.rx + dy * 0.5)); 2 -> o.copy(rz = wrap(o.rz - a)); else -> o.copy(ry = wrap(o.ry + a)) }
    }
    "scale" -> {
        val f = exp(-dy * 0.004 + dx * 0.004)
        when (axis) { 0 -> o.copy(sx = (o.sx * f).coerceIn(-20.0, 20.0)); 1 -> o.copy(sy = (o.sy * f).coerceIn(-20.0, 20.0)); 2 -> o.copy(sz = (o.sz * f).coerceIn(-20.0, 20.0))
            else -> o.copy(sx = (o.sx * f).coerceIn(-20.0, 20.0), sy = (o.sy * f).coerceIn(-20.0, 20.0), sz = (o.sz * f).coerceIn(-20.0, 20.0)) }
    }
    else -> o
}

private fun segPx(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
    val abx = bx - ax; val aby = by - ay; val l2 = abx * abx + aby * aby
    val t = if (l2 == 0f) 0f else (((px - ax) * abx + (py - ay) * aby) / l2).coerceIn(0f, 1f)
    return kotlin.math.hypot(px - (ax + abx * t), py - (ay + aby * t))
}

private fun wrap(d: Double): Double { var x = d % 360; if (x > 180) x -= 360; if (x < -180) x += 360; return x }

private fun frame(cam: Cam, sc: Scene, worlds: Map<Long, DoubleArray>?, only: SObj?): Cam {
    val list = (if (only != null) listOf(only) else sc.objs.filter { !it.hidden }).map { worlds?.get(it.id) ?: runCatching { Studio.world(it) }.getOrDefault(DoubleArray(0)) }.filter { it.isNotEmpty() }
    if (list.isEmpty()) return cam
    val b = Studio.boundsOf(list.reduce { a, c -> a + c })
    val diag = kotlin.math.sqrt((b[3] - b[0]) * (b[3] - b[0]) + (b[4] - b[1]) * (b[4] - b[1]) + (b[5] - b[2]) * (b[5] - b[2]))
    return cam.copy(tx = (b[0] + b[3]) / 2, ty = (b[1] + b[4]) / 2, tz = (b[2] + b[5]) / 2, dist = max(12.0, diag * 2.0), user = true)
}

private fun addNew(sc: Scene, kind: String, pts: List<Pair<Double, Double>> = emptyList()): Scene {
    val count = sc.objs.count { it.kind == kind } + 1
    val mat = when (kind) { "gem" -> "gem"; "cutter" -> "cutter"; else -> "metal" }
    val s = when (kind) { "plate" -> "oval"; "shank" -> "comfort"; "gem", "bezel", "gallery", "cutter" -> "round"; "text" -> "LOVE"; else -> "" }
    var o = SObj(0, "${Studio.label(kind)} $count", kind, s = s, pts = pts, mat = mat)
    if (kind in setOf("torus", "jumpring", "shank", "rope", "beadwire", "sweepring")) o = o.copy(z = 0.0)
    o = if (mat == "metal") Studio.drop(o) else o.copy(y = 6.0)
    // place new parts beside the current selection rather than inside it
    sc.selected?.let { cur -> val w = runCatching { Studio.boundsOf(Studio.world(cur)) }.getOrNull(); if (w != null && kind !in setOf("gem", "prong", "cutter", "bead")) o = o.copy(x = w[3] + 4 + (Studio.boundsOf(Studio.world(o)).let { (it[3] - it[0]) / 2 })) }
    return sc.add(o)
}

/** Adds a stone's kit and selects the stone with its kit as a group, so they move together. */
private fun withKit(sc: Scene, gem: SObj, kit: List<SObj>): Scene {
    val s1 = sc.addAll(kit); val ids = s1.objs.takeLast(kit.size).map { it.id }
    return s1.copy(sel = gem.id, extra = sc.extra + ids)
}

private fun placeGem(sc: Scene, hit: Studio.Hit, st: StudioState): Scene {
    val d = Geo3D.gemDims(st.brushCut, st.brushSize)
    val (rx, ry, rz) = Studio.alignY(hit.n)
    val off = d.girdle + st.brushLift
    val p = doubleArrayOf(hit.p[0] + hit.n[0] * off, hit.p[1] + hit.n[1] * off, hit.p[2] + hit.n[2] * off)
    val n = sc.objs.count { it.kind == "gem" } + 1
    val g = SObj(0, "Stone $n", "gem", mapOf("size" to st.brushSize), s = st.brushCut, mat = "gem", gem = st.brushGem, x = p[0], y = p[1], z = p[2], rx = rx, ry = ry, rz = rz, layer = 1)
    var s = sc.add(g)
    val placed = s.selected!!
    return if (st.brushCutter) withKit(s, placed, Studio.gemKit(placed, "cutter").map { it.copy(name = "Cutter $n") }) else s.copy(sel = placed.id)
}

@OptIn(ExperimentalLayoutApi::class)
/** Pick a style and dial it in: every change rebuilds a clean, seated, cast-ready scene that stays fully editable. */
@Composable
private fun ConfigPanel(st: StudioState) {
    var cfg by remember { mutableStateOf(Config(alloy = st.scene.metal)) }
    var touched by remember { mutableStateOf(false) }
    fun set(n: Config) { touched = true; cfg = n }
    LaunchedEffect(cfg) {
        if (!touched) return@LaunchedEffect
        delay(250)
        val built = withContext(Dispatchers.Default) { runCatching { Csg.deep { Configurator.build(cfg) } }.getOrNull() }
        if (built != null) st.change(built, coalesce = true)
    }
    val c = cfg
    val ring = c.style != "pendant"; val stone = c.style in listOf("solitaire", "halo", "trilogy", "pendant")
    val flat = c.style in listOf("band", "eternity")
    Controls {
        Text("Choose a style and shape it. Each change rebuilds the piece with claws seated into the band, stones facing out and checks run. Undo steps back; everything stays editable below. Nothing changes until you touch a control.", color = Forge.Muted, style = MaterialTheme.typography.bodySmall)
        Label("Style")
        Choices(Configurator.STYLES.map { it.first }, c.style, labels = Configurator.STYLES.map { it.second }) { k ->
            set(when (k) {
                "solitaire" -> c.copy(style = k, wTop = 2.6, wBot = 2.0, tTop = 1.8, tBot = 1.5, size = 6.5, claws = 6)
                "halo" -> c.copy(style = k, wTop = 2.4, wBot = 2.0, size = 6.0, claws = 4)
                "trilogy" -> c.copy(style = k, wTop = 2.8, wBot = 2.0, tTop = 1.9, size = 5.5, claws = 4)
                "eternity" -> c.copy(style = k, wTop = 3.0, tTop = 2.0, profile = "flat")
                "band" -> c.copy(style = k, wTop = 4.0, tTop = 1.7, profile = "flat", texture = "hammer")
                "pendant" -> c.copy(style = k, cut = "cabochon", size = 12.0, texture = "none")
                else -> c.copy(style = k)
            })
        }
        Label("Metal")
        Choices(METALS.map { it.name }, METALS[c.alloy.coerceIn(0, METALS.lastIndex)].name) { n -> set(c.copy(alloy = METALS.indexOfFirst { it.name == n })) }
        if (ring) {
            Label("Band")
            SliderRow("Ring size (US)", c.us, 3.0, 13.0, 0.25, "") { set(c.copy(us = it)) }
            Choices(Geo3D.PROFILES3.keys.toList(), c.profile) { set(c.copy(profile = it)) }
            SliderRow("Width at top", c.wTop, 1.4, if (c.style == "band") 10.0 else 6.0, 0.1) { set(c.copy(wTop = it)) }
            if (!flat) SliderRow("Width at base", c.wBot, 1.4, 6.0, 0.1) { set(c.copy(wBot = it)) }
            SliderRow("Thickness at top", c.tTop, 1.0, 3.5, 0.05) { set(c.copy(tTop = it)) }
            if (!flat) SliderRow("Thickness at base", c.tBot, 1.0, 3.5, 0.05) { set(c.copy(tBot = it)) }
            Label("Finish")
            Choices(Configurator.TEXTURES.map { it.first }, c.texture, labels = Configurator.TEXTURES.map { it.second }) { set(c.copy(texture = it)) }
            if (c.texture != "none") SliderRow("Texture depth", c.textureDepth, 0.03, 0.3, 0.01) { set(c.copy(textureDepth = it)) }
            TextRowKeyed(8_800_001, "Inscription inside", c.inscription) { set(c.copy(inscription = it.take(30))) }
        }
        if (stone) {
            Label(if (c.style == "trilogy") "Centre stone" else "Stone")
            Choices(Studio.CUTS, c.cut) { set(c.copy(cut = it)) }
            SliderRow("Size (length)", c.size, 3.0, if (c.style == "pendant") 20.0 else 12.0, 0.1) { set(c.copy(size = it)) }
            Choices(GEMS.map { it.name }, GEMS[c.gem].name) { n -> set(c.copy(gem = GEMS.indexOfFirst { it.name == n })) }
        }
        if (stone && c.style != "pendant") {
            Label("Setting")
            Choices(listOf("claws", "bezel", "basket"), c.setting, labels = listOf("Claws", "Bezel", "Basket")) { set(c.copy(setting = it)) }
            if (c.setting != "bezel") {
                Choices(listOf("3", "4", "6", "8"), c.claws.toString()) { set(c.copy(claws = it.toInt())) }
                SliderRow("Claw radius (0 = auto)", c.clawR, 0.0, 1.0, 0.05) { set(c.copy(clawR = it)) }
                SliderRow("Extra claw length to trim", c.clawExtra, 0.0, 3.0, 0.1) { set(c.copy(clawExtra = it)) }
            }
            if (c.setting == "claws") Choices(listOf("on", "off"), if (c.gallery) "on" else "off", labels = listOf("Gallery rail", "No rail")) { set(c.copy(gallery = it == "on")) }
            SliderRow("Height over the band", c.lift, 0.3, 3.0, 0.1) { set(c.copy(lift = it)) }
        }
        if (c.style == "trilogy") {
            Label("Side stones")
            Choices(Studio.CUTS, c.sideCut) { set(c.copy(sideCut = it)) }
            SliderRow("Size", c.sideSize, 2.0, 9.0, 0.1) { set(c.copy(sideSize = it)) }
            SliderRow("Spacing angle", c.sideAngle, 12.0, 50.0, 1.0, "°") { set(c.copy(sideAngle = it)) }
            Choices(GEMS.map { it.name }, GEMS[c.sideGem].name) { n -> set(c.copy(sideGem = GEMS.indexOfFirst { it.name == n })) }
        }
        if (c.style == "eternity") {
            Label("Stones")
            Choices(listOf("round", "princess", "asscher", "cushion"), c.cut) { set(c.copy(cut = it)) }
            SliderRow("Stone size", c.eterSize, 1.3, 4.0, 0.05) { set(c.copy(eterSize = it)) }
            Choices(GEMS.map { it.name }, GEMS[c.gem].name) { n -> set(c.copy(gem = GEMS.indexOfFirst { it.name == n })) }
            Choices(listOf("360", "270", "180"), c.eterSpread.toInt().toString(), labels = listOf("Full", "Three-quarter", "Half")) { set(c.copy(eterSpread = it.toDouble())) }
        }
        if (c.style == "pendant") { Label("Back plate"); Choices(Studio.PLATES, c.shapeOutline) { set(c.copy(shapeOutline = it)) } }
    }
}

@Composable
private fun ObjectPanel(o: SObj, st: StudioState) {
    Controls {
        TextRowKeyed(o.id, "Name", o.name) { st.edit(o.copy(name = it.ifBlank { o.name })) }
        Label("Material")
        Choices(listOf("metal", "gem", "cutter"), o.mat, labels = listOf("▣ Metal", "◆ Stone", "✂ Cutter")) { st.edit(o.copy(mat = it), false) }
        if (o.mat == "gem") Choices(GEMS.map { it.name }, GEMS[o.gem].name) { n -> st.edit(o.copy(gem = GEMS.indexOfFirst { it.name == n }), false) }
        if (o.mat == "metal") {
            Label("Alloy · two-tone")
            Choices(listOf("scene") + METALS.map { it.name }, if (o.metal in METALS.indices) METALS[o.metal].name else "scene", labels = listOf("Same as piece") + METALS.map { it.name }) { n -> st.edit(o.copy(metal = METALS.indexOfFirst { it.name == n }), false) }
        }
        when (o.kind) {
            "gem", "bezel", "gallery", "cutter" -> { Label("Cut"); Choices(Studio.CUTS, o.s.ifEmpty { "round" }) { st.edit(o.copy(s = it), false) } }
            "plate" -> { Label("Shape"); Choices(Studio.PLATES, o.s.ifEmpty { "oval" }) { st.edit(o.copy(s = it), false) } }
            "shank" -> {
                Label("Profile"); Choices(Geo3D.PROFILES3.keys.toList(), o.s.ifEmpty { "D-shape" }) { st.edit(o.copy(s = it), false) }
                val context = LocalContext.current
                // weight target: computed on request so the panel stays light on big scenes
                var target by remember(o.id) { mutableStateOf(-1.0) }
                if (target < 0) Chip("⚖ Fit the band to a target weight…", false, color = Forge.Gold) { target = (Studio.metalGrams(st.scene) * 10).roundToInt() / 10.0 }
                else {
                    SliderRow("Target weight of the piece", target, 0.5, max(30.0, target * 2), 0.1, "g") { target = it }
                    Chip("⚖ Fit band thickness to ${f1(target)} g", false, color = Forge.Gold) {
                        val fit = Studio.fitShankToWeight(st.scene, o, target)
                        if (fit == null) Toast.makeText(context, "Can't reach that weight with the band between 1 and 4 mm thick", Toast.LENGTH_LONG).show()
                        else { st.edit(fit, false); Toast.makeText(context, "Band now ${f2(fit.n("tTop"))} mm at the top, ${f2(fit.n("tBot"))} mm at the base", Toast.LENGTH_SHORT).show() }
                    }
                }
            }
            "text" -> TextRowKeyed(o.id + 7_000_000, "Text", o.s) { st.edit(o.copy(s = it)) }
        }
        Studio.params(o.kind).forEach { p ->
            SliderRow(p.label, o.n(p.key), p.min, p.max, p.step, p.unit) { st.edit(o.with(p.key, it)) }
        }
        if (o.mat == "metal" && Studio.ringUs(o) != null) {
            Label("Inscription inside the band")
            TextRowKeyed(o.id + 9_000_000, "Words", st.inscribe) { st.inscribe = it.take(40) }
            Chip("✎ Engrave inside", false, color = Forge.Rose) {
                Studio.inscription(o, st.inscribe.ifBlank { "FOREVER" })?.let { c -> st.change(st.scene.add(c).select(o.id)) }
            }
            Text("Adds the lettering as a cutter round the palm side of the band, 0.3 mm deep, sized to the band's width. Then use Cut all seat cutters. Machine engravers cut 0.2–0.3 mm; anything shallower wears away.", color = Forge.Muted, style = MaterialTheme.typography.bodySmall)
        }
        if (o.kind == "gem") {
            val cut = o.s.ifEmpty { "round" }; val ct = Studio.carats(cut, o.n("size"), o.gem)
            SliderRow("Carat weight", (ct * 100).roundToInt() / 100.0, 0.005, 10.0, 0.01, "ct") { c -> st.edit(o.with("size", Studio.sizeForCarats(cut, max(0.005, c), o.gem))) }
        }
        if (o.kind == "sprue") Text("Sprues feed molten metal into the mould. Put the flared end on the thickest part of the piece so it fills last-to-first without porosity; it counts toward weight until you cut it off.", color = Forge.Muted, style = MaterialTheme.typography.bodySmall)
        if (o.kind == "shank") Text("US ${fmt(o.n("us"))} · inside Ø ${f2(Geo3D.ringId(o.n("us")))} mm", color = Forge.Muted, style = MaterialTheme.typography.bodySmall, fontFamily = Mono)
        if (o.kind == "mesh") Text("A baked mesh of ${"%,d".format((o.baked?.t?.size ?: 0) / 9)} triangles. Move, rotate, scale and add modifiers as usual.", color = Forge.Muted, style = MaterialTheme.typography.bodySmall)
        NOTES[o.kind]?.let { Plate(accent = Forge.Mithril) { Eyebrow("At the bench", color = Forge.Mithril); Spacer(Modifier.height(4.dp)); Text(it, color = Forge.Text, style = MaterialTheme.typography.bodySmall) } }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val sc = st.scene
            Chip("Duplicate", false) { st.change(sc.add(o.copy(name = o.name + " copy", x = o.x + 2))) }
            Chip("Mirror copy X", false) { st.change(sc.add(o.copy(name = o.name + " mirror", x = -o.x, sx = -o.sx, ry = -o.ry, rz = -o.rz))) }
            Chip("Drop to floor", false) { st.edit(Studio.drop(o), false) }
            Chip("Centre", false) { st.edit(o.copy(x = 0.0, z = 0.0), false) }
            Chip("Delete", false, color = Forge.Rose) { st.change(sc.remove(o.id)) }
        }
    }
}

@Composable
private fun TransformPanel(o: SObj, st: StudioState) {
    Controls {
        Label("Nudge")
        Nudge("X", o.x, 0.1, AXIS_COLORS[0]) { st.edit(o.copy(x = it), false) }
        Nudge("Y", o.y, 0.1, AXIS_COLORS[1]) { st.edit(o.copy(y = it), false) }
        Nudge("Z", o.z, 0.1, AXIS_COLORS[2]) { st.edit(o.copy(z = it), false) }
        Nudge("Spin Y", o.ry, 5.0, Forge.Ember, unit = "°") { st.edit(o.copy(ry = wrap(it)), false) }
        SliderRow("Position X", o.x, -60.0, 60.0, 0.05) { st.edit(o.copy(x = it)) }
        SliderRow("Position Y", o.y, -60.0, 60.0, 0.05) { st.edit(o.copy(y = it)) }
        SliderRow("Position Z", o.z, -60.0, 60.0, 0.05) { st.edit(o.copy(z = it)) }
        SliderRow("Rotate X", o.rx, -180.0, 180.0, 1.0, "°") { st.edit(o.copy(rx = it)) }
        SliderRow("Rotate Y", o.ry, -180.0, 180.0, 1.0, "°") { st.edit(o.copy(ry = it)) }
        SliderRow("Rotate Z", o.rz, -180.0, 180.0, 1.0, "°") { st.edit(o.copy(rz = it)) }
        val u = (abs(o.sx) + abs(o.sy) + abs(o.sz)) / 3
        SliderRow("Scale (uniform)", u, 0.05, 6.0, 0.01, "×") { k -> val f = k / max(1e-6, u); st.edit(o.copy(sx = o.sx * f, sy = o.sy * f, sz = o.sz * f)) }
        SliderRow("Scale X", o.sx, -6.0, 6.0, 0.01, "×") { st.edit(o.copy(sx = if (abs(it) < 0.01) 0.01 else it)) }
        SliderRow("Scale Y", o.sy, -6.0, 6.0, 0.01, "×") { st.edit(o.copy(sy = if (abs(it) < 0.01) 0.01 else it)) }
        SliderRow("Scale Z", o.sz, -6.0, 6.0, 0.01, "×") { st.edit(o.copy(sz = if (abs(it) < 0.01) 0.01 else it)) }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip("Reset rotation", false, small = true) { st.edit(o.copy(rx = 0.0, ry = 0.0, rz = 0.0), false) }
            Chip("Reset scale", false, small = true) { st.edit(o.copy(sx = 1.0, sy = 1.0, sz = 1.0), false) }
            Chip("Snap 90°", false, small = true) {
                val snap = { a: Double -> (a / 90).roundToInt() * 90.0 }
                st.edit(o.copy(rx = snap(o.rx), ry = snap(o.ry), rz = snap(o.rz)), false)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModifierPanel(o: SObj, st: StudioState) {
    Controls {
        o.mods.forEachIndexed { i, m ->
            Plate(accent = Forge.Mithril, padding = 12.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(Studio.MODS.firstOrNull { it.first == m.type }?.second ?: m.type, color = if (m.on) Forge.Text else Forge.Faint, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    fun set(n: Mod?) { val l = o.mods.toMutableList(); if (n == null) l.removeAt(i) else l[i] = n; st.edit(o.copy(mods = l), n != null && n.type == m.type && n.on == m.on && n.axis == m.axis) }
                    Text(if (m.on) "on" else "off", color = Forge.Ember, modifier = Modifier.clickable { set(m.copy(on = !m.on)) }.padding(6.dp))
                    if (i > 0) Text("▲", color = Forge.Muted, modifier = Modifier.clickable { val l = o.mods.toMutableList(); l.add(i - 1, l.removeAt(i)); st.edit(o.copy(mods = l), false) }.padding(6.dp))
                    Text("✕", color = Forge.Rose, modifier = Modifier.clickable { set(null) }.padding(6.dp))
                }
                MOD_NOTES[m.type]?.let { Text(it, color = Forge.Muted, style = MaterialTheme.typography.bodySmall) }
                if (m.type == "alongpath" || m.type == "flow") Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Chip("Use the sketch as curve", false, small = true, color = Forge.Mithril) { st.edit(o.copy(path = st.sketch), false) }
                    Text(if (o.path.size >= 2) "${o.path.size} points set" else "No curve yet: draw one in the sketch pad", color = Forge.Muted, style = MaterialTheme.typography.labelSmall)
                }
                if (m.type in setOf("array", "polar", "mirror", "twist", "taper")) Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("X", "Y", "Z").forEachIndexed { k, l -> Chip(l, m.axis == k, small = true, color = AXIS_COLORS[k]) { val ms = o.mods.toMutableList(); ms[i] = m.copy(axis = k); st.edit(o.copy(mods = ms), false) } }
                }
                Studio.modParams(m).forEachIndexed { k, (label, range, step) ->
                    val value = when (k) { 0 -> m.a; 1 -> m.b; else -> m.c }
                    SliderRow(label, value, range.first, range.second, step, "") { nv ->
                        val ms = o.mods.toMutableList(); ms[i] = when (k) { 0 -> m.copy(a = nv); 1 -> m.copy(b = nv); else -> m.copy(c = nv) }; st.edit(o.copy(mods = ms))
                    }
                }
            }
        }
        Label("Add modifier")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Studio.MODS.forEach { (k, l) -> Chip("+ $l", false, small = true) { st.edit(o.copy(mods = o.mods + Studio.newMod(k)), false) } }
        }
        if (o.mods.isNotEmpty()) Chip("Apply all modifiers", false, color = Forge.Ember) {
            val t = Studio.local(o)
            st.edit(o.copy(kind = "mesh", baked = Baked(t), mods = emptyList(), p = Studio.ringTag(o.copy(x = 0.0, y = 0.0, z = 0.0))), false)
        }
    }
}

@Composable
private fun Nudge(label: String, value: Double, step: Double, color: Color, unit: String = "mm", onChange: (Double) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, color = color, style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(52.dp))
        Text("${f2(value)} $unit", color = Forge.Text, style = MaterialTheme.typography.labelMedium, fontFamily = Mono, modifier = Modifier.width(92.dp))
        Chip("−${fmt(step * 10)}", false, small = true) { onChange(value - step * 10) }
        Chip("−${fmt(step)}", false, small = true) { onChange(value - step) }
        Chip("+${fmt(step)}", false, small = true) { onChange(value + step) }
        Chip("+${fmt(step * 10)}", false, small = true) { onChange(value + step * 10) }
    }
}

@Composable
private fun QuotePanel(grams: Double, stones: Int) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("telchar_studio", Context.MODE_PRIVATE) }
    var price by remember { mutableStateOf(prefs.getFloat("price", 0f).toDouble()) }
    var stone by remember { mutableStateOf(prefs.getFloat("stone", 0f).toDouble()) }
    var labour by remember { mutableStateOf(prefs.getFloat("labour", 0f).toDouble()) }
    var markup by remember { mutableStateOf(prefs.getFloat("markup", 0f).toDouble()) }
    fun save() = prefs.edit().putFloat("price", price.toFloat()).putFloat("stone", stone.toFloat()).putFloat("labour", labour.toFloat()).putFloat("markup", markup.toFloat()).apply()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Label("Quote")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MoneyField("Metal /g", price, Modifier.weight(1f)) { price = it; save() }
            MoneyField("Per stone", stone, Modifier.weight(1f)) { stone = it; save() }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MoneyField("Labour", labour, Modifier.weight(1f)) { labour = it; save() }
            MoneyField("Markup %", markup, Modifier.weight(1f)) { markup = it; save() }
        }
        val metalCost = grams * 1.08 * price; val stoneCost = stones * stone
        val total = (metalCost + stoneCost + labour) * (1 + markup / 100)
        if (total > 0) Readout("Quote: metal (+8% casting loss) ${f2(metalCost)} · stones ${f2(stoneCost)} · labour ${f2(labour)}", f2(total), big = true, modifier = Modifier.fillMaxWidth())
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LibraryPanel(st: StudioState) {
    var items by remember { mutableStateOf(st.store.library()) }
    var name by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Label("Design library")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TextRow("Design name", name, Modifier.weight(1f)) { name = it }
        }
        ActionChip("Save to library", Forge.Ember) {
            val n = name.ifBlank { "Design ${items.size + 1}" }
            items = listOf(n to Studio.toJson(st.scene)) + items.filter { it.first != n }
            st.store.writeLibrary(items)
        }
        items.forEach { (n, js) ->
            Row(
                Modifier.fillMaxWidth().border(1.dp, Forge.Line, SmallPlate).background(Forge.Panel, SmallPlate).padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(n, color = Forge.Text, modifier = Modifier.weight(1f))
                Text("Open", color = Forge.Ember, modifier = Modifier.clickable { st.change(Studio.fromJson(js)) }.padding(6.dp))
                Text("✕", color = Forge.Rose, modifier = Modifier.clickable { items = items.filter { it.first != n }; st.store.writeLibrary(items) }.padding(6.dp))
            }
        }
    }
}

@Composable
private fun TextRowKeyed(key: Long, label: String, value: String, onChange: (String) -> Unit) {
    androidx.compose.runtime.key(key) { TextRow(label, value, Modifier, onChange) }
}

@Composable
internal fun Chip(text: String, on: Boolean, enabled: Boolean = true, small: Boolean = false, color: Color = Forge.Ember, onClick: () -> Unit) {
    val c = if (!enabled) Forge.Faint else if (on) color else Forge.Muted
    Text(
        text,
        style = if (small) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge,
        color = if (on) color else if (enabled && color != Forge.Ember) color.copy(alpha = 0.9f) else c,
        modifier = Modifier
            .border(1.dp, if (on) color else Forge.Line, SmallPlate)
            .background(if (on) color.copy(alpha = 0.12f) else Forge.Panel.copy(alpha = 0.85f), SmallPlate)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = if (small) 8.dp else 11.dp, vertical = if (small) 6.dp else 9.dp),
    )
}

