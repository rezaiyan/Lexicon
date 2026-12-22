package feature.study.ui.review

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import components.haptics.Haptic
import components.haptics.rememberHaptics
import domain.word.model.CardKind
import domain.word.model.LearningStage
import domain.word.model.Word
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.forgot
import lexicon.resources.generated.resources.remembered
import org.jetbrains.compose.resources.stringResource
import theme.Theme

/** How a card leaves the top of the stack. */
internal enum class CardExit {
    /** Slides off towards the end: remembered, or simply the next card. */
    Off,

    /** Tucks back into the stack: later, not wrong. */
    Tuck,
}

/** A card on its way out, drawn over the next one, which is already usable. */
internal class LeavingCard(
    val word: Word,
    val kind: CardKind,
    val exit: CardExit,
    /** Level its meter fills up to while it leaves. */
    val toLevel: Int,
    val startX: Float,
    val rotation: Float,
)

/** The stack's moving parts, so a tap on a button and a swipe send a card off the same way. */
@Stable
internal class ReviewDeckState {
    var leaving by mutableStateOf<LeavingCard?>(null)

    /** The rated card, hidden until the next one takes its place. */
    var ratedIndex by mutableStateOf<Int?>(null)
    var pose by mutableStateOf(CardPose(0f))

    fun send(word: Word, kind: CardKind, exit: CardExit, toLevel: Int = word.level) {
        leaving = LeavingCard(word, kind, exit, toLevel, pose.dragX.value, pose.rotation.value)
    }
}

/** Where the top card is while the learner turns or drags it. */
@Stable
internal class CardPose(startRotation: Float) {
    val rotation = Animatable(startRotation)
    val dragX = Animatable(0f)
    val rise = Animatable(0f)
}

private const val TURNED = 180f

/** Degrees the card turns per dp dragged. */
private const val TURN_PER_DP = 0.75f

/** Dp dragged per degree a turned card tilts. */
private const val TILT_DP = 22f
private const val LEAVE_TILT = 16f
private const val FLING_DP_PER_SECOND = 600f
private const val HOLD_MS = 140L
private const val HOLD_STAGE_UP_MS = 420L

/** Share of the way out after which an "again" card passes behind the next one. */
private const val TUCK_TURN = 0.45f
private val TurnDistance = 70.dp
private val RateDistance = 96.dp
private val StackPeek = 10.dp

/**
 * The visible stack with the current card on top. A sideways swipe turns the card; once turned, a
 * swipe towards the end means "Got it" and towards the start "Again". The buttons below do the same.
 */
@Composable
internal fun ReviewDeck(
    deck: ReviewDeckState,
    index: Int,
    remaining: Int,
    isFlipped: Boolean,
    canRate: Boolean,
    onFlip: () -> Unit,
    onRate: (remembered: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    leavingCard: @Composable (LeavingCard) -> Unit,
    card: @Composable (rotation: () -> Float) -> Unit,
) {
    val motion = Theme.motion
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val pose = remember(index) { CardPose(if (isFlipped) TURNED else 0f) }
    deck.pose = pose
    LaunchedEffect(index) {
        if (deck.ratedIndex != index) deck.ratedIndex = null
        pose.rise.animateTo(1f, motion.settle())
    }
    LaunchedEffect(pose, isFlipped) {
        // Keeps turning the way the finger started it.
        val target = if (!isFlipped) 0f else if (pose.rotation.value < 0f) -TURNED else TURNED
        pose.rotation.animateTo(target, motion.settle())
    }
    val towardsEnd = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    val flipped by rememberUpdatedState(isFlipped)
    val currentOnFlip by rememberUpdatedState(onFlip)
    val currentOnRate by rememberUpdatedState(onRate)

    Box(
        modifier = modifier
            .padding(bottom = StackPeek * 2)
            .draggable(
                orientation = Orientation.Horizontal,
                enabled = canRate,
                state = rememberDraggableState { delta ->
                    scope.launch {
                        if (flipped) {
                            pose.dragX.snapTo(pose.dragX.value + delta)
                        } else {
                            val degrees = with(density) { delta.toDp().value } * TURN_PER_DP
                            pose.rotation.snapTo((pose.rotation.value + degrees).coerceIn(-TURNED, TURNED))
                        }
                    }
                },
                onDragStopped = { velocity ->
                    val fling = with(density) { velocity.toDp().value }
                    if (flipped) {
                        val x = with(density) { pose.dragX.value.toDp() }
                        val sameWay = fling * x.value > 0
                        if (abs(x.value) > RateDistance.value || (sameWay && abs(fling) > FLING_DP_PER_SECOND)) {
                            currentOnRate(x.value * towardsEnd > 0)
                        } else {
                            pose.dragX.animateTo(0f, motion.settle())
                        }
                    } else {
                        val passed = abs(pose.rotation.value) > TurnDistance.value * TURN_PER_DP
                        if (passed || abs(fling) > FLING_DP_PER_SECOND) {
                            currentOnFlip()
                        } else {
                            pose.rotation.animateTo(0f, motion.settle())
                        }
                    }
                },
            ),
    ) {
        if (remaining > 1) StackCard(MaterialTheme.colorScheme.surfaceContainerHighest, depth = 2)
        if (remaining > 0) StackCard(MaterialTheme.colorScheme.surfaceContainerHigh, depth = 1)
        if (deck.ratedIndex != index) {
            key(index) {
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        val rise = pose.rise.value
                        translationX = pose.dragX.value
                        rotationZ = pose.dragX.value / density.density / TILT_DP
                        fromStack(1f - rise)
                    },
                ) {
                    card { pose.rotation.value }
                    if (canRate && isFlipped) SwipeTags { pose.dragX.value * towardsEnd / RateDistance.toPx() }
                }
            }
        }
        deck.leaving?.let { leaving ->
            key(leaving) {
                Leaving(leaving, towardsEnd, onGone = { if (deck.leaving === leaving) deck.leaving = null }) {
                    leavingCard(leaving)
                }
            }
        }
    }
}

/** Places a card [depth] steps down in the stack: a little lower and smaller each time. */
private fun GraphicsLayerScope.fromStack(depth: Float) {
    transformOrigin = TransformOrigin(0.5f, 1f)
    val scale = 1f - 0.06f * depth
    scaleX = scale
    scaleY = scale
    translationY = StackPeek.toPx() * depth
}

@Composable
private fun StackCard(color: Color, depth: Int) {
    val shape = RoundedCornerShape(Theme.shapes.wordCard)
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { fromStack(depth.toFloat()) }
            .background(color, shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
    )
}

@Composable
private fun Leaving(card: LeavingCard, towardsEnd: Float, onGone: () -> Unit, content: @Composable () -> Unit) {
    val motion = Theme.motion
    val haptic = rememberHaptics()
    val way = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        val stageUp = LearningStage.fromLevel(card.toLevel) > LearningStage.fromLevel(card.word.level)
        haptic(if (card.exit == CardExit.Tuck) Haptic.Soft else if (stageUp) Haptic.Medium else Haptic.Light)
        if (!motion.reduced) {
            // A beat to see the meter fill; longer when the word reached a new stage.
            when {
                stageUp -> delay(HOLD_STAGE_UP_MS)
                card.toLevel > card.word.level && card.startX == 0f -> delay(HOLD_MS)
            }
            way.animateTo(1f, tween(motion.durationMedium, easing = FastOutLinearInEasing))
        }
        onGone()
    }
    val behind by remember { derivedStateOf { card.exit == CardExit.Tuck && way.value > TUCK_TURN } }
    Box(
        Modifier
            .fillMaxSize()
            .zIndex(if (behind) -1f else 1f)
            .clearAndSetSemantics { }
            .graphicsLayer {
                val p = way.value
                val startTilt = card.startX / density / TILT_DP
                if (card.exit == CardExit.Off) {
                    translationX = lerp(card.startX, size.width * 1.3f * towardsEnd, p)
                    translationY = -24.dp.toPx() * p
                    rotationZ = lerp(startTilt, LEAVE_TILT * towardsEnd, p)
                } else {
                    val out = (p / TUCK_TURN).coerceAtMost(1f)
                    val back = ((p - TUCK_TURN) / (1f - TUCK_TURN)).coerceAtLeast(0f)
                    val side = lerp(card.startX, -size.width * 0.46f * towardsEnd, out)
                    translationX = lerp(side, 0f, back)
                    rotationZ = lerp(lerp(startTilt, -7f * towardsEnd, out), 0f, back)
                    fromStack(out + back)
                    alpha = 1f - back
                }
            },
    ) { content() }
}

/** What letting go would answer, fading in with the drag. [progress] runs from -1 (again) to 1 (got it). */
@Composable
private fun BoxScope.SwipeTags(progress: Density.() -> Float) {
    val colors = MaterialTheme.colorScheme
    SwipeTag(
        stringResource(Res.string.remembered), colors.primary, colors.onPrimary, Modifier.align(Alignment.TopStart),
    ) { progress() }
    SwipeTag(
        stringResource(Res.string.forgot),
        colors.inverseSurface,
        colors.inverseOnSurface,
        Modifier.align(Alignment.TopEnd),
    ) { -progress() }
}

@Composable
private fun SwipeTag(
    text: String,
    container: Color,
    content: Color,
    modifier: Modifier,
    alpha: GraphicsLayerScope.() -> Float,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = content,
        modifier = modifier
            .clearAndSetSemantics { }
            .graphicsLayer { this.alpha = alpha().coerceIn(0f, 1f) }
            .padding(Theme.spacing.md)
            .clip(RoundedCornerShape(Theme.shapes.pill))
            .background(container)
            .padding(horizontal = Theme.spacing.md, vertical = Theme.spacing.xs),
    )
}
