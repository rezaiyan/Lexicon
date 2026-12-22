package components.animation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import theme.Theme

private const val PULSE_MS = 900

/** Animates an integer from its current value to [target] with ease-out. */
@Composable
fun rememberAnimatedCounter(target: Int, durationMillis: Int = Theme.motion.durationXLong): Int {
    val animated by animateIntAsState(
        targetValue = target,
        animationSpec = tween(durationMillis, easing = FastOutSlowInEasing),
        label = "counter"
    )
    return animated
}

/**
 * Oscillating scale factor for attention-grabbing elements (e.g. CTA buttons).
 * Stops automatically after [stopAfterMs] milliseconds (0 = infinite).
 */
@Composable
fun rememberPulseScale(stopAfterMs: Long = 0): Float {
    val scale = remember { Animatable(1f) }
    val motion = Theme.motion
    LaunchedEffect(motion.reduced) {
        if (motion.reduced) {
            scale.snapTo(1f)
        } else if (stopAfterMs > 0) {
            withTimeoutOrNull(stopAfterMs) {
                while (true) {
                    scale.animateTo(1.04f, tween(PULSE_MS, easing = FastOutSlowInEasing))
                    scale.animateTo(1f, tween(PULSE_MS, easing = FastOutSlowInEasing))
                }
            }
            scale.animateTo(1f, tween(motion.durationMedium, easing = FastOutSlowInEasing))
        } else {
            while (isActive) {
                scale.animateTo(1.04f, tween(PULSE_MS, easing = FastOutSlowInEasing))
                scale.animateTo(1f, tween(PULSE_MS, easing = FastOutSlowInEasing))
            }
        }
    }
    return scale.value
}

/**
 * Staggered fade + upward slide entrance for list items.
 * Each item delays by [index] × [baseDelayMs] before animating in.
 */
fun Modifier.staggeredFadeSlide(index: Int, baseDelayMs: Int = 55): Modifier = composed {
    val motion = Theme.motion
    if (motion.reduced) return@composed this
    val alpha = remember { Animatable(0f) }
    val offsetY = remember { Animatable(24f) }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay((index * baseDelayMs).toLong())
        launch { alpha.animateTo(1f, tween(motion.durationMedium, easing = FastOutSlowInEasing)) }
        launch { offsetY.animateTo(0f, tween(motion.durationMedium, easing = FastOutSlowInEasing)) }
    }

    this
        .alpha(alpha.value)
        .offset { IntOffset(0, offsetY.value.roundToInt()) }
}
