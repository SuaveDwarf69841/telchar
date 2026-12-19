package com.telchar.codex.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.telchar.codex.ui.LocalCodex
import com.telchar.codex.ui.LocalProgress
import com.telchar.codex.ui.theme.Forge
import com.telchar.codex.ui.theme.Mono
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Bench feel: instant feedback for every checked step (anvil tink, haptic tick, spark burst), a heat combo that
 * builds while you keep striking and cools quietly, and a maker's seal when every step of a guide is checked.
 * Settings live in their own prefs ("telchar_feel"). Keep in step with web/fx.js.
 */
object BenchFeelPrefs {
    var sound by mutableStateOf(true)
    var buzz by mutableStateOf(true)
    var calm by mutableStateOf(false)
    private var prefs: android.content.SharedPreferences? = null
    fun load(c: Context) {
        val p = c.getSharedPreferences("telchar_feel", Context.MODE_PRIVATE).also { prefs = it }
        sound = p.getBoolean("sound", true); buzz = p.getBoolean("buzz", true)
        // Calm by default when the system asks for less animation.
        val sysCalm = Settings.Global.getFloat(c.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        calm = p.getBoolean("calm", sysCalm)
    }
    fun save() { prefs?.edit()?.putBoolean("sound", sound)?.putBoolean("buzz", buzz)?.putBoolean("calm", calm)?.apply() }
}

/** A short synthesised anvil tink: three inharmonic partials of a struck bar. No audio assets. */
object Anvil {
    private const val RATE = 22050
    fun tink(level: Int, big: Boolean = false) {
        if (!BenchFeelPrefs.sound) return
        Thread {
            runCatching {
                val secs = if (big) 1.2 else 0.32
                val n = (RATE * secs).toInt()
                val base = 1180.0 * 1.06.pow(level - 1)
                val gain = if (big) 0.22 else 0.13
                val pcm = ShortArray(n) { i ->
                    val t = i.toDouble() / RATE
                    val v = sin(2 * PI * base * t) * exp(-t * 9 / secs) +
                        0.45 * sin(2 * PI * base * 2.76 * t) * exp(-t * 20 / secs) +
                        0.2 * sin(2 * PI * base * 5.4 * t) * exp(-t * 40 / secs)
                    (v * gain * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
                }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(n * 2).build()
                track.write(pcm, 0, n); track.play()
                Thread.sleep((secs * 1000).toLong() + 100); track.release()
            }
        }.start()
    }
}

private val HeatNames = listOf("", "Warm", "Cherry red", "Orange heat", "Yellow heat", "White heat")
private val HeatColors = listOf(Forge.Faint, Color(0xFFE0553A), Color(0xFFE0553A), Color(0xFFFF8A3D), Color(0xFFFFC35A), Color(0xFFFFF1D6))
private const val HEAT_WINDOW = 90_000L

/** Put this next to SystemAlerts() in the root Box of TelcharApp. */
@Composable
fun BoxScope.BenchFeel() {
    val codex = LocalCodex.current
    val progress = LocalProgress.current
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    LaunchedEffect(Unit) { BenchFeelPrefs.load(context) }
    val steps by progress.stepChecks
    var last by remember { mutableStateOf(steps) }
    var heat by remember { mutableIntStateOf(0) }
    var lastStrike by remember { mutableLongStateOf(0L) }
    var burst by remember { mutableIntStateOf(0) }
    var sealFor by remember { mutableStateOf<String?>(null) }
    var crateToast by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { Crates.load(context) }

    LaunchedEffect(steps) {
        val added = steps - last
        last = steps
        val id = added.singleOrNull() ?: return@LaunchedEffect      // ignore bulk restores and unchecks
        val now = System.currentTimeMillis()
        heat = if (now - lastStrike < HEAT_WINDOW) minOf(5, heat + 1) else 1
        lastStrike = now
        Anvil.tink(heat)
        if (BenchFeelPrefs.buzz) haptics.performHapticFeedback(if (heat >= 4) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
        burst++
        val tech = codex.technique(id.substringBefore('#'))
        if (tech != null && tech.steps.size > 1 && tech.steps.indices.all { "${tech.id}#$it" in steps }) {
            sealFor = tech.title; Anvil.tink(5, big = true)
            if (Crates.firstSeal(tech.id)) crateToast = "First time through this guide"
        }
    }
    // A cleared day of daily quests earns a crate too.
    val daily by progress.daily
    LaunchedEffect(daily.size) { if (Crates.dailyCleared(daily.size)) crateToast = "Daily quests cleared" }
    crateToast?.let { why ->
        LaunchedEffect(why) { delay(3200); crateToast = null }
        Box(Modifier.align(Alignment.TopCenter).padding(top = 120.dp, start = 24.dp, end = 24.dp)) {
            SystemWindow("System") { Text("Spark crate earned", color = Color.White); Text("${why.uppercase()} · OPEN IT IN THE HALL", style = MaterialTheme.typography.labelSmall, color = Forge.Muted) }
        }
    }
    Crates.opening?.let { CrateOverlay(it) }
    // Cool quietly: after the window the gauge just fades. Nothing is lost and nothing says so.
    LaunchedEffect(lastStrike) { if (lastStrike > 0) { delay(HEAT_WINDOW); heat = 0 } }

    // Heat gauge, top right, shown once a rhythm starts.
    AnimatedVisibility(heat >= 2, Modifier.align(Alignment.TopEnd).padding(top = 14.dp, end = 14.dp), enter = fadeIn(), exit = fadeOut()) {
        val c = HeatColors[heat.coerceIn(0, 5)]
        val cool = remember(lastStrike) { Animatable(1f) }
        LaunchedEffect(lastStrike) { cool.animateTo(0f, tween(HEAT_WINDOW.toInt(), easing = LinearEasing)) }
        Column(Modifier.background(Color(0xEB090C10)).border(1.dp, c)) {
            Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(HeatNames[heat.coerceIn(0, 5)].uppercase(), color = c, fontFamily = Mono, fontSize = 11.sp, letterSpacing = 0.6.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (i in 1..5) Box(Modifier.size(6.dp, 10.dp).background(if (i <= heat) c else Forge.Line))
                }
            }
            Box(Modifier.fillMaxWidth(cool.value).height(2.dp).background(c))
        }
    }

    // Spark burst under the gauge on each strike (skipped in calm mode).
    if (burst > 0 && !BenchFeelPrefs.calm) {
        val t = remember(burst) { Animatable(0f) }
        val seeds = remember(burst) { List(10 + heat * 3) { Random.nextFloat() to Random.nextFloat() } }
        LaunchedEffect(burst) { t.animateTo(1f, tween(650)) }
        Canvas(Modifier.align(Alignment.TopEnd).padding(top = 30.dp, end = 60.dp).size(1.dp)) {
            val p = t.value
            seeds.forEach { (a, d) ->
                val ang = -PI / 2 + (a - 0.5) * PI * 1.5
                val dist = (30 + d * (if (heat >= 4) 90 else 55)) * density
                val pos = Offset((cos(ang) * dist * p).toFloat(), (sin(ang) * dist * p + 30 * density * p * p).toFloat())
                val (core, halo) = Crates.sparkColors(heat >= 4)
                val col = core
                drawCircle(halo.copy(alpha = (1 - p) * 0.35f), 5f * density, pos)
                drawCircle(col.copy(alpha = 1 - p), 1.6f * density, pos)
            }
        }
    }

    // Maker's seal for a finished guide.
    sealFor?.let { title ->
        val s = remember(title) { Animatable(if (BenchFeelPrefs.calm) 1f else 2.4f) }
        LaunchedEffect(title) { s.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow)); delay(4200); sealFor = null }
        Column(
            Modifier.fillMaxSize().background(Color(0xF0050709)).clickable { sealFor = null },
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Canvas(Modifier.size(150.dp).scale(s.value)) {
                val w = size.width
                fun hex(r: Float) = Path().apply {
                    for (i in 0..5) { val a = PI / 3 * i - PI / 2; val x = w / 2 + r * cos(a).toFloat(); val y = w / 2 + r * sin(a).toFloat(); if (i == 0) moveTo(x, y) else lineTo(x, y) }
                    close()
                }
                val dash = Stroke(1.5.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 10f)))
                fun star(r: Float, inner: Float) = Path().apply {
                    for (i in 0..15) { val a = PI / 8 * i - PI / 2; val rr = if (i % 2 == 0) r else inner; val x = w / 2 + rr * cos(a).toFloat(); val y = w / 2 + rr * sin(a).toFloat(); if (i == 0) moveTo(x, y) else lineTo(x, y) }
                    close()
                }
                fun shield(k: Float) = Path().apply {
                    val c = w / 2; moveTo(c, c - 0.43f * w * k); lineTo(c + 0.38f * w * k, c - 0.32f * w * k); lineTo(c + 0.38f * w * k, c - 0.03f * w * k)
                    quadraticBezierTo(c + 0.38f * w * k, c + 0.3f * w * k, c, c + 0.45f * w * k); quadraticBezierTo(c - 0.38f * w * k, c + 0.3f * w * k, c - 0.38f * w * k, c - 0.03f * w * k)
                    lineTo(c - 0.38f * w * k, c - 0.32f * w * k); close()
                }
                when (Crates.seal) {
                    "round" -> { drawCircle(Forge.Mithril, w * 0.43f, style = Stroke(3.dp.toPx())); drawCircle(Forge.Silver, w * 0.31f, style = dash) }
                    "shield" -> { drawPath(shield(1f), Forge.Mithril, style = Stroke(3.dp.toPx())); drawPath(shield(0.72f), Forge.Silver, style = dash) }
                    "star" -> { drawPath(star(w * 0.47f, w * 0.34f), Forge.Mithril, style = Stroke(3.dp.toPx())); drawCircle(Forge.Silver, w * 0.25f, style = dash) }
                    else -> { drawPath(hex(w * 0.45f), Forge.Mithril, style = Stroke(3.dp.toPx())); drawPath(hex(w * 0.32f), Forge.Silver, style = dash) }
                }
                val g = Path().apply { moveTo(w / 2, w * 0.33f); lineTo(w * 0.55f, w * 0.42f); lineTo(w / 2, w * 0.5f); lineTo(w * 0.45f, w * 0.42f); close() }
                drawPath(g, Forge.Ember)
            }
            Text("EVERY STEP STRUCK", style = MaterialTheme.typography.displaySmall.copy(fontSize = 26.sp), color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
            Text(title, color = Forge.Mithril, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 30.dp, vertical = 6.dp))
            Text("TAP TO CONTINUE", color = Forge.Muted, fontFamily = Mono, fontSize = 11.sp, modifier = Modifier.padding(top = 14.dp))
        }
    }
}

/** Spark crates, your cosmetics, and sound, buzz and motion chips for the Hall screen. */
@Composable
fun BenchFeelSettings(modifier: Modifier = Modifier) {
    SystemWindow("Your forge", modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("SPARK CRATES", style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                Text(if (Crates.count > 0) "${Crates.count} to open" else "None waiting", style = MaterialTheme.typography.titleLarge, color = Forge.Text)
                Text("Clear the daily quests or finish a guide for the first time to earn one.", style = MaterialTheme.typography.bodyMedium, color = Forge.Muted)
            }
            Box(
                Modifier.padding(start = 12.dp).height(44.dp).background(if (Crates.count > 0) Forge.Ember else Forge.Line)
                    .clickable(enabled = Crates.count > 0) { Crates.open() }.padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center,
            ) { Text("OPEN", fontFamily = Mono, color = if (Crates.count > 0) Forge.Void else Forge.Faint) }
        }
        Text("YOUR FORGE · ${Crates.owned.count { c -> Crates.all.any { it.id == c } }} OF ${Crates.all.size} FOUND", style = MaterialTheme.typography.labelSmall, color = Forge.Muted, modifier = Modifier.padding(top = 14.dp, bottom = 8.dp))
        val wear = listOf(Crates.Cosmetic("glow:mithril", "glow", "mithril", "", "Mithril glow", ""), Crates.Cosmetic("spark:", "spark", "", "", "Ember sparks", ""), Crates.Cosmetic("seal:hex", "seal", "hex", "", "Hex seal", "")) +
            Crates.all.filter { it.id in Crates.owned }
        TagRow(wear.map { (if (Crates.worn(it)) "● " else "") + it.name }) { label -> wear.firstOrNull { label.endsWith(it.name) }?.let { Crates.equip(it) } }
        Text("BENCH FEEL", style = MaterialTheme.typography.labelSmall, color = Forge.Muted, modifier = Modifier.padding(top = 14.dp, bottom = 8.dp))
        val sound = if (BenchFeelPrefs.sound) "♪ Sound on" else "♪ Sound off"
        val buzz = if (BenchFeelPrefs.buzz) "≋ Buzz on" else "≋ Buzz off"
        val motion = if (BenchFeelPrefs.calm) "◌ Calm motion" else "✦ Full motion"
        TagRow(listOf(sound, buzz, motion)) { item ->
            when (item) { sound -> BenchFeelPrefs.sound = !BenchFeelPrefs.sound; buzz -> BenchFeelPrefs.buzz = !BenchFeelPrefs.buzz; else -> BenchFeelPrefs.calm = !BenchFeelPrefs.calm }
            BenchFeelPrefs.save(); if (item == sound && BenchFeelPrefs.sound) Anvil.tink(3)
        }
    }
}

/**
 * Spark crates: a surprise cosmetic for clearing the daily quests or finishing a guide for the first time.
 * Decoration only, so the surprise never gates learning. Rarity: common 60%, rare 30%, legendary 10%. Keep in step with web/fx.js.
 */
object Crates {
    data class Cosmetic(val id: String, val kind: String, val v: String, val tier: String, val name: String, val note: String)
    val all = listOf(
        Cosmetic("spark:blue", "spark", "blue", "common", "Gas-flame sparks", "Sparks burn blue, like a well-tuned torch."),
        Cosmetic("spark:green", "spark", "green", "common", "Copper-green sparks", "Copper salts colour a flame green."),
        Cosmetic("spark:violet", "spark", "violet", "common", "Potassium sparks", "A lilac flame, the colour potassium gives."),
        Cosmetic("spark:white", "spark", "white", "common", "Magnesium sparks", "Brilliant white, every strike."),
        Cosmetic("glow:ember", "glow", "ember", "rare", "Ember glow", "The whole codex lit in forge orange."),
        Cosmetic("glow:gold", "glow", "gold", "rare", "Gold glow", "Lit in 22-carat yellow."),
        Cosmetic("glow:rose", "glow", "rose", "rare", "Rose gold glow", "Copper-rich rose gold."),
        Cosmetic("glow:verdigris", "glow", "verdigris", "rare", "Verdigris glow", "The green patina of old bronze."),
        Cosmetic("glow:silver", "glow", "silver", "rare", "Fine silver glow", "Cool, bright, 999 white."),
        Cosmetic("seal:round", "seal", "round", "legendary", "Signet seal", "Your finished-guide seal becomes a round signet."),
        Cosmetic("seal:shield", "seal", "shield", "legendary", "Shield seal", "A guild shield stamps each finished guide."),
        Cosmetic("seal:star", "seal", "star", "legendary", "Star seal", "An eight-point star for every finished guide."),
    )
    private val glows = mapOf("mithril" to Color(0xFF5FE3D6), "ember" to Color(0xFFFF9A3D), "gold" to Color(0xFFE8C46A), "rose" to Color(0xFFF0A08B), "verdigris" to Color(0xFF6FD39A), "silver" to Color(0xFFD9E2EA))

    var count by mutableIntStateOf(0); private set
    var owned by mutableStateOf(setOf<String>()); private set
    var glow by mutableStateOf("mithril"); private set
    var spark by mutableStateOf(""); private set
    var seal by mutableStateOf("hex"); private set
    /** The cosmetic being revealed (null for "collection complete"), wrapped so that null can be shown too. */
    var opening by mutableStateOf<Array<Cosmetic?>?>(null)
    private var prefs: android.content.SharedPreferences? = null
    private var dailySeen = -1
    private var sealed = setOf<String>()

    fun load(c: Context) {
        if (prefs != null) return
        val p = c.getSharedPreferences("telchar_look", Context.MODE_PRIVATE).also { prefs = it }
        count = p.getInt("crates", 0); dailySeen = p.getInt("dailySeen", -1); sealed = p.getStringSet("sealed", emptySet())!!.toSet()
        owned = p.getStringSet("owned", emptySet())!!.toSet(); glow = p.getString("glow", "mithril")!!; spark = p.getString("spark", "")!!; seal = p.getString("seal", "hex")!!
        Forge.glow = glows[glow] ?: glows.getValue("mithril")
    }
    private fun save() {
        prefs?.edit()?.putInt("crates", count)?.putInt("dailySeen", dailySeen)?.putStringSet("sealed", sealed)?.putStringSet("owned", owned)
            ?.putString("glow", glow)?.putString("spark", spark)?.putString("seal", seal)?.apply()
    }
    /** True if this is the first time the guide was finished, which earns a crate. */
    fun firstSeal(id: String): Boolean { if (id in sealed) return false; sealed = sealed + id; count++; save(); return true }
    /** True if a new day of daily quests was cleared. The first run only records the count: no back-pay, no penalty. */
    fun dailyCleared(n: Int): Boolean {
        if (prefs == null) return false
        if (dailySeen < 0) { dailySeen = n; save(); return false }
        if (n <= dailySeen) return false
        dailySeen = n; count++; save(); return true
    }
    fun worn(c: Cosmetic) = when (c.kind) { "glow" -> glow == c.v; "spark" -> spark == c.v; else -> seal == c.v }
    fun equip(c: Cosmetic) {
        when (c.kind) { "glow" -> { glow = c.v; Forge.glow = glows[c.v] ?: glows.getValue("mithril") }; "spark" -> spark = c.v; else -> seal = c.v }
        save()
    }
    fun open() {
        if (count < 1) return
        count--
        val r = Random.nextFloat()
        val tier = if (r < 0.6f) "common" else if (r < 0.9f) "rare" else "legendary"
        val left = all.filter { it.id !in owned }
        val pick = (left.filter { it.tier == tier }.ifEmpty { left }).randomOrNull()
        if (pick != null) { owned = owned + pick.id; equip(pick) } else save()
        opening = arrayOf(pick)
    }
    fun sparkColors(hot: Boolean): Pair<Color, Color> = when (spark) {
        "blue" -> Color(0xFFCFE3FF) to Color(0xFF3A6BFF)
        "green" -> Color(0xFFD8FFD0) to Color(0xFF2FB060)
        "violet" -> Color(0xFFF0DCFF) to Color(0xFF8A4BE0)
        "white" -> Color.White to Color(0xFFCFE8FF)
        else -> (if (hot) Color(0xFFFFF6E0) else Color(0xFFFFD08A)) to Color(0xFFFF9A3D)
    }
}

@Composable
private fun BoxScope.CrateOverlay(box: Array<Crates.Cosmetic?>) {
    val c = box[0]
    var open by remember(box) { mutableStateOf(BenchFeelPrefs.calm) }
    val haptics = LocalHapticFeedback.current
    val shake = remember(box) { Animatable(0f) }
    LaunchedEffect(box) {
        Anvil.tink(3)
        if (!BenchFeelPrefs.calm) repeat(4) { i -> shake.animateTo(if (i % 2 == 0) -6f + i else 5f - i, tween(75)) }
        shake.animateTo(0f, tween(75)); open = true
        Anvil.tink(if (c?.tier == "legendary") 5 else 4, big = true)
        if (BenchFeelPrefs.buzz) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    val edge = when (c?.tier) { "rare" -> Color(0xFF8FA8FF); "legendary" -> Color(0xFFFFC35A); "common" -> Forge.Silver; else -> Forge.Gold }
    Column(
        Modifier.fillMaxSize().background(Color(0xF2060403)).clickable { Crates.opening = null },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Canvas(Modifier.size(140.dp).graphicsLayer { rotationZ = shake.value }) {
            val u = size.width / 100f
            fun p(vararg xy: Float) = Path().apply { moveTo(xy[0] * u, xy[1] * u); for (i in 2 until xy.size step 2) lineTo(xy[i] * u, xy[i + 1] * u); close() }
            val lift = if (open) -26f * u else 0f
            val stroke = Stroke(2.dp.toPx())
            val col = if (open) edge else Forge.Gold
            listOf(p(14f, 30f, 14f, 70f, 50f, 84f, 50f, 44f), p(86f, 30f, 86f, 70f, 50f, 84f, 50f, 44f)).forEach { drawPath(it, Color(0xFF1A140E)); drawPath(it, col, style = stroke) }
            translate(top = lift) { val lid = p(14f, 30f, 50f, 16f, 86f, 30f, 50f, 44f); drawPath(lid, Color(0xFF1A140E)); drawPath(lid, col, style = stroke) }
        }
        AnimatedVisibility(open, enter = fadeIn()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 28.dp)) {
                if (c != null) {
                    Text(c.tier.uppercase(), fontFamily = Mono, fontSize = 11.sp, color = Forge.Gold)
                    Text(c.name, style = MaterialTheme.typography.displaySmall.copy(fontSize = 26.sp), color = Color.White, textAlign = TextAlign.Center)
                    Text("${c.note} Equipped.", color = Forge.Muted, textAlign = TextAlign.Center)
                } else {
                    Text("Collection complete", style = MaterialTheme.typography.displaySmall.copy(fontSize = 26.sp), color = Color.White)
                    Text("Every cosmetic is yours. Switch between them in the Hall.", color = Forge.Muted, textAlign = TextAlign.Center)
                }
                Text("TAP TO CONTINUE", color = Forge.Muted, fontFamily = Mono, fontSize = 11.sp, modifier = Modifier.padding(top = 14.dp))
            }
        }
    }
}

/** This week, Monday to Sunday. Worked days glow ember, today is outlined, nothing is ever marked as missed. Keep in step with weekStrip() in web/app.js. */
@Composable
fun WeekStrip(log: Map<String, com.telchar.codex.data.DayLog>) {
    val days = com.telchar.codex.data.Forge.week(log)
    val warm = days.count { it.worked }
    Column(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 10.dp)) {
        Text(
            if (warm == 0) "THIS WEEK · THE FORGE IS READY WHEN YOU ARE" else "THIS WEEK · $warm WARM DAY${if (warm == 1) "" else "S"}",
            style = MaterialTheme.typography.labelSmall, color = Forge.Muted,
        )
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            days.forEach { d ->
                val bg = if (d.worked) androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFFFFB060), Color(0xFFE0553A)))
                    else androidx.compose.ui.graphics.SolidColor(Forge.Panel)
                val edge = when { d.today -> Forge.Mithril; d.worked -> Color(0xFFFFB060); else -> Forge.Line }
                Box(
                    Modifier.weight(1f).height(26.dp).background(bg).border(1.dp, edge)
                        .alpha(if (d.later) 0.45f else 1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(d.letter.toString(), fontFamily = Mono, fontSize = 10.sp,
                        color = when { d.worked -> Color(0xFF1A0A04); d.today -> Forge.Mithril; else -> Forge.Faint })
                }
            }
        }
    }
}
