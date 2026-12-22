package components.haptics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/** What a moment should feel like. One vocabulary, so the same event always feels the same. */
enum class Haptic(internal val type: HapticFeedbackType) {
    /** A step passed while dragging or selecting. */
    Soft(HapticFeedbackType.TextHandleMove),

    /** A card turned, an answer taken. */
    Light(HapticFeedbackType.SegmentTick),

    /** Something changed state: a word moved up, a long-press took hold. */
    Medium(HapticFeedbackType.LongPress),

    /** Right answer, goal reached. */
    Success(HapticFeedbackType.Confirm),

    /** Wrong answer in a game. */
    Reject(HapticFeedbackType.Reject),
}

@Composable
fun rememberHaptics(): (Haptic) -> Unit {
    val feedback = LocalHapticFeedback.current
    return remember(feedback) { { haptic -> feedback.performHapticFeedback(haptic.type) } }
}
