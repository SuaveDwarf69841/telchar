package com.telchar.codex.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer

/** One motion system for the whole app. Keep in step with the --t-* and --ease tokens in web/fx.css. */
object Motion {
    const val Fast = 120
    const val Mid = 240
    const val Slow = 400
    val Ease = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
    val Pop = CubicBezierEasing(0.3f, 1.5f, 0.5f, 1f)

    /** Screen entry for NavHost: rise 10dp and fade in. Pass as enterTransition; exit is a quick fade. */
    val enter = fadeIn(tween(Slow, easing = Ease)) + slideInVertically(tween(Slow, easing = Ease)) { it / 60 }
    val exit = fadeOut(tween(Fast))
}

/**
 * clickable() that also dips and brightens while pressed, so a tap is felt before anything loads.
 * [plate] for large plates and steps (98.5%), otherwise chips and buttons (94%).
 */
fun Modifier.pressClick(plate: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) (if (plate) 0.985f else 0.94f) else 1f, tween(Motion.Fast, easing = Motion.Ease), label = "press")
    this.graphicsLayer { scaleX = s; scaleY = s }.clickable(interactionSource = source, indication = LocalIndication.current, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
}
