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
        }
    }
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
                val col = if (heat >= 4) Color(0xFFFFF6E0) else Color(0xFFFFD08A)
                drawCircle(Color(0xFFFF9A3D).copy(alpha = (1 - p) * 0.35f), 5f * density, pos)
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
                drawPath(hex(w * 0.45f), Forge.Mithril, style = Stroke(3.dp.toPx()))
                drawPath(hex(w * 0.32f), Forge.Silver, style = Stroke(1.5.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 10f))))
                val g = Path().apply { moveTo(w / 2, w * 0.33f); lineTo(w * 0.55f, w * 0.42f); lineTo(w / 2, w * 0.5f); lineTo(w * 0.45f, w * 0.42f); close() }
                drawPath(g, Forge.Ember)
            }
            Text("EVERY STEP STRUCK", style = MaterialTheme.typography.displaySmall.copy(fontSize = 26.sp), color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
            Text(title, color = Forge.Mithril, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 30.dp, vertical = 6.dp))
            Text("TAP TO CONTINUE", color = Forge.Muted, fontFamily = Mono, fontSize = 11.sp, modifier = Modifier.padding(top = 14.dp))
        }
    }
}

/** Sound, buzz and motion chips for the Hall screen. */
@Composable
fun BenchFeelSettings(modifier: Modifier = Modifier) {
    SystemWindow("Bench feel", modifier) {
        val sound = if (BenchFeelPrefs.sound) "♪ Sound on" else "♪ Sound off"
        val buzz = if (BenchFeelPrefs.buzz) "≋ Buzz on" else "≋ Buzz off"
        val motion = if (BenchFeelPrefs.calm) "◌ Calm motion" else "✦ Full motion"
        TagRow(listOf(sound, buzz, motion)) { item ->
            when (item) { sound -> BenchFeelPrefs.sound = !BenchFeelPrefs.sound; buzz -> BenchFeelPrefs.buzz = !BenchFeelPrefs.buzz; else -> BenchFeelPrefs.calm = !BenchFeelPrefs.calm }
            BenchFeelPrefs.save(); if (item == sound && BenchFeelPrefs.sound) Anvil.tink(3)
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
