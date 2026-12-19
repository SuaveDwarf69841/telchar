package com.telchar.codex.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.telchar.codex.ui.theme.Forge
import com.telchar.codex.ui.theme.rememberReduceMotion
import kotlinx.coroutines.launch

/**
 * How far the phone is tipped from the angle it was held at when the screen opened, from -1 to 1
 * on each axis. The rest angle drifts slowly toward the current one, so a card settles flat again
 * whichever way you hold the phone. Stays at zero when motion is reduced or there is no sensor.
 */
class PhoneTilt { var x by mutableFloatStateOf(0f); var y by mutableFloatStateOf(0f) }

@Composable
fun rememberPhoneTilt(): PhoneTilt {
    val tilt = remember { PhoneTilt() }
    val ctx = LocalContext.current
    val still = rememberReduceMotion()
    DisposableEffect(ctx, still) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (still || sm == null || sensor == null) {
            tilt.x = 0f; tilt.y = 0f
            onDispose { }
        } else {
            var bx = Float.NaN; var by = Float.NaN
            var fx = 0f; var fy = 0f
            val listener = object : SensorEventListener {
                override fun onSensorChanged(e: SensorEvent) {
                    val gx = e.values[0]; val gy = e.values[1]
                    if (bx.isNaN()) { bx = gx; by = gy; fx = gx; fy = gy }
                    // smooth the reading, and let the rest angle follow it slowly
                    fx += (gx - fx) * 0.25f; fy += (gy - fy) * 0.25f
                    bx += (fx - bx) * 0.01f; by += (fy - by) * 0.01f
                    tilt.x = ((bx - fx) / 3.5f).coerceIn(-1f, 1f)
                    tilt.y = ((fy - by) / 3.5f).coerceIn(-1f, 1f)
                }
                override fun onAccuracyChanged(s: Sensor?, a: Int) {}
            }
            sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
            onDispose { sm.unregisterListener(listener) }
        }
    }
    return tilt
}

private val CardShape = RoundedCornerShape(12.dp)
private val GoldRim = Brush.linearGradient(listOf(Color(0xFFF5D77F), Color(0xFF8A6A24), Color(0xFFFFF1B8), Color(0xFFA17D2C), Color(0xFFF5D77F)))
private val Foil = listOf(Color(0xFFFF5A8A), Color(0xFFFFD35A), Color(0xFF5AFFB0), Color(0xFF5AD1FF), Color(0xFFB35AFF))

/**
 * An achievement as a trading card. Unlocked, it is a gold-rimmed holo foil that tilts toward
 * your finger, or as you tip the phone, with a rainbow band and a glare that slide across it.
 * Locked, it lies face down. The finger doesn't hold the touch, so the list still scrolls.
 */
@Composable
fun HoloCard(
    glyph: String,
    name: String,
    description: String,
    number: String,
    unlocked: Boolean,
    tilt: PhoneTilt,
    modifier: Modifier = Modifier,
    /** For a locked, counted achievement: (have, need). Shows a bar inside the card; 60% or more glows ember ("nearly there"). */
    progress: Pair<Int, Int>? = null,
) {
    val still = rememberReduceMotion()
    val near = !unlocked && progress != null && progress.first * 10 >= progress.second * 6
    val scope = rememberCoroutineScope()
    // finger position across the card, 0..1; null when not touched
    var touch by remember { mutableStateOf<Offset?>(null) }
    val fx = remember { Animatable(0.5f) }
    val fy = remember { Animatable(0.5f) }
    LaunchedEffect(touch == null) {
        if (touch == null) {
            launch { fx.animateTo(0.5f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessLow)) }
            launch { fy.animateTo(0.5f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessLow)) }
        }
    }
    // where the light falls: the finger when touching, else the phone's tilt
    val mx = if (touch != null) fx.value else 0.5f + tilt.x * 0.5f
    val my = if (touch != null) fy.value else 0.5f + tilt.y * 0.5f
    val lift = ((kotlin.math.abs(mx - 0.5f) + kotlin.math.abs(my - 0.5f))).coerceIn(0f, 1f)
    val angle = if (still || !unlocked) 0f else 1f

    Box(
        modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = if (unlocked) "$name: $description" else "Locked: $description" }
            .then(
                if (unlocked && !still) Modifier.pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        fun at(p: Offset) = Offset((p.x / size.width).coerceIn(0f, 1f), (p.y / size.height).coerceIn(0f, 1f))
                        val first = at(down.position)
                        touch = first
                        scope.launch { fx.snapTo(first.x); fy.snapTo(first.y) }
                        while (true) {
                            val e = awaitPointerEvent()
                            val c = e.changes.firstOrNull { it.id == down.id } ?: break
                            if (!c.pressed) break
                            val now = at(c.position)
                            touch = now
                            scope.launch { fx.snapTo(now.x); fy.snapTo(now.y) }
                        }
                        touch = null
                    }
                } else Modifier,
            )
            .graphicsLayer {
                rotationX = (0.5f - my) * 22f * angle
                rotationY = (mx - 0.5f) * 26f * angle
                cameraDistance = 14f * density
                shadowElevation = if (unlocked) (10f + 10f * lift) * density else 0f
                shape = CardShape
                clip = true
                ambientShadowColor = if (unlocked) Forge.Gold else Color.Black
                spotShadowColor = if (unlocked) Forge.Gold else Color.Black
            }
            .then(
                if (unlocked) Modifier
                    .background(Brush.linearGradient(listOf(Color(0xFF16202B), Color(0xFF0B1118))), CardShape)
                    .border(1.5.dp, GoldRim, CardShape)
                else Modifier
                    .background(if (near) Brush.verticalGradient(listOf(Forge.Ember.copy(alpha = 0.10f), Color(0xFF0C1218))) else androidx.compose.ui.graphics.SolidColor(Color(0xFF0C1218)), CardShape)
                    .border(1.dp, if (near) Forge.Ember.copy(alpha = 0.6f) else Forge.Line, CardShape),
            )
            .drawWithContent {
                drawContent()
                if (!unlocked) return@drawWithContent
                val w = size.width; val h = size.height
                // the foil: a rainbow band that slides across as the light moves
                val shift = (mx - 0.5f) * w * 1.4f + (my - 0.5f) * h * 0.6f
                val start = Offset(-w * 0.2f + shift, 0f)
                val end = Offset(w * 0.9f + shift, h)
                val a = 0.16f + 0.38f * lift
                drawRect(
                    Brush.linearGradient(
                        0f to Color.Transparent, 0.30f to Foil[0].copy(alpha = a), 0.40f to Foil[1].copy(alpha = a),
                        0.50f to Foil[2].copy(alpha = a), 0.60f to Foil[3].copy(alpha = a), 0.70f to Foil[4].copy(alpha = a), 1f to Color.Transparent,
                        start = start, end = end,
                    ),
                    blendMode = BlendMode.Screen,
                )
                // the glare: a soft white spot where the light hits
                drawRect(
                    Brush.radialGradient(
                        listOf(Color.White.copy(alpha = 0.22f + 0.25f * lift), Color.White.copy(alpha = 0.04f), Color.Transparent),
                        center = Offset(mx * w, my * h), radius = w * 0.75f,
                    ),
                    blendMode = BlendMode.Screen,
                )
            },
    ) {
        Column(
            // the card grows with its text (large font sizes, long names) instead of clipping it
            Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // the art window: the glyph glowing like hot metal, or a dashed blank when face down
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.15f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (unlocked) Brush.radialGradient(listOf(Color(0xFF3A2410), Color(0xFF0B1118)))
                        else Brush.linearGradient(listOf(Color(0xFF0D141B), Color(0xFF0B1117))),
                    )
                    .border(1.dp, if (unlocked) Color.White.copy(alpha = 0.06f) else Forge.Line, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (unlocked) glyph else "?",
                    fontSize = 34.sp,
                    color = if (unlocked) Color(0xFFFFD9A8) else Forge.Faint,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        shadow = if (unlocked) androidx.compose.ui.graphics.Shadow(Forge.Ember, blurRadius = 24f) else null,
                    ),
                )
            }
            Text(
                name,
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                color = if (unlocked) Color.White else Forge.Muted, textAlign = TextAlign.Center, minLines = 2,
            )
            Text(
                description, style = MaterialTheme.typography.labelSmall,
                color = if (unlocked) Forge.Muted else Forge.Faint, textAlign = TextAlign.Center, minLines = 2,
            )
            if (progress != null && !unlocked) {
                Box(Modifier.fillMaxWidth(0.85f).height(4.dp).background(Forge.Line)) {
                    Box(Modifier.fillMaxWidth(progress.first / progress.second.toFloat()).height(4.dp).background(Forge.Gold))
                }
                Text(
                    if (near) "NEARLY THERE · ${progress.first} / ${progress.second}" else "${progress.first} / ${progress.second}",
                    style = MaterialTheme.typography.labelSmall, color = if (near) Forge.Ember else Forge.Gold,
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                number, style = MaterialTheme.typography.labelSmall,
                color = if (unlocked) Forge.Gold else Forge.Faint,
                modifier = Modifier.align(Alignment.End),
            )
        }
    }
}

/**
 * A rainbow foil band that slides with the light, drawn over whatever the modifier sits on.
 * [mx] and [my] say where the light falls, from 0 to 1 across the piece.
 */
fun Modifier.holoFoil(mx: Float, my: Float, strength: Float = 0.3f) = drawWithContent {
    drawContent()
    val w = size.width; val h = size.height
    val shift = (mx - 0.5f) * w * 1.4f + (my - 0.5f) * h * 0.6f
    drawRect(
        Brush.linearGradient(
            0f to Color.Transparent, 0.32f to Foil[0].copy(alpha = strength), 0.42f to Foil[1].copy(alpha = strength),
            0.50f to Foil[2].copy(alpha = strength), 0.58f to Foil[3].copy(alpha = strength), 0.68f to Foil[4].copy(alpha = strength), 1f to Color.Transparent,
            start = Offset(-w * 0.2f + shift, 0f), end = Offset(w * 0.9f + shift, h),
        ),
        blendMode = BlendMode.Screen,
    )
}

/**
 * Where the light falls on a small holo piece: it follows the phone's tilt, and with no tilt it
 * drifts slowly by itself so the foil still looks alive. Centred and still when motion is reduced.
 */
@Composable
fun rememberFoilLight(tilt: PhoneTilt): Offset {
    val still = rememberReduceMotion()
    if (still) return Offset(0.5f, 0.5f)
    val drift by androidx.compose.animation.core.rememberInfiniteTransition(label = "foil").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(6000, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "drift",
    )
    return Offset(
        (0.2f + 0.6f * drift + tilt.x * 0.5f).coerceIn(0f, 1f),
        (0.3f + 0.4f * drift + tilt.y * 0.5f).coerceIn(0f, 1f),
    )
}

/** A bright streak that sweeps across now and then, like light catching polished gold. */
@Composable
fun Modifier.shineSweep(): Modifier {
    if (rememberReduceMotion()) return this
    val t by androidx.compose.animation.core.rememberInfiniteTransition(label = "shine").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(4500, easing = androidx.compose.animation.core.LinearEasing)),
        label = "sweep",
    )
    // the streak crosses in the last 45% of each cycle and rests off-piece the rest of the time
    val p = ((t - 0.55f) / 0.45f).coerceIn(0f, 1f)
    return drawWithContent {
        drawContent()
        if (p <= 0f || p >= 1f) return@drawWithContent
        val w = size.width; val x = -w * 0.6f + p * w * 2.2f
        drawRect(
            Brush.linearGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = 0.55f), Color(0x4DFFF1B8), Color.Transparent),
                start = Offset(x, 0f), end = Offset(x + w * 0.5f, size.height),
            ),
            blendMode = BlendMode.Screen,
        )
    }
}

/** A gold foil plate for the title you wear. */
@Composable
fun GoldTitle(text: String, onClick: () -> Unit) {
    val shape = androidx.compose.foundation.shape.CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp)
    Text(
        "★ $text",
        style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = Color(0xFF1A1206),
        modifier = Modifier
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFFF5D77F), Color(0xFFC99A3A), Color(0xFFFFF1B8), Color(0xFFB88A2E))), shape)
            .shineSweep()
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = "Wearing this title", onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
    )
}
