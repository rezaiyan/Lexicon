package overlay.fullscreen

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.AnchoredDraggableDefaults
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.util.lerp
import expects.BackHandler
import expects.OverrideSystemBars
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import overlay.LocalIsTopmostOverlay
import overlay.LocalLastTouch
import overlay.Overlay
import overlay.OverlayNavigator
import theme.Theme

private enum class SheetValue { Open, Dismissed }

/** A button-sized pill around [centerY] at [growth] 0, the whole screen at 1. */
private class GrowingShape(
    private val centerY: Float,
    private val buttonHeight: Dp,
    private val gutter: Dp,
    private val growth: Float,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val half = with(density) { buttonHeight.toPx() } / 2
        val side = with(density) { gutter.toPx() } * (1 - growth)
        val rect = Rect(
            left = side,
            top = lerp(centerY - half, 0f, growth),
            right = size.width - side,
            bottom = lerp(centerY + half, size.height, growth),
        )
        return Outline.Rounded(RoundRect(rect, CornerRadius(half * (1 - growth))))
    }
}

/**
 * Full-screen overlay that visually resembles a bottom sheet but is NOT a ModalBottomSheet.
 *
 * Use this instead of [overlay.bottomsheet.BottomSheetOverlay] with [overlay.bottomsheet.BottomSheetMode.FullScreen]
 * when the content needs to host its own ModalBottomSheet children (e.g. an edit sheet on top of
 * a review screen). Nesting ModalBottomSheet causes UX issues on some platforms.
 */
class FullScreenOverlay(
    private val properties: FullScreenProperties = FullScreenProperties(),
    private val content: @Composable (OverlayNavigator) -> Unit
) : Overlay {

    override val coversScreen = true

    @Composable
    override fun Content(navigator: OverlayNavigator) {
        val coroutineScope = rememberCoroutineScope()
        val motion = Theme.motion

        // Enter/exit animation state
        var visible by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { visible = true }

        val alpha by animateFloatAsState(
            targetValue = if (visible) 1f else 0f,
            animationSpec = if (visible)
                tween(motion.durationMedium2, easing = motion.easingDecelerate)
            else
                tween(motion.durationMedium, easing = motion.easingAccelerate),
            label = "fullScreenAlpha"
        )
        val enterTranslationY by animateFloatAsState(
            targetValue = if (visible) 0f else 300f,
            animationSpec = if (visible)
                tween(motion.durationLong, easing = motion.easingDecelerate)
            else
                tween(motion.durationMedium, easing = motion.easingAccelerate),
            label = "fullScreenSlide"
        )

        val lastTouch = LocalLastTouch.current
        val growsFrom = remember { lastTouch.position.takeIf { properties.growsFromTouch && !motion.reduced } }
        val growth by animateFloatAsState(
            targetValue = if (visible || growsFrom == null) 1f else 0f,
            animationSpec = tween(motion.durationMedium2, easing = motion.easingDecelerate),
            label = "fullScreenGrowth",
        )
        val buttonColor = MaterialTheme.colorScheme.primary
        val buttonHeight = Theme.dimensions.buttonHeight
        val gutter = Theme.spacing.md

        var isDismissing by remember { mutableStateOf(false) }

        // Normal dismiss (back press / close button): original fade + slide animation
        val animatedDismiss: () -> Unit = {
            if (!isDismissing) {
                isDismissing = true
                visible = false
                coroutineScope.launch {
                    delay(motion.durationMedium.toLong())
                    navigator.dismiss()
                }
            }
        }

        // Swipe-to-dismiss: AnchoredDraggableState for natural bottom-sheet feel.
        // The gesture coroutine stays alive throughout the drag so fling physics
        // kick in immediately on release — no coroutine scheduling gap.
        val swipeState = remember { AnchoredDraggableState(initialValue = SheetValue.Open) }

        // Configures physics on the state and returns a fling behavior for anchoredDraggable.
        // positionalThreshold: 40% of sheet height triggers dismiss on release.
        // snapAnimationSpec: spring used when settling to an anchor (spring-back or snap-dismiss).
        val flingBehavior = AnchoredDraggableDefaults.flingBehavior(
            state = swipeState,
            positionalThreshold = { totalDistance -> totalDistance * 0.4f },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
        )

        // Dismiss once the sheet fully settles at the Dismissed anchor.
        // settledValue (not currentValue) — currentValue updates mid-drag to the nearest anchor,
        // which would dismiss while the finger is still on screen.
        LaunchedEffect(swipeState.settledValue) {
            if (swipeState.settledValue == SheetValue.Dismissed && !isDismissing) {
                isDismissing = true
                navigator.dismiss()
            }
        }

        val isTopMost = LocalIsTopmostOverlay.current
        BackHandler(enabled = isTopMost) {
            if (properties.dismissOnBackPress) animatedDismiss()
        }

        // System bars: match the container so they blend into the content edge to edge
        val containerColor = when (properties.container) {
            FullScreenContainer.Surface -> MaterialTheme.colorScheme.surface
            FullScreenContainer.Background -> MaterialTheme.colorScheme.background
        }
        OverrideSystemBars(
            statusBarColor = containerColor,
            navigationBarColor = containerColor,
            darkIcons = containerColor.luminance() > 0.5f
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { size ->
                    swipeState.updateAnchors(
                        DraggableAnchors {
                            SheetValue.Open at 0f
                            SheetValue.Dismissed at size.height.toFloat()
                        }
                    )
                }
                .graphicsLayer {
                    val swipeOffset = if (swipeState.offset.isNaN()) 0f else swipeState.offset
                    if (growsFrom != null && !isDismissing) {
                        clip = growth < 1f
                        shape = GrowingShape(growsFrom.y, buttonHeight, gutter, growth)
                        translationY = swipeOffset
                        return@graphicsLayer
                    }
                    this.alpha = alpha
                    this.translationY = enterTranslationY + swipeOffset
                }
                .background(containerColor)
                // Starts in the button's colour and clears to the page as it grows.
                .drawWithContent {
                    drawContent()
                    if (growth < 1f) drawRect(buttonColor, alpha = 1f - growth)
                }
                .then(
                    if (properties.dismissOnSwipe && isTopMost && !isDismissing)
                        Modifier.anchoredDraggable(
                            state = swipeState,
                            orientation = Orientation.Vertical,
                            flingBehavior = flingBehavior,
                        )
                    else Modifier
                )
                .then(
                    if (properties.isStatusBarsPaddingEnabled)
                        Modifier.statusBarsPadding()
                    else Modifier
                )
                .then(
                    if (properties.isNavigationBarsPaddingEnabled)
                        Modifier.navigationBarsPadding()
                    else Modifier
                )
        ) {
            content(OverlayNavigator { animatedDismiss() })
        }
    }
}
