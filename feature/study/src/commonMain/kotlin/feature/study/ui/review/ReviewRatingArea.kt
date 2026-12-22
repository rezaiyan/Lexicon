package feature.study.ui.review

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import components.PrimaryButton
import domain.word.model.SpacedRepetition
import domain.word.model.Word
import feature.study.ui.components.ReviewButton
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.forgot
import lexicon.resources.generated.resources.remembered
import lexicon.resources.generated.resources.show_answer
import org.jetbrains.compose.resources.stringResource
import theme.Theme

/** Shared by every footer, so the card above never changes size. */
internal val FooterMinHeight = 72.dp

/** What the footer shows; the word stays with its buttons while they fade out. */
private data class Footer(val word: Word, val isFlipped: Boolean)

/**
 * Review footer. Before the turn it offers one "Show answer" button, after it the two ratings, each
 * saying when the word returns.
 */
@Composable
internal fun ReviewRatingArea(
    word: Word,
    isFlipped: Boolean,
    enabled: Boolean,
    onFlip: () -> Unit,
    onReview: (quality: Int) -> Unit,
) {
    val motion = Theme.motion
    AnimatedContent(
        targetState = Footer(word, isFlipped),
        contentKey = { it.isFlipped },
        transitionSpec = {
            val enter = fadeIn(tween(motion.durationShort2, delayMillis = motion.durationXShort)) +
                slideInVertically(tween(motion.durationMedium, easing = FastOutSlowInEasing)) { it / 4 }
            enter.togetherWith(fadeOut(tween(motion.durationXShort)))
        },
        contentAlignment = Alignment.BottomCenter,
        label = "reviewFooter",
        modifier = Modifier.fillMaxWidth().heightIn(min = FooterMinHeight),
    ) { footer ->
        Box(Modifier.fillMaxWidth().heightIn(min = FooterMinHeight), contentAlignment = Alignment.BottomCenter) {
            if (footer.isFlipped) {
                RatingButtons(footer.word, enabled, onReview)
            } else {
                PrimaryButton(stringResource(Res.string.show_answer), onFlip)
            }
        }
    }
}

@Composable
private fun RatingButtons(word: Word, enabled: Boolean, onReview: (quality: Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    ) {
        ReviewButton(
            text = stringResource(Res.string.forgot),
            subText = returnTime(SpacedRepetition.minutesUntilReturn(word, SpacedRepetition.FORGOT)),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurface,
            onClick = { onReview(SpacedRepetition.FORGOT) },
            enabled = enabled,
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
        ReviewButton(
            text = stringResource(Res.string.remembered),
            subText = returnTime(SpacedRepetition.minutesUntilReturn(word, SpacedRepetition.REMEMBERED)),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            onClick = { onReview(SpacedRepetition.REMEMBERED) },
            enabled = enabled,
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
    }
}
