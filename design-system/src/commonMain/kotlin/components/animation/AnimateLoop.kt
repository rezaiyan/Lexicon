package components.animation

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import theme.Theme

/**
 * A value that swings between [from] and [to] for as long as it is shown; stays at [from] when the
 * device asks for reduced motion. Use this instead of a bare infinite transition.
 */
@Composable
fun animateLoop(
    from: Float,
    to: Float,
    durationMillis: Int,
    easing: Easing = FastOutSlowInEasing,
    repeatMode: RepeatMode = RepeatMode.Reverse,
): State<Float> {
    if (Theme.motion.reduced) return remember(from) { mutableFloatStateOf(from) }
    return rememberInfiniteTransition(label = "loop").animateFloat(
        initialValue = from,
        targetValue = to,
        animationSpec = infiniteRepeatable(tween(durationMillis, easing = easing), repeatMode),
        label = "loop",
    )
}
